/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.calc.CashflowZSpreadCalculations;
import com.soliscode.quant.calc.DiscountBondYieldCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.AbstractBond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// `analyze` against `calc`'s own calculations (F-001 design sections 19.9 and 22.5), under a context that sets the
/// market's yield settings for the yield and the yield to worst. Until #74 the references were the bonds' methods,
/// which called these same `calc` methods; since #74 removed them, `calc`'s `double` methods are the reference, and
/// the durations and convexities, which only the removed analysis types gave, are checked against central
/// differences of `calc`'s present value (section 17: 1e-6 relative for a duration at h = 1e-6, 1e-5 for a convexity
/// at h = 1e-4). Values are within 1e-12 relative, or the solver's accuracy for a solved variable. F-006's and
/// F-007's tests check `calc` against independent sources.
@DisplayName("analyze against calc's calculations")
class AnalyzeAgainstBondTest {

    static final String INDEX_KEY = "T-0071 Index";
    static final Symbol<RatePath> INDEX = Symbol.of(INDEX_KEY, RatePath.class);

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final double RELATIVE = 1e-12;
    private static final Set<Measure<?>> MEASURES = Set.of(Measures.PRICE, Measures.PRESENT_VALUE,
            Measures.ACCRUED, Measures.YIELD, Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE,
            Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY, Measures.DV01, Measures.YIELD_TO_WORST,
            Measures.WORST_DATE, Measures.WORST_PRICE, Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE,
            Measures.Z_SPREAD_DURATION, Measures.Z_SPREAD_CONVEXITY);

    static FixedCouponBond treasury() {
        return FixedCouponBond.builder()
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 2, 15))
                .setMaturityDate(LocalDate.of(2055, 2, 15))
                .setAnnualRate(0.045)
                .build();
    }

    static FixedCouponBond callable() {
        return FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.06)
                .addFullCallOption()
                    .setPrice(100.0)
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(LocalDate.of(2030, 3, 1))
                        .done()
                    .done()
                .build();
    }

    static ZeroCouponBond zero() {
        return new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setOfferingYield(0.04)
                .addOption(new EmbeddedFullCallOption(90.0, new AmericanOptionStyle(LocalDate.of(2029, 1, 15),
                        LocalDate.of(2031, 1, 15), 0), false))
                .build();
    }

    /// A 5% bond whose last coupon floats on [#INDEX], as #70's `PreparedInstrumentTest` builds one.
    static class FloatingLastCouponBond extends FixedCouponBond {

        private final CashflowSchedule floatingCashflows;

        FloatingLastCouponBond(final FixedCouponBond bond) {
            super(bond);
            final List<Cashflow> cashflows = new ArrayList<>(bond.getCashflows());
            final FloatingRate rate = new FloatingRate(INDEX_KEY, 1.0, 0.01, InterestRateBases.DEFAULT,
                    Frequency.SEMIANNUAL, Optional.empty(), Optional.empty());
            final LocalDate maturity = bond.getMaturityDate();
            cashflows.add(new FloatingCoupon(rate, new SchedulePeriod(maturity.minusMonths(6), maturity,
                    maturity.minusMonths(6), maturity, PeriodLength.REGULAR)));
            Collections.sort(cashflows);
            this.floatingCashflows = CashflowSchedule.of(cashflows, bond.getCashflows().getOriginalNotional());
        }

        @Override
        public CashflowSchedule getCashflows() {
            return floatingCashflows;
        }
    }

    static FixedCouponBond floating() {
        return new FloatingLastCouponBond(FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2030, 7, 15))
                .setAnnualRate(0.05)
                .build());
    }

    static Scenario withIndex(final Scenario scenario, final double rate) {
        return scenario.overrideFactor(INDEX, new ConstantRatePath(rate, InterestRateBases.DEFAULT, 0.5));
    }

    static ZeroRateCurve flat(final LocalDate base, final double rate) {
        return new ZeroRateCurve.Builder()
                .setBaseDate(base)
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, rate)
                .addPoint(40.0, rate)
                .build();
    }

    static Scenario scenario(final Market market, final double curveRate) {
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        return Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), flat(settle.minusDays(10), curveRate));
    }

    /// The context the bond's methods price under: its market's yield settings for the yield and the yield to worst,
    /// under `DiscountingModel`, whose lives and OAS these tests compare with the z-spread's (#71; since #72 the
    /// default is the lattice model).
    static PricingContext marketContext(final AbstractBond bond, final Scenario scenario) {
        final var config = bond.getMarket().getMarketConvention().getYieldSolverConfig().orElse(null);
        return PricingContext.builder(scenario).setYieldSolverConfig(config).setYieldToWorstSolverConfig(config)
                .setModel(DiscountingModel.INSTANCE).build();
    }

    /// `calc`'s yield from a price on the bond's basis, under its market's convention and yield solver settings, as
    /// the bond's `yieldFromPrice` gave it until #74.
    static double calcYield(final AbstractBond bond, final double price, final LocalDate trade,
            final LocalDate settle, final Scenario scenario) {
        final var config = bond.getMarket().getMarketConvention().getYieldSolverConfig();
        final var discountTo = bond.getPricingTerms().getDiscountTo();
        if (bond instanceof ZeroCouponBond zero) {
            final PrincipalPayment principal = (PrincipalPayment) zero.getCashflows().get(0);
            return config.isPresent()
                    ? DiscountBondYieldCalculations.yieldFromPrice(principal, discountTo, zero.getOriginalNotional(),
                            price, zero.getYieldBasis(), trade, settle, zero.getPeriodDates(), zero.getOptions(),
                            zero.getOptionConvention(), config.get())
                    : DiscountBondYieldCalculations.yieldFromPrice(principal, discountTo, zero.getOriginalNotional(),
                            price, zero.getYieldBasis(), trade, settle, zero.getPeriodDates(), zero.getOptions(),
                            zero.getOptionConvention());
        }
        return config.isPresent()
                ? CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), trade, settle, price,
                        bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(),
                        scenario, config.get(), discountTo)
                : CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), trade, settle, price,
                        bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(),
                        scenario, discountTo);
    }

    /// `calc`'s present value from a yield on a basis, under the bond's market's convention.
    static double calcPresentValue(final AbstractBond bond, final double yield, final InterestRateBasis basis,
            final LocalDate trade, final LocalDate settle, final Scenario scenario) {
        final var discountTo = bond.getPricingTerms().getDiscountTo();
        if (bond instanceof ZeroCouponBond zero) {
            return DiscountBondYieldCalculations.presentValueFromYield((PrincipalPayment) zero.getCashflows().get(0),
                    discountTo, zero.getOriginalNotional(), yield, basis, trade, settle, zero.getPeriodDates(),
                    zero.getOptions(), zero.getOptionConvention());
        }
        return CashflowYieldCalculations.presentValueFromYield(bond.getCashflows(), trade, settle, yield, basis,
                bond.getOptions(), bond.getOptionConvention(), scenario, discountTo);
    }

    /// `calc`'s price from a yield on a basis, as the bond's `priceFromYield` gave it until #74.
    static double calcPrice(final AbstractBond bond, final double yield, final InterestRateBasis basis,
            final LocalDate trade, final LocalDate settle, final Scenario scenario) {
        final var discountTo = bond.getPricingTerms().getDiscountTo();
        if (bond instanceof ZeroCouponBond zero) {
            return DiscountBondYieldCalculations.priceFromYield((PrincipalPayment) zero.getCashflows().get(0),
                    discountTo, zero.getOriginalNotional(), yield, basis, trade, settle, zero.getPeriodDates(),
                    zero.getOptions(), zero.getOptionConvention());
        }
        return CashflowYieldCalculations.priceFromYield(bond.getCashflows(), trade, settle, yield, basis,
                bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(), scenario, discountTo);
    }

    /// `calc`'s price at a z-spread on a curve, as the bond's `priceFromZSpread` gave it until #74.
    static double calcPriceAtZSpread(final AbstractBond bond, final double spread, final LocalDate trade,
            final LocalDate settle, final ZeroRateCurve curve, final Scenario scenario) {
        return CashflowZSpreadCalculations.priceFromZSpread(bond.getCashflows(), trade, settle, spread, curve,
                bond.getOptions(), bond.getOptionConvention(), scenario, bond.getPriceConvention());
    }

    /// `calc`'s yield to worst from a price, with the market's yield solver settings, as the bond's
    /// `yieldToWorstFromPrice` gave it until #74.
    static double calcYieldToWorst(final AbstractBond bond, final double price, final LocalDate trade,
            final LocalDate settle, final Scenario scenario) {
        final var config = bond.getMarket().getMarketConvention().getYieldSolverConfig();
        final var discountTo = bond.getPricingTerms().getDiscountTo();
        if (bond instanceof ZeroCouponBond zero) {
            final PrincipalPayment principal = (PrincipalPayment) zero.getCashflows().get(0);
            return config.isPresent()
                    ? CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal, discountTo,
                            zero.getOriginalNotional(), price, zero.getYieldBasis(), trade, settle,
                            zero.getPeriodDates(), zero.getOptions(), config.get())
                    : CashflowYieldToWorstCalculations.yieldToWorstFromPrice(principal, discountTo,
                            zero.getOriginalNotional(), price, zero.getYieldBasis(), trade, settle,
                            zero.getPeriodDates(), zero.getOptions());
        }
        return config.isPresent()
                ? CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bond.getCashflows(), price,
                        bond.getYieldBasis(), trade, settle, bond.getPriceConvention(), bond.getOptions(), scenario,
                        config.get(), discountTo)
                : CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bond.getCashflows(), price,
                        bond.getYieldBasis(), trade, settle, bond.getPriceConvention(), bond.getOptions(), scenario,
                        discountTo);
    }

    /// `calc`'s z-spread from a price on a curve, with the default spread solver, as the bond's `zSpreadFromPrice`
    /// gave it until #74.
    static double calcZSpread(final AbstractBond bond, final double price, final LocalDate trade,
            final LocalDate settle, final ZeroRateCurve curve, final Scenario scenario) {
        return CashflowZSpreadCalculations.zSpreadFromPrice(bond.getCashflows(), trade, settle, price, curve,
                bond.getOptions(), bond.getOptionConvention(), scenario, bond.getPriceConvention(),
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
    }

    /// `calc`'s present value at a z-spread on a curve.
    static double calcPresentValueAtZSpread(final AbstractBond bond, final double spread, final LocalDate trade,
            final LocalDate settle, final ZeroRateCurve curve, final Scenario scenario) {
        return CashflowZSpreadCalculations.presentValueFromZSpread(bond.getCashflows(), trade, settle, spread, curve,
                bond.getOptions(), bond.getOptionConvention(), scenario);
    }

    /// −(1/PV)·dPV/dx by a central difference at h = 1e-6, and (1/PV)·d²PV/dx² at h = 1e-4 (section 17).
    static double[] durationAndConvexity(final DoubleUnaryOperator presentValue, final double x) {
        final double pv = presentValue.applyAsDouble(x);
        final double h1 = 1e-6;
        final double h2 = 1e-4;
        final double duration = -(presentValue.applyAsDouble(x + h1) - presentValue.applyAsDouble(x - h1))
                / (2 * h1) / pv;
        final double convexity = (presentValue.applyAsDouble(x + h2) + presentValue.applyAsDouble(x - h2) - 2 * pv)
                / (h2 * h2) / pv;
        return new double[] {duration, convexity};
    }

    static Stream<Arguments> bonds() {
        return Stream.of(Arguments.of("US Treasury 30-year bullet", treasury(), 96.5),
                Arguments.of("callable", callable(), 104.0), Arguments.of("callable zero", zero(), 80.0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("from a price, every measure is the bond's")
    void fromPrice(final String name, final AbstractBond bond, final double price) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PriceQuote quote = Quote.ofPrice(price, TRADE, market);
        final Analysis analysis = PricingEngine.of(marketContext(bond, scenario)).analyze(bond, quote, MEASURES);

        final LocalDate settle = quote.getSettleDate();
        final double accrued = bond.accruedInterest(settle, scenario);
        final double presentValue = bond.getPriceConvention().presentValueFromPrice(price, accrued);
        assertEquals(price, analysis.getDouble(Measures.PRICE));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(presentValue,
                within(presentValue * RELATIVE));
        assertEquals(accrued, analysis.getDouble(Measures.ACCRUED));

        final double yield = calcYield(bond, price, TRADE, settle, scenario);
        assertEquals(yield, analysis.getDouble(Measures.YIELD));
        // The automatic derivatives against central differences of calc's present value at the solved yield.
        final double[] yieldRisk = durationAndConvexity(y -> calcPresentValue(bond, y, bond.getYieldBasis(), TRADE,
                settle, scenario), yield);
        assertThat(analysis.getDouble(Measures.MODIFIED_DURATION)).isCloseTo(yieldRisk[0],
                within(Math.abs(yieldRisk[0]) * 1e-6));
        assertThat(analysis.getDouble(Measures.MODIFIED_CONVEXITY)).isCloseTo(yieldRisk[1],
                within(Math.abs(yieldRisk[1]) * 1e-5));
        assertThat(analysis.getDouble(Measures.DV01)).isCloseTo(presentValue * yieldRisk[0] * 0.0001,
                within(Math.abs(presentValue * yieldRisk[0]) * 1e-4 * 1e-6));
        // The redemption date and price must be those of a redemption: maturity at par or an option's date.
        assertThat(analysis.get(Measures.REDEMPTION_DATE)).isAfter(settle)
                .isBeforeOrEqualTo(bond.getCashflows().get(bond.getCashflows().size() - 1).getDate());

        // The yield to worst within the solver's accuracy, the engine's Newton derivative being the closed form's.
        assertThat(analysis.getDouble(Measures.YIELD_TO_WORST)).isCloseTo(calcYieldToWorst(bond, price, TRADE, settle,
                scenario), within(1e-10));

        final ZeroRateCurve curve = scenario.requireFactor(market.getDiscountCurveSymbol());
        final double zSpread = calcZSpread(bond, price, TRADE, settle, curve, scenario);
        assertEquals(zSpread, analysis.getDouble(Measures.Z_SPREAD));
        final double[] spreadRisk = durationAndConvexity(s -> calcPresentValueAtZSpread(bond, s, TRADE, settle, curve,
                scenario), zSpread);
        assertThat(analysis.getDouble(Measures.Z_SPREAD_DURATION)).isCloseTo(spreadRisk[0],
                within(Math.abs(spreadRisk[0]) * 1e-6));
        assertThat(analysis.getDouble(Measures.Z_SPREAD_CONVEXITY)).isCloseTo(spreadRisk[1],
                within(Math.abs(spreadRisk[1]) * 1e-5));
        assertThat(analysis.getCurve()).containsSame(scenario.requireFactor(market.getDiscountCurveSymbol()));
        assertThat(analysis.getVolatility()).isEmpty();
        assertEquals("Discounting", analysis.getModelName());
        assertEquals(quote.getTradeDate(), analysis.getTradeDate());
        assertEquals(quote.getSettleDate(), analysis.getSettleDate());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("from a yield and from a z-spread, the price and present value are the bond's and the quote's "
            + "variable is taken from it")
    void fromYieldAndZSpread(final String name, final AbstractBond bond, final double price) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));

        final Quote yieldQuote = Quote.ofYield(0.051, TRADE, market);
        final LocalDate settle = yieldQuote.getSettleDate();
        final Analysis fromYield = engine.analyze(bond, yieldQuote, Measures.PRICE, Measures.PRESENT_VALUE,
                Measures.YIELD);
        assertThat(fromYield.getDouble(Measures.PRICE)).isCloseTo(calcPrice(bond, 0.051, bond.getYieldBasis(), TRADE,
                settle, scenario), within(price * RELATIVE));
        final double presentValue = calcPresentValue(bond, 0.051, bond.getYieldBasis(), TRADE, settle, scenario);
        assertThat(fromYield.getDouble(Measures.PRESENT_VALUE)).isCloseTo(presentValue,
                within(presentValue * RELATIVE));
        assertEquals(0.051, fromYield.getDouble(Measures.YIELD));

        final Quote zSpreadQuote = Quote.ofZSpread(0.0123, TRADE, market);
        final Analysis fromSpread = engine.analyze(bond, zSpreadQuote, Measures.PRESENT_VALUE, Measures.Z_SPREAD);
        final double atSpread = calcPresentValueAtZSpread(bond, 0.0123, TRADE, settle,
                scenario.requireFactor(market.getDiscountCurveSymbol()), scenario);
        assertThat(fromSpread.getDouble(Measures.PRESENT_VALUE)).isCloseTo(atSpread, within(atSpread * RELATIVE));
        assertEquals(0.0123, fromSpread.getDouble(Measures.Z_SPREAD));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("YIELD and Z_SPREAD from a price, and the price from a yield and a z-spread, are the primitive "
            + "path's, bit for bit (R-37)")
    void againstThePrimitivePath(final String name, final AbstractBond bond, final double price) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));
        final PriceQuote quote = Quote.ofPrice(price, TRADE, market);
        final PreparedInstrument prepared = engine.prepare(bond, TRADE, quote.getSettleDate());
        final Analysis analysis = engine.analyze(bond, quote, Measures.YIELD, Measures.Z_SPREAD);
        assertEquals(prepared.yieldFromPrice(price), analysis.getDouble(Measures.YIELD));
        assertEquals(prepared.zSpreadFromPrice(price), analysis.getDouble(Measures.Z_SPREAD));
        // The other two of R-37's comparisons: the price from a yield and from a z-spread. Settled mid-period, a
        // coupon bond's accrued interest is not zero; a zero accrues none.
        if (!(bond instanceof ZeroCouponBond)) {
            assertThat(bond.accruedInterest(quote.getSettleDate(), scenario)).isNotZero();
        }
        for (final double yield : new double[] {0.03, 0.055}) {
            assertEquals(prepared.priceFromYield(yield), engine.analyze(bond, Quote.ofYield(yield, TRADE, market),
                    Measures.PRICE).getDouble(Measures.PRICE));
        }
        for (final double spread : new double[] {-0.002, 0.0123}) {
            assertEquals(prepared.priceFromZSpread(spread), engine.analyze(bond,
                    Quote.ofZSpread(spread, TRADE, market), Measures.PRICE).getDouble(Measures.PRICE));
        }
    }

    @Test
    @DisplayName("a bond whose last coupon floats: its measures read the index from the scenario, and a missing index "
            + "is MISSING_DATA")
    void floatingCoupon() {
        final FixedCouponBond bond = floating();
        final Market market = bond.getMarket();
        final Scenario scenario = withIndex(scenario(market, 0.04), 0.03);
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario).build());
        final Analysis analysis = engine.analyze(bond, quote, Measures.PRICE, Measures.PRESENT_VALUE,
                Measures.ACCRUED, Measures.YIELD, Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE);
        final double accrued = bond.accruedInterest(quote.getSettleDate(), scenario);
        assertEquals(bond.getPriceConvention().presentValueFromPrice(101.0, accrued),
                analysis.getDouble(Measures.PRESENT_VALUE));
        assertEquals(accrued, analysis.getDouble(Measures.ACCRUED));
        // The yield is calc's on the whole schedule, the floating coupon included, as the terms give it (until #74
        // FixedCouponBond's own yield methods read the schedule it was built with, not getCashflows()).
        assertEquals(CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), TRADE, quote.getSettleDate(),
                101.0, bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(),
                scenario, bond.getPricingTerms().getDiscountTo()), analysis.getDouble(Measures.YIELD));
        final ZeroRateCurve curve = scenario.requireFactor(market.getDiscountCurveSymbol());
        assertEquals(calcZSpread(bond, 101.0, TRADE, quote.getSettleDate(), curve, scenario),
                analysis.getDouble(Measures.Z_SPREAD));
        // An option-free bond redeems at maturity.
        assertEquals(bond.getMaturityDate(), analysis.get(Measures.Z_SPREAD_REDEMPTION_DATE));

        final Analysis missing = PricingEngine.of(PricingContext.builder(scenario(market, 0.04)).build())
                .analyze(bond, quote, Measures.PRICE, Measures.YIELD, Measures.Z_SPREAD);
        assertEquals(101.0, missing.getDouble(Measures.PRICE));
        for (final Measure<Double> measure : List.of(Measures.YIELD, Measures.Z_SPREAD)) {
            assertEquals(MeasureErrorKind.MISSING_DATA, ((MeasureResult.Failure<?>) missing.result(measure))
                    .kind());
        }
    }

    @Test
    @DisplayName("settled inside its floating coupon's period, a bond whose last coupon floats accrues on that coupon, "
            + "and its price from a z-spread is calc's on its cash flows")
    void accruedInsideTheFloatingCoupon() {
        final FixedCouponBond bond = floating();
        final Market market = bond.getMarket();
        // The floating coupon accrues from 15 January 2030; traded on 4 March 2030, it settles in that period.
        final LocalDate trade = LocalDate.of(2030, 3, 4);
        final ZSpreadQuote quote = Quote.ofZSpread(0.004, trade, market);
        final LocalDate settle = quote.getSettleDate();
        final Scenario scenario = withIndex(Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(),
                flat(settle.minusDays(10), 0.04)), 0.03);
        final double accrued = CashflowCalculations.accruedInterest(bond.getCashflows(), settle, scenario);
        // The floating coupon is added beside the last fixed one, so the accrued interest is the fixed coupon's and
        // the floating one's: more than the fixed coupons', which the bond accrued on alone until #74.
        assertThat(accrued).isGreaterThan(CashflowCalculations.accruedFixedInterest(bond.getCashflows(), settle));
        assertEquals(accrued, bond.accruedInterest(settle, scenario));
        final Analysis analysis = PricingEngine.of(PricingContext.forInstrument(bond, scenario)).analyze(bond, quote,
                Measures.ACCRUED, Measures.PRICE);
        assertEquals(accrued, analysis.getDouble(Measures.ACCRUED));
        final double price = CashflowZSpreadCalculations.priceFromZSpread(bond.getCashflows(), trade, settle, 0.004,
                scenario.requireFactor(market.getDiscountCurveSymbol()), bond.getOptions(), bond.getOptionConvention(),
                scenario, bond.getPriceConvention());
        assertThat(analysis.getDouble(Measures.PRICE)).isCloseTo(price, within(Math.abs(price) * RELATIVE));
        assertThat(bond.priceFromQuote(quote, scenario)).isCloseTo(price, within(Math.abs(price) * RELATIVE));
    }

    @Test
    @DisplayName("a benchmark spread quote is priced and yields as the bond's; a yield quote on a basis of its own is "
            + "priced on it, gives that yield on it and solves the terms'")
    void spreadAndBasisQuotes() {
        final FixedCouponBond bond = treasury();
        final Market market = bond.getMarket();
        final Scenario scenario = withIndex(scenario(market, 0.04), 0.035);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));
        final SpreadQuote spread = Quote.ofSpread(0.012, INDEX, TRADE, market);
        final Analysis fromSpread = engine.analyze(bond, spread, Measures.PRICE, Measures.YIELD);
        final double spreadYield = spread.asYieldQuote(scenario).getValue();
        assertThat(fromSpread.getDouble(Measures.PRICE)).isCloseTo(calcPrice(bond, spreadYield, bond.getYieldBasis(),
                TRADE, spread.getSettleDate(), scenario), within(100 * RELATIVE));
        assertEquals(spreadYield, fromSpread.getDouble(Measures.YIELD));

        final InterestRateBasis annual = InterestRateBases.DEFAULT;
        final YieldQuote onAnnual = new YieldQuote(0.05, TRADE, spread.getSettleDate(), market, annual);
        final Analysis fromYield = engine.analyze(bond, onAnnual, Measures.PRICE, Measures.yield(annual),
                Measures.YIELD);
        assertThat(fromYield.getDouble(Measures.PRICE)).isCloseTo(calcPrice(bond, 0.05, annual, TRADE,
                onAnnual.getSettleDate(), scenario), within(100 * RELATIVE));
        assertEquals(0.05, fromYield.getDouble(Measures.yield(annual)));
        // On the terms' own basis the yield is solved, and differs from the quoted annual one.
        assertThat(fromYield.getDouble(Measures.YIELD)).isNotEqualTo(0.05);
        assertEquals(calcYield(bond, fromYield.getDouble(Measures.PRICE), TRADE, onAnnual.getSettleDate(), scenario),
                fromYield.getDouble(Measures.YIELD));
    }

    @Test
    @DisplayName("a bullet's OAS under DiscountingModel is its z-spread, bit for bit, from every quote (R-16, D-8)")
    void oasIsTheZSpread() {
        final FixedCouponBond bond = treasury();
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));
        for (final Quote quote : new Quote[] {Quote.ofPrice(96.5, TRADE, market), Quote.ofYield(0.05, TRADE, market),
                Quote.ofZSpread(0.0123, TRADE, market), Quote.ofOAS(0.0123, TRADE, market)}) {
            final Analysis analysis = engine.analyze(bond, quote, Measures.Z_SPREAD, Measures.OAS,
                    Measures.Z_SPREAD_DURATION, Measures.OAS_DURATION, Measures.Z_SPREAD_CONVEXITY,
                    Measures.OAS_CONVEXITY);
            assertEquals(analysis.getDouble(Measures.Z_SPREAD), analysis.getDouble(Measures.OAS), quote.toString());
            assertEquals(analysis.getDouble(Measures.Z_SPREAD_DURATION), analysis.getDouble(Measures.OAS_DURATION));
            assertEquals(analysis.getDouble(Measures.Z_SPREAD_CONVEXITY),
                    analysis.getDouble(Measures.OAS_CONVEXITY));
        }
        final Analysis fromZSpread = engine.analyze(bond, Quote.ofZSpread(0.0123, TRADE, market), Measures.OAS);
        assertEquals(0.0123, fromZSpread.getDouble(Measures.OAS));
        final Analysis fromOas = engine.analyze(bond, Quote.ofOAS(0.0123, TRADE, market), Measures.Z_SPREAD);
        assertEquals(0.0123, fromOas.getDouble(Measures.Z_SPREAD));
    }

    @Test
    @DisplayName("the lives are the z-spread walk's, for a bullet and for a callable under DiscountingModel")
    void lives() {
        for (final AbstractBond bond : new AbstractBond[] {treasury(), callable()}) {
            final Market market = bond.getMarket();
            final Scenario scenario = scenario(market, 0.04);
            final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
            final Analysis analysis = PricingEngine.of(marketContext(bond, scenario)).analyze(bond, quote,
                    Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE, Measures.Z_SPREAD_REDEMPTION_DATE);
            final ZeroRateCurve curve = scenario.requireFactor(market.getDiscountCurveSymbol());
            // The maximum life is the years on the curve's day count to the date the z-spread walk redeems to.
            assertEquals(Math.max(0.0, curve.getDayCount().yearFraction(quote.getSettleDate(),
                    analysis.get(Measures.Z_SPREAD_REDEMPTION_DATE))), analysis.getDouble(Measures.MAXIMUM_LIFE));
            // A bullet pays its one principal at maturity, so its average life is its maximum life.
            if (!bond.hasOptions()) {
                assertEquals(analysis.getDouble(Measures.MAXIMUM_LIFE), analysis.getDouble(Measures.AVERAGE_LIFE),
                        1e-12);
            }
        }
        // The callable, 6% to 2035 callable at 100 from 1 March 2030, under its market's ALL_OPTIMAL at a z-spread
        // s over a flat 4% curve: wherever 4% + s is below the coupon, the bond's value at each exercise date is
        // above the call price, so the issuer calls at the first, 1 March 2030 (worked by hand from the coupon and
        // the discount rate). The maximum life is the years to it on the curve's day count.
        final FixedCouponBond callable = callable();
        final Market market = callable.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final Analysis analysis = PricingEngine.of(marketContext(callable, scenario)).analyze(callable, quote,
                Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE, Measures.MAXIMUM_LIFE);
        assertThat(0.04 + analysis.getDouble(Measures.Z_SPREAD)).isLessThan(0.06);
        final LocalDate firstCall = LocalDate.of(2030, 3, 1);
        assertEquals(firstCall, analysis.get(Measures.Z_SPREAD_REDEMPTION_DATE));
        assertEquals(scenario.requireFactor(market.getDiscountCurveSymbol()).getDayCount()
                .yearFraction(quote.getSettleDate(), firstCall), analysis.getDouble(Measures.MAXIMUM_LIFE), 1e-12);
    }

    @Test
    @DisplayName("a premium callable priced to maturity whose worst redemption is a call at 102: WORST_PRICE is 102 "
            + "and REDEMPTION_PRICE 100")
    void worstPriceOfAPremiumCall() {
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.08)
                .addFullCallOption()
                    .setPrice(102.0)
                    .setEuropeanOptionStyle()
                        .setExpirationDate(LocalDate.of(2028, 3, 1))
                        .done()
                    .done()
                .build();
        final Scenario scenario = scenario(bond.getMarket(), 0.04);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario)
                .setOptionConvention(com.soliscode.quant.option.OptionConventions.ALL_NEVER).build())
                .analyze(bond, Quote.ofPrice(115.0, TRADE, bond.getMarket()), Measures.WORST_PRICE,
                        Measures.REDEMPTION_PRICE, Measures.WORST_DATE, Measures.REDEMPTION_DATE);
        assertThat(analysis.getDouble(Measures.WORST_PRICE)).isCloseTo(102.0, within(1e-12));
        assertThat(analysis.getDouble(Measures.REDEMPTION_PRICE)).isCloseTo(100.0, within(1e-12));
        assertEquals(LocalDate.of(2028, 3, 1), analysis.get(Measures.WORST_DATE));
        assertEquals(LocalDate.of(2035, 3, 1), analysis.get(Measures.REDEMPTION_DATE));
    }
}
