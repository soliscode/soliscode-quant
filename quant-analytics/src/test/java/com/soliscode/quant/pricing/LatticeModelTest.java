/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.CustomBondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The lattice model (F-001 requirements R-08, R-16, R-18, R-24, R-29; design section 20): F-007's BDT lattice
/// behind the engine's model interface, R-16's rule, section 9's lattice column, the held lattice, the OAS's domain,
/// the cache, and a caller's model left as #71 prepares it. The figures to compare with are `calc`'s OAS methods
/// (which the bonds' OAS methods called until #74), which F-007's tests check against independent sources; at zero
/// volatility the lattice is compared with the discounting model, a separate calculation on the curve (F-007 R-16).
@DisplayName("The lattice model")
class LatticeModelTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final double VOLATILITY = 0.1;
    /// The OAS solver's accuracy (`BondCalculations.DEFAULT_OAS_SOLVER_CONFIG`, design section 12.4).
    private static final double OAS_ACCURACY = BondCalculations.DEFAULT_OAS_SOLVER_CONFIG.getAccuracy();
    /// The same calculation, summed in the same order (section 17).
    private static final double RELATIVE = 1e-12;
    /// F-007 R-16's agreement at zero volatility, per 100.
    private static final double ZERO_VOLATILITY = 1e-10;
    private static final List<Measure<?>> EVERY_MEASURE = List.of(Measures.PRICE, Measures.PRESENT_VALUE,
            Measures.ACCRUED, Measures.YIELD, Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE,
            Measures.YIELD_TO_WORST, Measures.WORST_DATE, Measures.WORST_PRICE, Measures.Z_SPREAD,
            Measures.Z_SPREAD_REDEMPTION_DATE, Measures.OAS, Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY,
            Measures.DV01, Measures.Z_SPREAD_DURATION, Measures.Z_SPREAD_CONVEXITY, Measures.OAS_DURATION,
            Measures.OAS_CONVEXITY, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE);
    private static final List<Measure<Double>> OAS_FAMILY = List.of(Measures.OAS, Measures.OAS_DURATION,
            Measures.OAS_CONVEXITY, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE);

    /// A 5% semiannual bullet of seven years in the default market.
    private static Bond bullet() {
        return Bond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setAnnualRate(0.05)
                .build();
    }

    /// A 6% bond to 2031, callable at 100 on 2029-03-01 only, with 30 days' notice: a European call.
    private static Bond european() {
        return Bond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2031, 3, 1))
                .setAnnualRate(0.06)
                .addOption(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(LocalDate.of(2029, 3, 1), 30),
                        false))
                .build();
    }

    /// The curve at a rate, and a constant volatility, under the market's symbols.
    private static Scenario scenario(final Market market, final double curveRate, final double volatility) {
        return AnalyzeAgainstBondTest.scenario(market, curveRate).overrideFactor(market.getVolatilitySymbol(),
                new ConstantFactorPath<>(volatility));
    }

    private static PricingEngine engine(final Scenario scenario, final ValuationModel model) {
        return PricingEngine.of(PricingContext.builder(scenario).setModel(model).build());
    }

    private static MeasureResult.Failure<?> failure(final Analysis analysis, final Measure<?> measure) {
        return assertInstanceOf(MeasureResult.Failure.class, analysis.result(measure), measure.getName());
    }

    private static Analysis analyze(final PricingEngine engine, final Priceable bond, final Quote quote,
            final List<? extends Measure<?>> measures) {
        return engine.analyze(bond, quote, new LinkedHashSet<>(measures));
    }

    private static void assertRelative(final double expected, final double actual, final String what) {
        assertEquals(expected, actual, RELATIVE * Math.max(1.0, Math.abs(expected)), what);
    }

    @Test
    @DisplayName("bdt() and bdt(scope): one instance per scope, named, an OAS model with a volatility")
    void factories() {
        assertSame(LatticeModel.bdt(), LatticeModel.bdt(LatticeModel.Scope.RATE_DEPENDENT_OPTIONS));
        assertSame(LatticeModel.bdt(LatticeModel.Scope.ALL), LatticeModel.bdt(LatticeModel.Scope.ALL));
        assertEquals(LatticeModel.Scope.RATE_DEPENDENT_OPTIONS, LatticeModel.bdt().getScope());
        assertEquals("BDT", LatticeModel.bdt().getName());
        assertEquals("BDT (all)", LatticeModel.bdt(LatticeModel.Scope.ALL).getName());
        assertEquals(SpreadKind.OAS, LatticeModel.bdt().getSpreadKind());
        assertTrue(LatticeModel.bdt().valuesRateDependentOptions());
        assertTrue(LatticeModel.bdt().hasVolatility());
        final NullPointerException e = assertThrows(NullPointerException.class, () -> LatticeModel.bdt(null));
        assertEquals("scope", e.getMessage());
    }

    /// F-007 R-16: at zero volatility the lattice discounts as the curve does, so a bond with no options, or with a
    /// European call, has the discounting model's present value at a spread of zero.
    @Test
    @DisplayName("at zero volatility, under Scope.ALL, a bullet and a European callable match DiscountingModel")
    void zeroVolatility() {
        for (final Bond bond : List.of(bullet(), european())) {
            final Market market = bond.getMarket();
            final Scenario scenario = scenario(market, 0.04, 0.0);
            final double lattice = engine(scenario, LatticeModel.bdt(LatticeModel.Scope.ALL))
                    .analyze(bond, Quote.ofOAS(0.0, TRADE, market), Measures.PRESENT_VALUE)
                    .getDouble(Measures.PRESENT_VALUE);
            final double curve = engine(scenario, DiscountingModel.INSTANCE)
                    .analyze(bond, Quote.ofZSpread(0.0, TRADE, market), Measures.PRESENT_VALUE)
                    .getDouble(Measures.PRESENT_VALUE);
            assertEquals(curve, lattice, ZERO_VOLATILITY, bond.toString());
        }
    }

    /// Section 20.7: the engine's lattice OAS against `calc`'s; its durations and lives against `calc`'s lattice walk
    /// at the engine's own OAS (`CashflowOASCalculations.walk`, its automatic derivatives and `lives`, the walk the
    /// OAS analysis used until #74 and `LatticeModel` uses, so this is the same calculation, section 17's 1e-12); and
    /// the price and present value from an OAS quote against `calc`'s.
    @Test
    @DisplayName("under Scope.ALL, the OAS, its durations, its lives and the price from an OAS are calc's on the "
            + "lattice")
    void againstTheBondOnTheLattice() {
        for (final Bond bond : List.of(bullet(), AnalyzeAgainstBondTest.callable())) {
            assertAgainstTheBond(bond, LatticeModel.bdt(LatticeModel.Scope.ALL));
        }
        // Under the default scope the callable, which has a rate-dependent option, is valued on the lattice too.
        assertAgainstTheBond(AnalyzeAgainstBondTest.callable(), LatticeModel.bdt());
    }

    private static void assertAgainstTheBond(final Bond bond, final LatticeModel model) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04, VOLATILITY);
        final PricingEngine engine = engine(scenario, model);
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final Analysis analysis = analyze(engine, bond, quote, List.of(Measures.PRESENT_VALUE, Measures.OAS,
                Measures.OAS_DURATION, Measures.OAS_CONVEXITY));
        final double oas = analysis.getDouble(Measures.OAS);
        final LocalDate settle = quote.getSettleDate();
        final ZeroRateCurve curve = scenario.requireFactor(market.getDiscountCurveSymbol());
        final FactorPath<Double> volatility = scenario.requireFactor(market.getVolatilitySymbol());
        assertEquals(CashflowOASCalculations.oasFromPrice(bond.getCashflows(), TRADE, settle, 101.0, curve, volatility,
                bond.getOptions(), bond.getOptionConvention(), scenario, bond.getPriceConvention(),
                BondCalculations.DEFAULT_OAS_SOLVER_CONFIG), oas, OAS_ACCURACY, "OAS");
        // calc's lattice walk at the engine's OAS: its automatic derivatives, with each node's exercise decided at the
        // OAS, as the OAS analysis gave them, normalized by R-18; and its lives. A central difference of the present
        // value would cross the callable's exercise boundary, so its convexity is not a reference.
        final CashflowOASCalculations.LatticeWalk walk = CashflowOASCalculations.walk(bond.getCashflows(), TRADE,
                settle, CashflowOASCalculations.lattice(bond.getCashflows(), TRADE, settle, bond.getOptions(),
                        bond.getOptionConvention(), scenario, curve, volatility),
                bond.getOptions(), bond.getOptionConvention(), scenario);
        final DerivativeStructure pv = walk.presentValue(new DSFactory(1, 2).variable(0, oas));
        final double presentValue = analysis.getDouble(Measures.PRESENT_VALUE);
        assertRelative(-pv.getPartialDerivative(1) / presentValue, analysis.getDouble(Measures.OAS_DURATION),
                "OAS_DURATION");
        assertRelative(pv.getPartialDerivative(2) / presentValue, analysis.getDouble(Measures.OAS_CONVEXITY),
                "OAS_CONVEXITY");
        final Analysis lives = analyze(engine, bond, quote, List.of(Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE));
        assertRelative(walk.lives(oas).averageLife(), lives.getDouble(Measures.AVERAGE_LIFE), "AVERAGE_LIFE");
        assertRelative(walk.lives(oas).maximumLife(), lives.getDouble(Measures.MAXIMUM_LIFE), "MAXIMUM_LIFE");

        final OASQuote oasQuote = Quote.ofOAS(0.01, TRADE, market);
        final Analysis fromOas = analyze(engine, bond, oasQuote, List.of(Measures.PRICE, Measures.PRESENT_VALUE));
        assertRelative(CashflowOASCalculations.priceFromOAS(bond.getCashflows(), TRADE, settle, 0.01, curve,
                volatility, bond.getOptions(), bond.getOptionConvention(), scenario, bond.getPriceConvention()),
                fromOas.getDouble(Measures.PRICE), "PRICE");
        assertRelative(CashflowOASCalculations.presentValueFromOAS(bond.getCashflows(), TRADE, settle, 0.01, curve,
                volatility, bond.getOptions(), bond.getOptionConvention(), scenario),
                fromOas.getDouble(Measures.PRESENT_VALUE), "PRESENT_VALUE");
    }

    /// R-16 and D-8: under the default scope, an instrument with no rate-dependent option is valued on the curve,
    /// so its OAS is its z-spread, bit for bit, and a quoted spread of either kind is the other.
    @Test
    @DisplayName("under bdt(), a bullet's OAS is its z-spread, bit for bit, from a price and from either spread")
    void bulletOnTheCurve() {
        final Bond bond = bullet();
        final Market market = bond.getMarket();
        final PricingEngine engine = engine(scenario(market, 0.04, VOLATILITY), LatticeModel.bdt());
        final Analysis fromPrice = analyze(engine, bond, Quote.ofPrice(101.0, TRADE, market), List.of(Measures.OAS,
                Measures.Z_SPREAD, Measures.OAS_DURATION, Measures.Z_SPREAD_DURATION, Measures.OAS_CONVEXITY,
                Measures.Z_SPREAD_CONVEXITY));
        assertEquals(0, Double.compare(fromPrice.getDouble(Measures.Z_SPREAD), fromPrice.getDouble(Measures.OAS)));
        assertEquals(0, Double.compare(fromPrice.getDouble(Measures.Z_SPREAD_DURATION),
                fromPrice.getDouble(Measures.OAS_DURATION)));
        assertEquals(0, Double.compare(fromPrice.getDouble(Measures.Z_SPREAD_CONVEXITY),
                fromPrice.getDouble(Measures.OAS_CONVEXITY)));
        assertEquals(0.0123, engine.analyze(bond, Quote.ofZSpread(0.0123, TRADE, market), Measures.OAS)
                .getDouble(Measures.OAS));
        assertEquals(0.0123, engine.analyze(bond, Quote.ofOAS(0.0123, TRADE, market), Measures.Z_SPREAD)
                .getDouble(Measures.Z_SPREAD));
        assertEquals("BDT", fromPrice.getModelName());
    }

    /// Section 9's lattice column (R-29): with a volatility, every measure built has a value, for a bullet and a
    /// callable, under either scope.
    @Test
    @DisplayName("section 9's lattice column: every measure has a value for a bullet and a callable, either scope")
    void sectionNine() {
        for (final LatticeModel model : List.of(LatticeModel.bdt(), LatticeModel.bdt(LatticeModel.Scope.ALL))) {
            for (final Bond bond : List.of(bullet(), AnalyzeAgainstBondTest.callable())) {
                final Market market = bond.getMarket();
                final PricingEngine engine = engine(scenario(market, 0.04, VOLATILITY), model);
                for (final Quote quote : List.of(Quote.ofPrice(101.0, TRADE, market),
                        Quote.ofOAS(0.01, TRADE, market))) {
                    final Analysis analysis = analyze(engine, bond, quote, EVERY_MEASURE);
                    for (final Measure<?> measure : EVERY_MEASURE) {
                        assertTrue(analysis.result(measure).isValue(),
                                () -> model + " " + bond + " " + quote + " " + analysis.result(measure));
                    }
                }
            }
        }
    }

    /// Section 20.2: on the curve the value depends on no volatility, so none is needed, from any quote.
    @Test
    @DisplayName("under bdt(), a bullet with no volatility in the scenario has its OAS family's values")
    void bulletNeedsNoVolatility() {
        final Bond bond = bullet();
        final Market market = bond.getMarket();
        final PricingEngine engine = engine(AnalyzeAgainstBondTest.scenario(market, 0.04), LatticeModel.bdt());
        for (final Quote quote : List.of(Quote.ofPrice(101.0, TRADE, market), Quote.ofOAS(0.01, TRADE, market))) {
            final Analysis analysis = analyze(engine, bond, quote, OAS_FAMILY);
            for (final Measure<Double> measure : OAS_FAMILY) {
                assertTrue(analysis.result(measure).isValue(), () -> quote + " " + analysis.result(measure));
            }
            assertThat(analysis.getVolatility()).isEmpty();
        }
        // Where the scenario holds a volatility, the analysis reports it, as the bond's OAS analysis does.
        final Scenario withVolatility = scenario(market, 0.04, VOLATILITY);
        assertThat(engine(withVolatility, LatticeModel.bdt()).analyze(bond, Quote.ofPrice(101.0, TRADE, market),
                Measures.OAS).getVolatility()).containsSame(withVolatility.requireFactor(market.getVolatilitySymbol()));
    }

    /// F-007 R-11 and the user's decision on #57: a held lattice is used, with no curve or volatility in the
    /// scenario, for the callable under bdt() and a bullet under Scope.ALL.
    @Test
    @DisplayName("a held lattice is used with no curve and no volatility in the scenario")
    void heldLattice() {
        final List<Bond> bonds = List.of(AnalyzeAgainstBondTest.callable(), bullet());
        final List<LatticeModel> models = List.of(LatticeModel.bdt(), LatticeModel.bdt(LatticeModel.Scope.ALL));
        for (int i = 0; i < bonds.size(); i++) {
            final Bond bond = bonds.get(i);
            final Market market = bond.getMarket();
            final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
            final RateLattice lattice = latticeFor(bond, quote, scenario(market, 0.04, VOLATILITY));
            final Scenario held = Scenario.empty().overrideFactor(market.getDiscountLatticeSymbol(), lattice);
            final Analysis analysis = engine(held, models.get(i)).analyze(bond, quote, Measures.OAS);
            assertEquals(CashflowOASCalculations.oasFromPrice(bond.getCashflows(), TRADE, quote.getSettleDate(),
                    101.0, lattice, bond.getOptions(), bond.getOptionConvention(), held, bond.getPriceConvention(),
                    BondCalculations.DEFAULT_OAS_SOLVER_CONFIG), analysis.getDouble(Measures.OAS), OAS_ACCURACY);
            assertThat(analysis.getCurve()).containsSame(lattice.getRateCurve());
            assertThat(analysis.getVolatility()).containsSame(lattice.getVolatility());
        }
    }

    private static RateLattice latticeFor(final Bond bond, final Quote quote, final Scenario scenario) {
        final Market market = bond.getMarket();
        return CashflowOASCalculations.lattice(bond.getCashflows(), TRADE, quote.getSettleDate(), bond.getOptions(),
                bond.getOptionConvention(), scenario, scenario.requireFactor(market.getDiscountCurveSymbol()),
                scenario.requireFactor(market.getVolatilitySymbol()));
    }

    @Test
    @DisplayName("a held lattice that does not start at settlement gives INVALID_INPUT")
    void heldLatticeRefused() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04, VOLATILITY);
        final RateLattice early = new RateLattice(bond.getCashflows().getCashflowDates(),
                AnalyzeAgainstBondTest.flat(LocalDate.of(2025, 3, 1), 0.04), new ConstantFactorPath<>(VOLATILITY));
        final Analysis analysis = engine(scenario.overrideFactor(market.getDiscountLatticeSymbol(), early),
                LatticeModel.bdt()).analyze(bond, Quote.ofPrice(101.0, TRADE, market), Measures.OAS,
                Measures.PRICE);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(analysis, Measures.OAS).kind());
        assertTrue(analysis.result(Measures.PRICE).isValue());
    }

    /// A market whose lattice symbol is its own, not the curve's key, as a caller's market may override it.
    private static final class OwnLatticeMarket extends CustomBondMarket {

        static final Symbol<RateLattice> LATTICE = Symbol.of("T-0072 own lattice", RateLattice.class);

        OwnLatticeMarket() {
            super("T-0072 market", Calendars.SIFMA_US, 1, InterestRateBases.US_TREASURY_BOND,
                    InterestRateBases.US_TREASURY_BOND, 30, DateAdjustments.NEAREST, RollConventions.END_OF_MONTH,
                    OptionConventions.ALL_OPTIMAL, PriceConvention.CLEAN_PRICE, Currency.getInstance("USD"));
        }

        @Override
        public Symbol<RateLattice> getDiscountLatticeSymbol() {
            return LATTICE;
        }
    }

    private static Bond onOwnLatticeMarket(final BondMarket market) {
        return Bond.builder()
                .setMarket(market)
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.06)
                .addOption(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(LocalDate.of(2030, 3, 1), 30),
                        false))
                .build();
    }

    @Test
    @DisplayName("the lattice model reads the lattice under the market's own lattice symbol")
    void marketsLatticeSymbol() {
        final OwnLatticeMarket market = new OwnLatticeMarket();
        final Bond bond = onOwnLatticeMarket(market);
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final RateLattice lattice = latticeFor(bond, quote, scenario(market, 0.04, VOLATILITY));
        final Scenario held = Scenario.empty().overrideFactor(OwnLatticeMarket.LATTICE, lattice);
        final Analysis analysis = engine(held, LatticeModel.bdt()).analyze(bond, quote, Measures.OAS);
        assertEquals(CashflowOASCalculations.oasFromPrice(bond.getCashflows(), TRADE, quote.getSettleDate(), 101.0,
                lattice, bond.getOptions(), bond.getOptionConvention(), held, bond.getPriceConvention(),
                BondCalculations.DEFAULT_OAS_SOLVER_CONFIG), analysis.getDouble(Measures.OAS), OAS_ACCURACY);
    }

    /// A caller's model of kind OAS, with a volatility, that values on the curve and records what it is given: the
    /// request's lattice, and each spread the solve evaluates.
    private static final class RecordingModel implements ValuationModel {

        private @Nullable ValuationRequest request;
        private final List<Double> spreads = new ArrayList<>();

        @Override
        public String getName() {
            return "recording";
        }

        @Override
        public SpreadKind getSpreadKind() {
            return SpreadKind.OAS;
        }

        @Override
        public boolean valuesRateDependentOptions() {
            return true;
        }

        @Override
        public boolean hasVolatility() {
            return true;
        }

        @Override
        public ModelValuation prepare(final ValuationRequest requestArg) {
            this.request = requestArg;
            final ModelValuation curve = DiscountingModel.INSTANCE.prepare(requestArg);
            return new ModelValuation() {
                @Override
                public double presentValue(final double spread) {
                    spreads.add(spread);
                    return curve.presentValue(spread);
                }

                @Override
                public boolean hasDerivative() {
                    return true;
                }

                @Override
                public double presentValue(final double spread, final double[] derivative) {
                    spreads.add(spread);
                    return curve.presentValue(spread, derivative);
                }

                @Override
                public ModelSensitivity sensitivity(final double spread) {
                    return curve.sensitivity(spread);
                }

                @Override
                public ModelLives lives(final double spread) {
                    return curve.lives(spread);
                }
            };
        }
    }

    /// Section 20.3 and 20.4: a caller's model is prepared as under #71, whatever the market's lattice symbol, and its
    /// solve starts where #71's did.
    @Test
    @DisplayName("a caller's model gets the lattice under the curve's key, needs its volatility, and starts at 0.03")
    void callersModel() {
        final OwnLatticeMarket market = new OwnLatticeMarket();
        final Bond bond = onOwnLatticeMarket(market);
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final Scenario scenario = scenario(market, 0.04, VOLATILITY);
        final RateLattice byKey = latticeFor(bond, quote, scenario);
        final RateLattice byMarket = latticeFor(bond, quote, scenario);
        final Symbol<RateLattice> keySymbol = Symbol.of(market.getDiscountCurveSymbol().getKey(), RateLattice.class);
        final Scenario both = scenario.overrideFactor(keySymbol, byKey)
                .overrideFactor(OwnLatticeMarket.LATTICE, byMarket);
        final RecordingModel model = new RecordingModel();
        final SolverConfig newton = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-10, 1e-8, 100, -0.1, 0.2);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(both).setModel(model)
                .setModelSpreadSolverConfig(newton).build()).analyze(bond, quote, Measures.OAS);
        assertTrue(analysis.result(Measures.OAS).isValue(), () -> String.valueOf(analysis.result(Measures.OAS)));
        assertSame(byKey, Objects.requireNonNull(model.request).getLattice().orElseThrow());
        // The solve evaluates the bracket's two ends, then its start, the first point inside them.
        assertEquals(BondCalculations.INITIAL_YIELD_GUESS, model.spreads.stream()
                .filter(x -> x > newton.getMinValue() && x < newton.getMaxValue()).findFirst().orElseThrow());

        // With a lattice held but no volatility in the scenario, a caller's model still needs the volatility.
        final Scenario noVolatility = AnalyzeAgainstBondTest.scenario(market, 0.04).overrideFactor(keySymbol, byKey);
        final Analysis missing = engine(noVolatility, new RecordingModel()).analyze(bond, quote, Measures.OAS);
        assertEquals(MeasureErrorKind.MISSING_DATA, failure(missing, Measures.OAS).kind());
    }

    /// R-26: on the curve, a model-spread config the context sets is honoured, so with a bracket that does not hold
    /// the root the OAS fails where the z-spread, on its own config, does not.
    @Test
    @DisplayName("on the curve, a model-spread config whose bracket misses the root fails the OAS, not the z-spread")
    void modelSpreadConfigOnTheCurve() {
        final Bond bond = bullet();
        final Market market = bond.getMarket();
        final SolverConfig high = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-5, 1e-6, 20, 0.15, 0.20);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario(market, 0.04, VOLATILITY))
                .setModel(LatticeModel.bdt()).setModelSpreadSolverConfig(high).build())
                .analyze(bond, Quote.ofPrice(101.0, TRADE, market), Measures.OAS, Measures.Z_SPREAD);
        assertEquals(MeasureErrorKind.NOT_CONVERGED, failure(analysis, Measures.OAS).kind());
        assertTrue(analysis.result(Measures.Z_SPREAD).isValue());
    }

    /// R-31: a level the lattice cannot calibrate fails the measures on the lattice alone. The curve's zero of −300%
    /// at 0.75 years makes a semiannual compound factor over a fractional period NaN, as in
    /// `RateLatticeCalibrationTest`.
    @Test
    @DisplayName("an uncalibratable level gives CALIBRATION_FAILED to the OAS family and the lives only")
    void calibrationFailed() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final LocalDate settle = Quote.ofPrice(101.0, TRADE, market).getSettleDate();
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC,
                Frequency.SEMIANNUAL);
        final ZeroRateCurve broken = new ZeroRateCurve.Builder().setBaseDate(settle).setBasis(basis)
                .addPoint(0.5, 0.05).addPoint(0.75, -3.0).addPoint(30.0, 0.05).build();
        final Scenario scenario = Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), broken)
                .overrideFactor(market.getVolatilitySymbol(), new ConstantFactorPath<>(VOLATILITY));
        final List<Measure<?>> measures = new ArrayList<>(OAS_FAMILY);
        measures.addAll(List.of(Measures.PRICE, Measures.YIELD));
        final Analysis analysis = analyze(engine(scenario, LatticeModel.bdt()), bond,
                Quote.ofPrice(101.0, TRADE, market), measures);
        for (final Measure<Double> measure : OAS_FAMILY) {
            assertEquals(MeasureErrorKind.CALIBRATION_FAILED, failure(analysis, measure).kind(), measure.getName());
        }
        assertTrue(analysis.result(Measures.PRICE).isValue());
        assertTrue(analysis.result(Measures.YIELD).isValue());
    }

    /// #54 and calc's OAS: settled after the last cash flow, there is no OAS to solve, since the walk's value is 0
    /// at every OAS.
    @Test
    @DisplayName("on the lattice, settled after the last cash flow, the OAS is INVALID_INPUT, as calc refuses it")
    void noCashflowRemains() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final PriceQuote quote = Quote.ofPrice(100.0, LocalDate.of(2036, 1, 15), market);
        final Scenario scenario = scenario(market, 0.04, VOLATILITY);
        final Analysis analysis = engine(scenario, LatticeModel.bdt()).analyze(bond, quote, Measures.OAS,
                Measures.AVERAGE_LIFE);
        for (final Measure<Double> measure : List.of(Measures.OAS, Measures.AVERAGE_LIFE)) {
            final MeasureResult.Failure<?> failure = failure(analysis, measure);
            assertEquals(MeasureErrorKind.INVALID_INPUT, failure.kind(), measure.getName());
            assertThat(failure.message()).contains("no cash flow remains to solve an OAS");
        }
        assertThrows(IllegalArgumentException.class, () -> CashflowOASCalculations.oasFromPrice(bond.getCashflows(),
                quote.getTradeDate(), quote.getSettleDate(), 100.0,
                scenario.requireFactor(market.getDiscountCurveSymbol()),
                scenario.requireFactor(market.getVolatilitySymbol()), bond.getOptions(), bond.getOptionConvention(),
                scenario, bond.getPriceConvention(), BondCalculations.DEFAULT_OAS_SOLVER_CONFIG));
    }

    /// Section 20.5: for an instrument with no rate-dependent option, the default model's results are
    /// `DiscountingModel`'s, bit for bit, from every quote type, with and without a volatility in the scenario: a
    /// bullet, a floating-rate bond, and a callable under a convention that never exercises its call.
    @Test
    @DisplayName("under bdt(), with no rate-dependent option, every result is DiscountingModel's, bit for bit")
    void defaultUnchangedOnTheCurve() {
        final List<Bond> bonds = List.of(AnalyzeAgainstBondTest.treasury(),
                AnalyzeAgainstBondTest.floating(), AnalyzeAgainstBondTest.callable());
        for (final Bond bond : bonds) {
            final Market market = bond.getMarket();
            final Scenario curve = AnalyzeAgainstBondTest.withIndex(AnalyzeAgainstBondTest.scenario(market, 0.04),
                    0.03);
            for (final Scenario scenario : List.of(curve, curve.overrideFactor(market.getVolatilitySymbol(),
                    new ConstantFactorPath<>(VOLATILITY)))) {
                for (final Quote quote : List.of(Quote.ofPrice(99.0, TRADE, market),
                        Quote.ofZSpread(0.01, TRADE, market), Quote.ofOAS(0.01, TRADE, market))) {
                    final Analysis discounting = analyze(engine(scenario, DiscountingModel.INSTANCE,
                            OptionConventions.ALL_NEVER), bond, quote, EVERY_MEASURE);
                    final Analysis lattice = analyze(engine(scenario, LatticeModel.bdt(), OptionConventions.ALL_NEVER),
                            bond, quote, EVERY_MEASURE);
                    for (final Measure<?> measure : EVERY_MEASURE) {
                        assertSameResult(discounting.result(measure), lattice.result(measure),
                                bond + " " + quote + " " + measure.getName());
                    }
                    assertEquals(discounting.getCurve(), lattice.getCurve());
                }
            }
        }
    }

    private static PricingEngine engine(final Scenario scenario, final ValuationModel model,
            final OptionConvention convention) {
        return PricingEngine.of(PricingContext.builder(scenario).setModel(model).setOptionConvention(convention)
                .build());
    }

    /// Two results bit for bit: a number by `Double.compare`, another value by `equals`, a failure by its kind and
    /// message.
    private static void assertSameResult(final MeasureResult<?> expected, final MeasureResult<?> actual,
            final String what) {
        if (expected instanceof MeasureResult.Value<?> value) {
            final Object other = assertInstanceOf(MeasureResult.Value.class, actual, what).value();
            if (value.value() instanceof Double number) {
                assertEquals(0, Double.compare(number, (Double) other), what);
            } else {
                assertEquals(value.value(), other, what);
            }
        } else {
            final MeasureResult.Failure<?> failure = (MeasureResult.Failure<?>) expected;
            final MeasureResult.Failure<?> otherFailure = assertInstanceOf(MeasureResult.Failure.class, actual, what);
            assertEquals(failure.kind(), otherFailure.kind(), what);
            assertEquals(failure.message(), otherFailure.message(), what);
        }
    }

    @Test
    @DisplayName("a missing volatility: MISSING_DATA for the lattice's measures from a price, for all from an OAS")
    void missingVolatility() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final PricingEngine engine = engine(AnalyzeAgainstBondTest.scenario(market, 0.04), LatticeModel.bdt());
        final List<Measure<?>> measures = new ArrayList<>(OAS_FAMILY);
        measures.addAll(List.of(Measures.PRICE, Measures.Z_SPREAD));
        final Analysis fromPrice = analyze(engine, bond, Quote.ofPrice(101.0, TRADE, market), measures);
        for (final Measure<Double> measure : OAS_FAMILY) {
            assertEquals(MeasureErrorKind.MISSING_DATA, failure(fromPrice, measure).kind(), measure.getName());
        }
        assertTrue(fromPrice.result(Measures.PRICE).isValue());
        assertTrue(fromPrice.result(Measures.Z_SPREAD).isValue());
        final Analysis fromOas = analyze(engine, bond, Quote.ofOAS(0.01, TRADE, market), measures);
        for (final Measure<?> measure : measures) {
            assertEquals(MeasureErrorKind.MISSING_DATA, failure(fromOas, measure).kind(), measure.getName());
        }
    }

    @Test
    @DisplayName("an OAS quote that puts a node's rate outside the basis's domain gives INVALID_INPUT")
    void oasQuoteOutsideTheDomain() {
        // Semiannual compounding needs 1 + (r + OAS)/2 > 0: an OAS of −2.5 on rates near 4% leaves it.
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final Analysis analysis = engine(scenario(market, 0.04, VOLATILITY), LatticeModel.bdt())
                .analyze(bond, Quote.ofOAS(-2.5, TRADE, market), Measures.PRICE);
        final MeasureResult.Failure<?> failure = failure(analysis, Measures.PRICE);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure.kind());
        assertThat(failure.message()).contains("oas: -2.5");
    }

    /// Section 20.4 and the user's decision on #24: a zero of 100 in ten years at 5% simple discount (30/360), on a
    /// lattice of two levels, settlement and maturity, at zero volatility. The domain needs 1 − (0.05 + OAS) × 10 >
    /// 0, so the OAS stays below 0.05, and the solver's upper bound of 0.20 is lowered to just under it, where the
    /// value is nearly 0. A present value of −1 is below the value there, so it needs an OAS above the lowered
    /// bound: the solve's `NO_BRACKET` becomes today's refusal, naming that bound. A price of 250 needs an OAS below
    /// the solver's own bound of -0.10, where the value is 150, so the solver's exception stands. A notional of -100
    /// has each with the other sign.
    @ParameterizedTest(name = "notional {0}")
    @ValueSource(doubles = {100.0, -100.0})
    @DisplayName("a price that needs an OAS beyond a narrowed bound gives INVALID_INPUT, naming it")
    void priceBeyondTheDomain(final double notional) {
        final double sign = Math.signum(notional);
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        final InterestRateBasis discounting = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.SIMPLE_DISCOUNT, Frequency.ANNUAL);
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(settle).setBasis(discounting)
                .addPoint(0.25, 0.05).addPoint(30.0, 0.05).build();
        final CashflowInstrument zero = CashflowInstrument.builder(
                CashflowSchedule.of(List.of(new FullPrincipalPayment(settle.plusYears(10))), notional), market,
                discounting, PriceConvention.DIRTY_PRICE).build();
        final Scenario scenario = Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), curve)
                .overrideFactor(market.getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
        final PricingEngine engine = engine(scenario, LatticeModel.bdt(LatticeModel.Scope.ALL));
        // Inside the domain the OAS is solved: a price of 40 is an OAS of 1% (1 − 0.06 × 10 = 0.4).
        assertEquals(0.01, engine.analyze(zero, Quote.ofPrice(sign * 40.0, TRADE, market), Measures.OAS)
                .getDouble(Measures.OAS), OAS_ACCURACY);
        final MeasureResult.Failure<?> failure = failure(engine.analyze(zero, Quote.ofPrice(sign * -1.0, TRADE,
                market), Measures.OAS), Measures.OAS);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure.kind());
        assertEquals(MeasureErrorKind.NOT_CONVERGED, failure(engine.analyze(zero,
                Quote.ofPrice(sign * 250.0, TRADE, market), Measures.OAS), Measures.OAS).kind());
        final IllegalArgumentException refusal = assertInstanceOf(IllegalArgumentException.class, failure.cause());
        // The lowered bound is the largest OAS below 0.05 that the domain allows.
        final String bound = refusal.getMessage().replaceFirst(".* needs a spread above (\\S+),.*", "$1");
        assertThat(Double.parseDouble(bound)).isGreaterThan(0.0499).isLessThan(0.05);
        assertEquals(SolverException.Reason.NO_BRACKET,
                assertInstanceOf(SolverException.class, refusal.getCause()).getReason());
    }

    /// R-40: a built lattice is cached under every input it is built from, so a second call reuses it, and a second
    /// volatility path or curve gets its own, each bit for bit the value with no cache.
    @Test
    @DisplayName("the cache holds a lattice once for two calls, and keeps two volatilities and two curves apart")
    void latticeCache() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final PricingCache cache = PricingCache.bounded(16);
        final List<Scenario> scenarios = List.of(scenario(market, 0.04, VOLATILITY), scenario(market, 0.04, 0.2),
                scenario(market, 0.05, VOLATILITY));
        for (int i = 0; i < scenarios.size(); i++) {
            final Scenario scenario = scenarios.get(i);
            final PricingEngine warm = PricingEngine.of(PricingContext.builder(scenario)
                    .setModel(LatticeModel.bdt()).setCache(cache).build());
            final double first = warm.analyze(bond, quote, Measures.OAS).getDouble(Measures.OAS);
            // An OAS from a price compiles nothing but the lattice.
            assertEquals(i + 1, cache.size());
            final double second = warm.analyze(bond, quote, Measures.OAS).getDouble(Measures.OAS);
            assertEquals(i + 1, cache.size());
            final double none = engine(scenario, LatticeModel.bdt()).analyze(bond, quote, Measures.OAS)
                    .getDouble(Measures.OAS);
            assertEquals(0, Double.compare(none, first));
            assertEquals(0, Double.compare(none, second));
        }
    }

    @Test
    @DisplayName("a held lattice's measures and a built lattice's agree, and the held one is not cached")
    void heldLatticeNotCached() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final Scenario scenario = scenario(market, 0.04, VOLATILITY);
        final Scenario held = scenario.overrideFactor(market.getDiscountLatticeSymbol(),
                latticeFor(bond, quote, scenario));
        final PricingCache cache = PricingCache.bounded(16);
        final Set<Measure<?>> measures = Set.of(Measures.OAS);
        final double fromHeld = PricingEngine.of(PricingContext.builder(held).setModel(LatticeModel.bdt())
                .setCache(cache).build()).analyze(bond, quote, measures).getDouble(Measures.OAS);
        assertEquals(0, cache.size());
        final double fromBuilt = engine(scenario, LatticeModel.bdt()).analyze(bond, quote, measures)
                .getDouble(Measures.OAS);
        assertEquals(0, Double.compare(fromBuilt, fromHeld));
    }
}
