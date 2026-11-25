/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.calc.CashflowZSpreadCalculations;
import com.soliscode.quant.calc.DiscountBondYieldCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.AbstractBond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.FixedRateBond;
import com.soliscode.quant.instrument.FloatingRateBond;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.instrument.us.municipal.MunicipalNote;
import com.soliscode.quant.instrument.us.municipal.MunicipalZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The bond's facade (F-001 requirements R-33, design sections 22.2 and 22.5, "After the removal"): for a fixture of
/// each kind of bond the tests build, the facade against `calc`'s methods that return a `double`, which F-006's and
/// F-007's tests check against published figures, and against `analyze` under an explicit context. A quote of the
/// variable asked for gives its own value; D-8's OAS; a quote of another market (R-09); the facade's exceptions; the
/// conveniences of `FixedRateBond` and `FloatingRateBond` (D-10); the option convention, the market's (R-07); and a
/// raw amortizing schedule through `CashflowInstrument` (R-04).
///
/// Tolerances (section 17): 1e-12 relative for a value computed the same way, and the solver's accuracy for a solved
/// variable: the market convention's yield `SolverConfig` where it sets one, else `BondCalculations`' defaults.
@DisplayName("The bond's facade")
class FacadeTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final double RELATIVE = 1e-12;
    private static final Symbol<RatePath> BENCHMARK = Symbol.of("T-0074 benchmark", RatePath.class);
    private static final double SPREAD = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();
    private static final double OAS = BondCalculations.DEFAULT_OAS_SOLVER_CONFIG.getAccuracy();

    /// A bond with a floating last coupon on [AnalyzeAgainstBondTest#INDEX], as a [FloatingRateBond]: the library
    /// has no class of one yet (design section 22.2).
    static final class FloatingLastCoupon extends AnalyzeAgainstBondTest.FloatingLastCouponBond
            implements FloatingRateBond {

        FloatingLastCoupon(final FixedCouponBond bond) {
            super(bond);
        }

        @Override
        public Symbol<RatePath> getIndexRateSymbol() {
            return AnalyzeAgainstBondTest.INDEX;
        }
    }

    private static FixedCouponBond.Builder fixed(final LocalDate issue, final LocalDate maturity, final double rate) {
        return FixedCouponBond.builder().setFirstSettleDate(issue).setMaturityDate(maturity).setAnnualRate(rate);
    }

    static FloatingLastCoupon floating() {
        return new FloatingLastCoupon(FixedCouponBond.builder().setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2030, 7, 15)).setAnnualRate(0.05).build());
    }

    /// A fixture of each kind of bond the tests of `instrument` and `calc` build (design section 22.5).
    static Stream<Arguments> bonds() {
        final LocalDate issue = LocalDate.of(2025, 3, 1);
        final LocalDate maturity = LocalDate.of(2035, 3, 1);
        final List<Arguments> bonds = new ArrayList<>();
        bonds.add(Arguments.of("US Treasury bullet", AnalyzeAgainstBondTest.treasury()));
        bonds.add(Arguments.of("callable, American", AnalyzeAgainstBondTest.callable()));
        bonds.add(Arguments.of("US corporate callable, American", fixed(issue, maturity, 0.06)
                .setMarket(Markets.US_CORPORATE_BOND_MARKET)
                .addOption(new EmbeddedFullCallOption(100.0, new AmericanOptionStyle(LocalDate.of(2030, 3, 1),
                        LocalDate.of(2035, 3, 1), 30), false))
                .build()));
        bonds.add(Arguments.of("callable, European", fixed(issue, LocalDate.of(2031, 3, 1), 0.06)
                .addOption(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(LocalDate.of(2029, 3, 1), 30),
                        false))
                .build()));
        bonds.add(Arguments.of("callable, Bermudan", fixed(issue, maturity, 0.065)
                .addOption(new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(LocalDate.of(2028, 3, 1),
                        LocalDate.of(2030, 3, 1), LocalDate.of(2032, 3, 1)), 0), false))
                .build()));
        bonds.add(Arguments.of("putable", fixed(issue, maturity, 0.03)
                .addOption(new EmbeddedPutOption(100.0, new AmericanOptionStyle(LocalDate.of(2029, 3, 1),
                        LocalDate.of(2034, 3, 1), 15), false))
                .build()));
        bonds.add(Arguments.of("partial call", fixed(issue, maturity, 0.07)
                .addOption(new EmbeddedPartialCallOption(100.0, 50.0, new EuropeanOptionStyle(
                        LocalDate.of(2028, 3, 1), 0), false))
                .build()));
        bonds.add(Arguments.of("municipal, callable", MunicipalFixedCouponBondSpec.builder()
                .setFirstSettleDate(LocalDate.of(2020, 11, 15)).setMaturityDate(LocalDate.of(2040, 11, 15))
                .setAnnualRate(0.05)
                .addOption(new EmbeddedFullCallOption(100.0, new AmericanOptionStyle(LocalDate.of(2030, 11, 15),
                        LocalDate.of(2040, 11, 15), 30), false))
                .build()));
        bonds.add(Arguments.of("municipal, one payment left", MunicipalFixedCouponBondSpec.builder()
                .setFirstSettleDate(LocalDate.of(2020, 11, 15)).setMaturityDate(LocalDate.of(2026, 5, 15))
                .setAnnualRate(0.05).build()));
        bonds.add(Arguments.of("zero, option-free", new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15)).setMaturityDate(LocalDate.of(2032, 1, 15))
                .setOfferingYield(0.04).build()));
        bonds.add(Arguments.of("zero, callable", AnalyzeAgainstBondTest.zero()));
        bonds.add(Arguments.of("US Treasury bill", ZeroCouponBond.newBuilder()
                .setMarket(Markets.US_TREASURY_BOND_MARKET).setFirstSettleDate(LocalDate.of(2026, 1, 8))
                .setMaturityDate(LocalDate.of(2026, 7, 9)).setOfferingYield(0.04).build()));
        bonds.add(Arguments.of("municipal zero, callable", MunicipalZeroCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15)).setMaturityDate(LocalDate.of(2035, 1, 15))
                .setOfferingYield(0.035)
                .addOption(new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(
                        LocalDate.of(2030, 1, 15)), 0), false))
                .build()));
        bonds.add(Arguments.of("municipal note", MunicipalNote.builder().setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2026, 7, 15)).setAnnualRate(0.03).build()));
        bonds.add(Arguments.of("interest at maturity, one payment, default market", InterestAtMaturityBond.newBuilder()
                .setMarket(Markets.DEFAULT_BOND_MARKET).setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2026, 7, 15)).setAnnualRate(0.04).setOfferingYield(0.04).build()));
        bonds.add(Arguments.of("pre-refunded", fixed(issue, maturity, 0.05)
                .addOption(new EmbeddedPrerefunding(LocalDate.of(2029, 3, 1), 101.0)).build()));
        bonds.add(Arguments.of("floating last coupon", floating()));
        return bonds.stream();
    }

    /// The curve at 4%, a 10% volatility and the index at 3%, under the market's symbols.
    private static Scenario scenario(final Market market) {
        return AnalyzeAgainstBondTest.withIndex(AnalyzeAgainstBondTest.scenario(market, 0.04), 0.03)
                .overrideFactor(market.getVolatilitySymbol(), new ConstantFactorPath<>(0.1));
    }

    /// `calc`'s price↔yield for a bond, as its terms measure its times: a discount bond's for a zero (its
    /// redemption, notional and period dates), the coupon walk's for any other, with the terms' discount-to dates.
    private record Calc(AbstractBond bond, Scenario scenario, @Nullable SolverConfig config) {

        static Calc of(final AbstractBond bond, final Scenario scenario) {
            return new Calc(bond, scenario, bond.getMarket().getMarketConvention().getYieldSolverConfig()
                    .orElse(null));
        }

        Function<Cashflow, LocalDate> discountTo() {
            return bond.getPricingTerms().getDiscountTo();
        }

        double yieldAccuracy() {
            final SolverConfig given = config;
            return (given == null ? BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG : given).getAccuracy();
        }

        double priceFromYield(final double yield, final InterestRateBasis basis, final LocalDate settle) {
            if (bond instanceof ZeroCouponBond zero) {
                return DiscountBondYieldCalculations.priceFromYield(principal(zero), discountTo(),
                        zero.getOriginalNotional(), yield, basis, TRADE, settle, zero.getPeriodDates(),
                        zero.getOptions(), zero.getOptionConvention());
            }
            return CashflowYieldCalculations.priceFromYield(bond.getCashflows(), TRADE, settle, yield, basis,
                    bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(), scenario, discountTo());
        }

        double yieldFromPrice(final double price, final LocalDate settle) {
            final SolverConfig given = config;
            if (bond instanceof ZeroCouponBond zero) {
                return given == null
                        ? DiscountBondYieldCalculations.yieldFromPrice(principal(zero), discountTo(),
                                zero.getOriginalNotional(), price, zero.getYieldBasis(), TRADE, settle,
                                zero.getPeriodDates(), zero.getOptions(), zero.getOptionConvention())
                        : DiscountBondYieldCalculations.yieldFromPrice(principal(zero), discountTo(),
                                zero.getOriginalNotional(), price, zero.getYieldBasis(), TRADE, settle,
                                zero.getPeriodDates(), zero.getOptions(), zero.getOptionConvention(), given);
            }
            return given == null
                    ? CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), TRADE, settle, price,
                            bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(),
                            bond.getPriceConvention(), scenario, discountTo())
                    : CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), TRADE, settle, price,
                            bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(),
                            bond.getPriceConvention(), scenario, given, discountTo());
        }

        double yieldToWorstFromPrice(final double price, final InterestRateBasis basis, final LocalDate settle) {
            final SolverConfig given = config;
            if (bond instanceof ZeroCouponBond zero) {
                return given == null
                        ? CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal(zero), discountTo(),
                                zero.getOriginalNotional(), price, basis, TRADE, settle, zero.getPeriodDates(),
                                zero.getOptions())
                        : CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal(zero), discountTo(),
                                zero.getOriginalNotional(), price, basis, TRADE, settle, zero.getPeriodDates(),
                                zero.getOptions(), given);
            }
            return given == null
                    ? CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bond.getCashflows(), price, basis,
                            TRADE, settle, bond.getPriceConvention(), bond.getOptions(), scenario, discountTo())
                    : CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bond.getCashflows(), price, basis,
                            TRADE, settle, bond.getPriceConvention(), bond.getOptions(), scenario, given,
                            discountTo());
        }

        private static PrincipalPayment principal(final ZeroCouponBond zero) {
            return (PrincipalPayment) zero.getCashflows().get(0);
        }
    }

    /// The comparisons of one fixture, collected so that one run reports every mismatch.
    private static final class Report {
        private final String bond;
        private final List<String> mismatches = new ArrayList<>();
        private int compared;
        private int values;

        Report(final String bondArg) {
            this.bond = bondArg;
        }

        /// `calc`'s value against the facade's; where `calc` throws, the facade must throw `MeasureException` whose
        /// cause is of the same class, or a `SolverException` for a Hipparchus exception (R-28).
        void same(final String what, final DoubleSupplier expected, final DoubleSupplier facade,
                final double tolerance, final boolean relative) {
            compared++;
            final Object e = run(expected);
            final Object a = run(facade);
            if (e instanceof Double x && a instanceof Double y) {
                values++;
                final double bound = relative ? tolerance * Math.max(1.0, Math.abs(x)) : tolerance;
                if (!(Math.abs(x - y) <= bound)) {
                    mismatches.add(what + ": calc " + x + ", facade " + y + " (|diff| " + Math.abs(x - y) + " > "
                            + bound + ")");
                }
            } else if (e instanceof Throwable t && a instanceof MeasureException m) {
                final @Nullable Throwable cause = m.getCause();
                final boolean hipparchus = t.getClass().getName().startsWith("org.hipparchus");
                if (cause == null || cause.getClass() != t.getClass() && !(hipparchus
                        && cause instanceof SolverException)) {
                    mismatches.add(what + ": calc throws " + t + ", facade " + m.getError() + " cause " + cause);
                }
            } else {
                mismatches.add(what + ": calc " + e + ", facade " + a);
            }
        }

        private static Object run(final DoubleSupplier part) {
            try {
                return part.getAsDouble();
            } catch (final RuntimeException e) {
                return e;
            }
        }

        void assertNone() {
            assertTrue(compared > 0);
            // Where calc and the facade both fail alike the comparison passes, so some must be values.
            assertTrue(values > 0, () -> bond + ": no comparison was of values");
            assertTrue(mismatches.isEmpty(), () -> bond + ": " + mismatches.size() + " of " + compared
                    + " differ:\n  " + String.join("\n  ", mismatches));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("each facade method is calc's, for each kind of bond and quote")
    void againstCalc(final String name, final AbstractBond bond) {
        final Report report = new Report(name);
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market);
        final ZeroRateCurve curve = scenario.requireFactor(market.getDiscountCurveSymbol());
        final FactorPath<Double> volatility = scenario.requireFactor(market.getVolatilitySymbol());
        final OptionConvention convention = bond.getOptionConvention();
        final List<EmbeddedOption> options = bond.getOptions();
        final PriceConvention priceConvention = bond.getPriceConvention();
        final CashflowSchedule cashflows = bond.getCashflows();
        final boolean rateDependent = bond.hasRateDependentOptions(convention);
        final Calc calc = Calc.of(bond, scenario);
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        final double accrued = bond.accruedInterest(settle, scenario);
        final double price = CashflowZSpreadCalculations.priceFromZSpread(cashflows, TRADE, settle, 0.005, curve,
                options, convention, scenario, priceConvention);

        final PriceQuote priceQuote = Quote.ofPrice(price, TRADE, market);
        final YieldQuote yieldQuote = Quote.ofYield(0.045, TRADE, market);
        final ZSpreadQuote zSpreadQuote = Quote.ofZSpread(0.005, TRADE, market);
        final OASQuote oasQuote = Quote.ofOAS(0.005, TRADE, market);

        // From a price.
        report.same("presentValueFromQuote(price)", () -> priceConvention.presentValueFromPrice(price, accrued),
                () -> bond.presentValueFromQuote(priceQuote, scenario), RELATIVE, true);
        report.same("yieldFromQuote(price)", () -> calc.yieldFromPrice(price, settle),
                () -> bond.yieldFromQuote(priceQuote, scenario), calc.yieldAccuracy(), false);
        report.same("yieldToWorstFromQuote(price)",
                () -> calc.yieldToWorstFromPrice(price, bond.getYieldBasis(), settle),
                () -> bond.yieldToWorstFromQuote(priceQuote, scenario), calc.yieldAccuracy(), false);
        report.same("zSpreadFromQuote(price)", () -> CashflowZSpreadCalculations.zSpreadFromPrice(cashflows, TRADE,
                settle, price, curve, options, convention, scenario, priceConvention,
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG),
                () -> bond.zSpreadFromQuote(priceQuote, scenario), SPREAD, false);

        // From a yield.
        final double priceAtYield = calc.priceFromYield(0.045, bond.getYieldBasis(), settle);
        report.same("priceFromQuote(yield)", () -> priceAtYield, () -> bond.priceFromQuote(yieldQuote, scenario),
                RELATIVE, true);
        report.same("presentValueFromQuote(yield)", () -> priceConvention.presentValueFromPrice(priceAtYield, accrued),
                () -> bond.presentValueFromQuote(yieldQuote, scenario), RELATIVE, true);

        // From a benchmark spread: the yield over the benchmark's rate in the scenario, on the bond's basis.
        final SpreadQuote spreadQuote = Quote.ofSpread(0.012, AnalyzeAgainstBondTest.INDEX, TRADE, market);
        report.same("priceFromQuote(spread)", () -> calc.priceFromYield(spreadQuote.asYieldQuote(scenario).getValue(),
                bond.getYieldBasis(), settle), () -> bond.priceFromQuote(spreadQuote, scenario), RELATIVE, true);
        report.same("yieldFromQuote(spread)", () -> spreadQuote.asYieldQuote(scenario).getValue(),
                () -> bond.yieldFromQuote(spreadQuote, scenario), 0.0, false);

        // From a z-spread, on the curve whatever the model (R-16).
        report.same("priceFromQuote(z-spread)", () -> price, () -> bond.priceFromQuote(zSpreadQuote, scenario),
                RELATIVE, true);
        report.same("presentValueFromQuote(z-spread)", () -> CashflowZSpreadCalculations.presentValueFromZSpread(
                cashflows, TRADE, settle, 0.005, curve, options, convention, scenario),
                () -> bond.presentValueFromQuote(zSpreadQuote, scenario), RELATIVE, true);

        // The OAS and the present value: on the lattice for a rate-dependent option, else on the curve (R-16, D-8).
        final DoubleSupplier latticeOas = () -> CashflowOASCalculations.oasFromPrice(cashflows, TRADE, settle, price,
                curve, volatility, options, convention, scenario, priceConvention,
                BondCalculations.DEFAULT_OAS_SOLVER_CONFIG);
        if (rateDependent) {
            report.same("oasFromQuote(price)", latticeOas, () -> bond.oasFromQuote(priceQuote, scenario), OAS, false);
            report.same("priceFromQuote(OAS)", () -> CashflowOASCalculations.priceFromOAS(cashflows, TRADE, settle,
                    0.005, curve, volatility, options, convention, scenario, priceConvention),
                    () -> bond.priceFromQuote(oasQuote, scenario), RELATIVE, true);
            report.same("presentValue", () -> CashflowOASCalculations.presentValueFromOAS(cashflows, TRADE, settle,
                    0.0, curve, volatility, options, convention, scenario),
                    () -> bond.presentValue(TRADE, scenario), RELATIVE, true);
        } else {
            for (final Quote quote : List.of(priceQuote, yieldQuote)) {
                report.same("oasFromQuote(" + quote.getClass().getSimpleName() + ") is the z-spread (D-8)",
                        () -> bond.zSpreadFromQuote(quote, scenario), () -> bond.oasFromQuote(quote, scenario), 0.0,
                        false);
            }
            report.same("the lattice OAS under Scope.ALL", latticeOas,
                    () -> TestEngines.value(TestEngines.onLattice(bond, scenario), bond, priceQuote, Measures.OAS),
                    OAS, false);
            report.same("priceFromQuote(OAS) on the curve", () -> price, () -> bond.priceFromQuote(oasQuote, scenario),
                    RELATIVE, true);
            report.same("presentValue", () -> CashflowZSpreadCalculations.presentValueFromZSpread(cashflows, TRADE,
                    settle, 0.0, curve, options, convention, scenario),
                    () -> bond.presentValue(TRADE, scenario), RELATIVE, true);
        }

        // analyze is the engine's under an explicit context of section 22.1's settings, bit for bit.
        final Set<Measure<?>> measures = Set.of(Measures.PRICE, Measures.YIELD, Measures.Z_SPREAD,
                Measures.YIELD_TO_WORST, Measures.MODIFIED_DURATION);
        final Analysis facade = bond.analyze(priceQuote, measures, scenario);
        final SolverConfig marketConfig = bond.getMarket().getMarketConvention().getYieldSolverConfig().orElse(null);
        final Analysis engine = PricingEngine.of(PricingContext.builder(scenario).setModel(LatticeModel.bdt())
                .setYieldSolverConfig(marketConfig).setYieldToWorstSolverConfig(marketConfig).build()).analyze(bond,
                priceQuote, measures);
        for (final Measure<?> measure : measures) {
            report.same("analyze " + measure.getName(), () -> doubleOf(engine, measure),
                    () -> doubleOf(facade, measure), 0.0, false);
        }
        report.assertNone();
    }

    private static double doubleOf(final Analysis analysis, final Measure<?> measure) {
        final MeasureResult<?> result = analysis.result(measure);
        if (result instanceof MeasureResult.Value<?> value && value.value() instanceof Double d) {
            return d;
        }
        throw new MeasureException(measure, (MeasureResult.Failure<?>) result);
    }

    @Test
    @DisplayName("a quote of the variable asked for gives its own value, with no scenario, for any bond (22.2)")
    void quoteOfTheVariable() {
        for (final AbstractBond bond : List.of(AnalyzeAgainstBondTest.treasury(), AnalyzeAgainstBondTest.callable(),
                floating())) {
            final Market market = bond.getMarket();
            final Scenario empty = Scenario.empty();
            final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
            final String name = bond.toString();
            assertEquals(101.25, bond.priceFromQuote(Quote.ofPrice(101.25, TRADE, market), empty), name);
            assertEquals(0.0512, bond.yieldFromQuote(Quote.ofYield(0.0512, TRADE, market), empty), name);
            assertEquals(0.0512, bond.yieldFromQuote(new YieldQuote(0.0512, TRADE, settle, market,
                    InterestRateBases.DEFAULT), empty), name);
            assertEquals(0.0123, bond.zSpreadFromQuote(Quote.ofZSpread(0.0123, TRADE, market), empty), name);
            assertEquals(0.0123, bond.oasFromQuote(Quote.ofOAS(0.0123, TRADE, market), empty), name);
            final ZSpreadQuote zSpread = Quote.ofZSpread(0.0123, TRADE, market);
            if (bond.hasRateDependentOptions(bond.getOptionConvention())) {
                // The callable's OAS from a z-spread is solved on the lattice, which needs the curve.
                final MeasureException e = assertThrows(MeasureException.class, () -> bond.oasFromQuote(zSpread,
                        empty));
                assertEquals(MeasureErrorKind.MISSING_DATA, e.getError().kind());
            } else {
                assertEquals(0.0123, bond.oasFromQuote(zSpread, empty), name);
            }
            assertThatNullPointerException().isThrownBy(() -> bond.priceFromQuote(Quote.ofPrice(101.25, TRADE,
                    market), null)).withMessage("scenario");
            // A benchmark spread quote's yield is the benchmark's rate plus the spread: the scenario needs only the
            // benchmark, whatever the bond's cash flows need (the floating bond's index is not in it).
            final Scenario benchmark = Scenario.empty().overrideFactor(BENCHMARK,
                    new ConstantRatePath(0.035, InterestRateBases.DEFAULT, 0.5));
            assertEquals(0.035 + 0.012, bond.yieldFromQuote(Quote.ofSpread(0.012, BENCHMARK, TRADE, market),
                    benchmark), 1e-15, name);
        }
    }

    @Test
    @DisplayName("yieldToWorstFromQuote of a yield quote on a basis of its own is on that basis")
    void yieldToWorstOnTheQuotesBasis() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market);
        final InterestRateBasis annual = InterestRateBases.DEFAULT;
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        final YieldQuote onAnnual = new YieldQuote(0.05, TRADE, settle, market, annual);
        final Calc calc = Calc.of(bond, scenario);
        final double price = calc.priceFromYield(0.05, annual, settle);
        final double worst = bond.yieldToWorstFromQuote(onAnnual, scenario);
        assertEquals(calc.yieldToWorstFromPrice(price, annual, settle), worst, calc.yieldAccuracy());
        // The bond's own basis is semiannual, so its yield to worst at that price differs.
        assertNotEquals(calc.yieldToWorstFromPrice(price, bond.getYieldBasis(), settle), worst, 1e-6);
    }

    @Test
    @DisplayName("a quote of another market, with only that market's curve, gives calc's z-spread on it (R-09)")
    void quoteOfAnotherMarket() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final BondMarket other = Markets.US_CORPORATE_BOND_MARKET;
        assertNotEquals(bond.getMarket().getDiscountCurveSymbol(), other.getDiscountCurveSymbol());
        final PriceQuote quote = Quote.ofPrice(97.0, TRADE, other);
        final ZeroRateCurve curve = AnalyzeAgainstBondTest.flat(quote.getSettleDate().minusDays(10), 0.042);
        final Scenario scenario = Scenario.of(other.getDiscountCurveSymbol(), curve);
        assertEquals(CashflowZSpreadCalculations.zSpreadFromPrice(bond.getCashflows(), TRADE, quote.getSettleDate(),
                97.0, curve, bond.getOptions(), bond.getOptionConvention(), scenario, bond.getPriceConvention(),
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG), bond.zSpreadFromQuote(quote, scenario), SPREAD);
    }

    @Test
    @DisplayName("a scalar method's failure is MeasureException, with the original exception as its cause")
    void failures() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Market market = bond.getMarket();
        final MeasureException missing = assertThrows(MeasureException.class,
                () -> bond.zSpreadFromQuote(Quote.ofPrice(97.0, TRADE, market), Scenario.empty()));
        assertInstanceOf(MissingFactorException.class, missing.getCause());
        assertEquals(MeasureErrorKind.MISSING_DATA, missing.getError().kind());

        final LocalDate after = bond.getMaturityDate().plusDays(10);
        final MeasureException settled = assertThrows(MeasureException.class,
                () -> bond.yieldFromQuote(Quote.ofPrice(97.0, after, market), Scenario.empty()));
        assertInstanceOf(IllegalArgumentException.class, settled.getCause());
        assertEquals(MeasureErrorKind.INVALID_INPUT, settled.getError().kind());
    }

    @Test
    @DisplayName("FixedRateBond's conveniences are the facade's with the scenario they build (D-10)")
    void fixedRateConveniences() {
        for (final FixedRateBond bond : List.<FixedRateBond>of(AnalyzeAgainstBondTest.treasury(),
                AnalyzeAgainstBondTest.zero())) {
            final Market market = bond.getMarket();
            final Scenario empty = Scenario.empty();
            final ZeroRateCurve curve = AnalyzeAgainstBondTest.flat(TRADE.minusDays(5), 0.04);
            final Scenario withCurve = Scenario.of(market.getDiscountCurveSymbol(), curve);
            final PriceQuote price = PriceQuote.builder(bond).setTradeDate(TRADE).setPrice(97.0).build();
            final YieldQuote yield = Quote.ofYield(0.045, TRADE, market);
            final ZSpreadQuote spread = ZSpreadQuote.builder(bond).setSpread(0.004).setTradeDate(TRADE).build();
            final Set<Measure<?>> measures = Set.of(Measures.PRICE, Measures.YIELD, Measures.MODIFIED_DURATION);

            assertEquals(bond.presentValueFromQuote(price, empty), bond.presentValueFromQuote(price));
            assertEquals(bond.presentValueFromQuote(Quote.ofPrice(97.0, TRADE, market), empty),
                    bond.presentValueFromPrice(TRADE, 97.0));
            assertEquals(bond.presentValueFromQuote(yield, empty), bond.presentValueFromYield(TRADE, 0.045));
            assertEquals(bond.presentValueFromQuote(Quote.ofZSpread(0.004, market.getDiscountCurveSymbol(), TRADE),
                    withCurve), bond.presentValueFromZSpread(TRADE, 0.004, curve));
            assertEquals(bond.priceFromQuote(yield, empty), bond.priceFromQuote(yield));
            assertEquals(bond.priceFromQuote(yield, empty), bond.priceFromYield(0.045, TRADE));
            assertEquals(bond.priceFromQuote(spread, withCurve), bond.priceFromZSpread(TRADE, 0.004, curve));
            assertEquals(bond.yieldFromQuote(price, empty), bond.yieldFromQuote(price));
            assertEquals(bond.yieldFromQuote(price, empty), bond.yieldFromPrice(TRADE, 97.0));
            assertEquals(bond.zSpreadFromQuote(price, withCurve), bond.zSpreadFromPrice(TRADE, 97.0, curve));
            assertEquals(bond.accruedInterest(TRADE.plusDays(3), empty), bond.accruedInterest(TRADE.plusDays(3)));
            assertSameValues(bond.analyze(yield, measures, empty), bond.analyzeFromYield(TRADE, 0.045, measures),
                    measures);
            assertSameValues(bond.analyze(spread, measures, withCurve),
                    bond.analyzeFromZSpread(TRADE, 0.004, curve, measures), measures);
            assertSameValues(bond.analyze(price, measures, empty), bond.analyzeFromPrice(TRADE, 97.0, measures),
                    measures);
            final Set<Measure<?>> spreads = Set.of(Measures.Z_SPREAD, Measures.Z_SPREAD_DURATION);
            assertSameValues(bond.analyze(price, spreads, withCurve),
                    bond.analyzeFromPrice(TRADE, 97.0, curve, spreads), spreads);
        }
    }

    @Test
    @DisplayName("FloatingRateBond's conveniences are the facade's with the index, and the curve, in the scenario")
    void floatingRateConveniences() {
        final FloatingLastCoupon bond = floating();
        final Market market = bond.getMarket();
        final RatePath path = AnalyzeAgainstBondTest.withIndex(Scenario.empty(), 0.03)
                .requireFactor(AnalyzeAgainstBondTest.INDEX);
        final Scenario index = Scenario.of(AnalyzeAgainstBondTest.INDEX, path);
        final ZeroRateCurve curve = AnalyzeAgainstBondTest.flat(TRADE.minusDays(5), 0.04);
        final Scenario both = Scenario.builder().addFactor(AnalyzeAgainstBondTest.INDEX, path)
                .addFactor(market.getDiscountCurveSymbol(), curve).build();
        final PriceQuote price = PriceQuote.builder(bond).setPrice(101.0).setTradeDate(TRADE).build();
        final YieldQuote yield = YieldQuote.builder(bond).setYield(0.045).setTradeDate(TRADE).build();
        final ZSpreadQuote spread = ZSpreadQuote.builder(bond).setSpread(0.004).setTradeDate(TRADE).build();
        final Set<Measure<?>> measures = Set.of(Measures.PRICE, Measures.YIELD, Measures.PRESENT_VALUE);

        assertEquals(bond.presentValueFromQuote(price, index), bond.presentValueFromQuote(price, path));
        assertEquals(bond.presentValueFromQuote(price, index), bond.presentValueFromPrice(TRADE, 101.0, path));
        assertEquals(bond.presentValueFromQuote(yield, index), bond.presentValueFromYield(TRADE, 0.045, path));
        assertEquals(bond.presentValueFromQuote(spread, both), bond.presentValueFromZSpread(TRADE, 0.004, curve,
                path));
        assertEquals(bond.priceFromQuote(yield, index), bond.priceFromQuote(yield, path));
        assertEquals(bond.priceFromQuote(yield, index), bond.priceFromYield(TRADE, 0.045, path));
        assertEquals(bond.priceFromQuote(spread, both), bond.priceFromZSpread(TRADE, 0.004, curve, path));
        assertEquals(bond.yieldFromQuote(price, index), bond.yieldFromQuote(price, path));
        assertEquals(bond.yieldFromQuote(price, index), bond.yieldFromPrice(TRADE, 101.0, path));
        assertEquals(bond.zSpreadFromQuote(price, both), bond.zSpreadFromPrice(TRADE, 101.0, curve, path));
        assertSameValues(bond.analyze(yield, measures, index), bond.analyzeFromYield(TRADE, 0.045, path, measures),
                measures);
        assertSameValues(bond.analyze(spread, measures, both),
                bond.analyzeFromZSpread(TRADE, 0.004, curve, path, measures), measures);
        assertSameValues(bond.analyze(price, measures, index), bond.analyzeFromPrice(TRADE, 101.0, path, measures),
                measures);
        final Set<Measure<?>> spreads = Set.of(Measures.Z_SPREAD, Measures.Z_SPREAD_DURATION);
        assertSameValues(bond.analyze(price, spreads, both), bond.analyzeFromPrice(TRADE, 101.0, curve, path,
                spreads), spreads);
        // The facade reads the floating coupon from the scenario: without the index the yield is MISSING_DATA.
        assertEquals(MeasureErrorKind.MISSING_DATA, assertThrows(MeasureException.class,
                () -> bond.yieldFromQuote(price, Scenario.empty())).getError().kind());
    }

    private static void assertSameValues(final Analysis expected, final Analysis actual,
            final Set<Measure<?>> measures) {
        for (final Measure<?> measure : measures) {
            assertEquals(expected.get(measure), actual.get(measure), measure.getName());
        }
    }

    @Test
    @DisplayName("the option convention is the market's default, and hasRateDependentOptions takes one (R-07)")
    void optionConvention() {
        final FixedCouponBond treasury = AnalyzeAgainstBondTest.treasury();
        assertSame(Markets.US_TREASURY_BOND_MARKET.getDefaultOptionConvention(), treasury.getOptionConvention());
        final InterestAtMaturityBond note = InterestAtMaturityBond.newBuilder()
                .setMarket(Markets.DEFAULT_BOND_MARKET).setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2026, 7, 15)).setAnnualRate(0.04).setOfferingYield(0.04).build();
        assertSame(Markets.DEFAULT_BOND_MARKET.getDefaultOptionConvention(), note.getOptionConvention());
        final MunicipalNote municipal = MunicipalNote.builder().setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2026, 7, 15)).setAnnualRate(0.03).build();
        assertSame(OptionConventions.US_MUNICIPAL, municipal.getOptionConvention());
        assertSame(Markets.US_MUNICIPAL_BOND_MARKET.getDefaultOptionConvention(), municipal.getOptionConvention());

        final FixedCouponBond callable = AnalyzeAgainstBondTest.callable();
        assertTrue(callable.hasRateDependentOptions(OptionConventions.ALL_OPTIMAL));
        assertFalse(callable.hasRateDependentOptions(OptionConventions.ALL_NEVER));
        assertThatNullPointerException().isThrownBy(() -> callable.hasRateDependentOptions(null))
                .withMessage("convention");
    }

    @Test
    @DisplayName("an amortizing schedule through CashflowInstrument is priced as calc prices it (R-04)")
    void amortizingSchedule() {
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC,
                Frequency.SEMIANNUAL);
        final FixedRate coupon = new FixedRate(0.05, basis);
        final LocalDate c0 = LocalDate.of(2025, 1, 15);
        final LocalDate c1 = LocalDate.of(2025, 7, 15);
        final LocalDate c2 = LocalDate.of(2026, 1, 15);
        final LocalDate c3 = LocalDate.of(2026, 7, 15);
        final LocalDate c4 = LocalDate.of(2027, 1, 15);
        final CashflowSchedule schedule = CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(coupon, c0, c1),
                new FixedCoupon(coupon, c1, c2), new PartialPrincipalPayment(c2, 50.0, 50.0),
                new FixedCoupon(coupon, c2, c3), new FixedCoupon(coupon, c3, c4), new FullPrincipalPayment(c4)),
                100.0);
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final List<EmbeddedOption> options = List.of(new EmbeddedFullCallOption(101.0,
                new EuropeanOptionStyle(c3, 0), false));
        final CashflowInstrument instrument = CashflowInstrument.builder(schedule, market, basis,
                PriceConvention.CLEAN_PRICE).setOptions(options).build();
        final LocalDate trade = LocalDate.of(2026, 3, 13);
        final PriceQuote quote = Quote.ofPrice(50.5, trade, market);
        final LocalDate settle = quote.getSettleDate();
        final Scenario scenario = scenario(market);
        final ZeroRateCurve curve = scenario.requireFactor(market.getDiscountCurveSymbol());
        final OptionConvention convention = market.getDefaultOptionConvention();
        final Function<Cashflow, LocalDate> discountTo = instrument.getPricingTerms().getDiscountTo();
        final Analysis analysis = PricingEngine.of(PricingContext.forInstrument(instrument, scenario))
                .analyze(instrument, quote, Measures.YIELD, Measures.Z_SPREAD);
        final Optional<SolverConfig> config = market.getMarketConvention().getYieldSolverConfig();
        assertTrue(config.isEmpty());
        assertEquals(CashflowYieldCalculations.yieldFromPrice(schedule, trade, settle, 50.5, basis, options,
                convention, PriceConvention.CLEAN_PRICE, scenario, discountTo), analysis.getDouble(Measures.YIELD),
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getAccuracy());
        assertEquals(CashflowZSpreadCalculations.zSpreadFromPrice(schedule, trade, settle, 50.5, curve, options,
                convention, scenario, PriceConvention.CLEAN_PRICE, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG),
                analysis.getDouble(Measures.Z_SPREAD), SPREAD);
        final double price = PricingEngine.of(PricingContext.forInstrument(instrument, scenario)).analyze(instrument,
                Quote.ofYield(0.06, trade, market), Measures.PRICE).getDouble(Measures.PRICE);
        assertEquals(CashflowYieldCalculations.priceFromYield(schedule, trade, settle, 0.06, basis, options,
                convention, PriceConvention.CLEAN_PRICE, scenario, discountTo), price, RELATIVE * 100);
    }
}
