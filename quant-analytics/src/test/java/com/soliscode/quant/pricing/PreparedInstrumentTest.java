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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.instrument.AbstractBond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.DiscreteCurve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The primitive path (F-001 requirements R-37, design section 14.1) against the bonds' own methods, which run the
/// same compiled evaluation and solve: under a context that sets the market's yield settings, as the bonds use them,
/// each of the four methods gives the bond's value bit for bit. The figures are the bonds'; F-006's and F-007's tests
/// check those against independent sources.
@DisplayName("The primitive path")
class PreparedInstrumentTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final String BENCHMARK_KEY = "T-0070 Prepared Benchmark";
    private static final Symbol<RatePath> BENCHMARK = Symbol.of(BENCHMARK_KEY, RatePath.class);
    /// 30/360, refusing a date after 2028, as a calendar day count refuses the years it does not cover.
    private static final DayCount REFUSES_AFTER_2028 = new DayCount() {
        @Override
        public String name() {
            return "30/360 to 2028";
        }

        @Override
        public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
            return DayCounts.THIRTY_360_ISDA.daysBetween(firstDate, secondDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
            if (secondDate.getYear() > 2028) {
                throw new IllegalStateException("no year fraction to " + secondDate);
            }
            return DayCounts.THIRTY_360_ISDA.yearFraction(firstDate, secondDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate,
                final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
            return yearFraction(firstDate, secondDate);
        }
    };

    private static FixedCouponBond treasury() {
        return FixedCouponBond.builder()
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 2, 15))
                .setMaturityDate(LocalDate.of(2055, 2, 15))
                .setAnnualRate(0.045)
                .build();
    }

    private static FixedCouponBond callable() {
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

    private static ZeroCouponBond zero() {
        return new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setOfferingYield(0.04)
                .addOption(new EmbeddedFullCallOption(90.0, new AmericanOptionStyle(LocalDate.of(2029, 1, 15),
                        LocalDate.of(2031, 1, 15), 0), false))
                .build();
    }

    /// A 5% bond whose last coupon floats on [#BENCHMARK].
    private static final class FloatingLastCouponBond extends FixedCouponBond {

        private final CashflowSchedule floatingCashflows;

        FloatingLastCouponBond(final FixedCouponBond bond) {
            super(bond, bond.getOptionConvention());
            final List<Cashflow> cashflows = new ArrayList<>(bond.getCashflows());
            final FloatingRate rate = new FloatingRate(BENCHMARK_KEY, 1.0, 0.01, InterestRateBases.DEFAULT,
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

    private static FixedCouponBond floating() {
        return new FloatingLastCouponBond(FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2030, 7, 15))
                .setAnnualRate(0.05)
                .build());
    }

    private static ZeroRateCurve flat(final LocalDate base, final double rate) {
        return new ZeroRateCurve.Builder()
                .setBaseDate(base)
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, rate)
                .addPoint(40.0, rate)
                .build();
    }

    private static Scenario scenario(final Market market, final double curveRate, final double benchmarkRate) {
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        return Scenario.empty()
                .overrideFactor(market.getDiscountCurveSymbol(), flat(settle.minusDays(10), curveRate))
                .overrideFactor(BENCHMARK, new ConstantRatePath(benchmarkRate, InterestRateBases.DEFAULT, 0.5));
    }

    private static PricingContext marketContext(final AbstractBond bond, final Scenario scenario) {
        return PricingContext.builder(scenario)
                .setYieldSolverConfig(bond.getMarket().getMarketConvention().getYieldSolverConfig().orElse(null))
                .build();
    }

    private static PreparedInstrument prepare(final AbstractBond bond, final PricingContext context) {
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, bond.getMarket()).getSettleDate();
        return PricingEngine.of(context).prepare(bond, TRADE, settle);
    }

    static Stream<Arguments> bonds() {
        return Stream.of(Arguments.of("US Treasury 30-year bullet", treasury()),
                Arguments.of("callable", callable()), Arguments.of("callable zero", zero()),
                Arguments.of("floating last coupon", floating()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("each method gives the bond's value, bit for bit, and each pair is a round trip")
    void againstTheBond(final String name, final AbstractBond bond) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04, 0.03);
        final PreparedInstrument prepared = prepare(bond, marketContext(bond, scenario));
        for (final double yield : new double[] {0.02, 0.045, 0.07}) {
            final double price = priceFromYield(bond, yield, scenario);
            assertEquals(price, prepared.priceFromYield(yield), "price from yield");
            final double solved = yieldFromPrice(bond, price, scenario);
            assertEquals(solved, prepared.yieldFromPrice(price), "yield from price");
            assertThat(solved).isCloseTo(yield, within(1e-5));
        }
        for (final double spread : new double[] {-0.005, 0.0, 0.012}) {
            final double price = bond.priceFromZSpread(Quote.ofZSpread(spread, TRADE, market), scenario);
            assertEquals(price, prepared.priceFromZSpread(spread), "price from z-spread");
            final double solved = bond.zSpreadFromPrice(Quote.ofPrice(price, TRADE, market), scenario);
            assertEquals(solved, prepared.zSpreadFromPrice(price), "z-spread from price");
            assertThat(solved).isCloseTo(spread, within(1e-5));
        }
    }

    /// The bond's price from a yield. [FloatingLastCouponBond] adds its coupon through `getCashflows()`, which
    /// `FixedCouponBond`'s yield methods do not read (they read the schedule it was built with), so its price is
    /// `calc`'s on the whole schedule, as its terms give it; the z-spread methods read `getCashflows()`.
    private static double priceFromYield(final AbstractBond bond, final double yield, final Scenario scenario) {
        if (bond instanceof FloatingLastCouponBond) {
            final LocalDate settle = Quote.ofPrice(100.0, TRADE, bond.getMarket()).getSettleDate();
            return CashflowYieldCalculations.priceFromYield(bond.getCashflows(), TRADE, settle, yield,
                    bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(),
                    scenario, bond.getPricingTerms().getDiscountTo());
        }
        return bond.priceFromYield(Quote.ofYield(yield, TRADE, bond.getMarket()), scenario);
    }

    /// The bond's yield from a price, as [#priceFromYield(AbstractBond, double, Scenario)] says; the default market
    /// sets no yield solver, so `calc`'s form without one.
    private static double yieldFromPrice(final AbstractBond bond, final double price, final Scenario scenario) {
        if (bond instanceof FloatingLastCouponBond) {
            final LocalDate settle = Quote.ofPrice(100.0, TRADE, bond.getMarket()).getSettleDate();
            return CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), TRADE, settle, price,
                    bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(),
                    scenario, bond.getPricingTerms().getDiscountTo());
        }
        return bond.yieldFromPrice(Quote.ofPrice(price, TRADE, bond.getMarket()), scenario);
    }

    static Stream<Arguments> onePaymentLeft() {
        final ZeroCouponBond zero = new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setOfferingYield(0.04)
                .build();
        // A Treasury bullet traded in its final coupon period: the last coupon and the principal are one payment.
        return Stream.of(Arguments.of("option-free zero", zero, TRADE),
                Arguments.of("Treasury bullet in its final period", treasury(), LocalDate.of(2054, 12, 1)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("onePaymentLeft")
    @DisplayName("one payment left: the bond's closed form, bounded only by settings the context gives")
    void closedForm(final String name, final AbstractBond bond, final LocalDate trade) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04, 0.03);
        final LocalDate settle = Quote.ofPrice(100.0, trade, market).getSettleDate();
        final PreparedInstrument withMarket = PricingEngine.of(marketContext(bond, scenario))
                .prepare(bond, trade, settle);
        for (final double yield : new double[] {0.01, 0.05, 0.09}) {
            final double price = bond.priceFromYield(Quote.ofYield(yield, trade, market), scenario);
            assertEquals(price, withMarket.priceFromYield(yield));
            assertEquals(bond.yieldFromPrice(Quote.ofPrice(price, trade, market), scenario),
                    withMarket.yieldFromPrice(price));
        }
        // A yield of 30%, outside the default bounds [-0.10, 0.20]: the closed form is returned under a bare context,
        // and refused under one that gives the default settings.
        final PreparedInstrument bare = PricingEngine.of(PricingContext.builder(scenario).build())
                .prepare(bond, trade, settle);
        final double far = bare.priceFromYield(0.3);
        assertThat(bare.yieldFromPrice(far)).isCloseTo(0.3, within(1e-12));
        final PreparedInstrument bounded = PricingEngine.of(PricingContext.builder(scenario)
                .setYieldSolverConfig(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG).build())
                .prepare(bond, trade, settle);
        assertEquals(com.soliscode.quant.math.solver.SolverException.Reason.NO_BRACKET, assertThrows(
                com.soliscode.quant.math.solver.SolverException.class, () -> bounded.yieldFromPrice(far))
                .getReason());
    }

    @Test
    @DisplayName("a discount bond's terms pay what their redemption pays, at a premium too")
    void premiumRedemption() {
        final LocalDate maturity = LocalDate.of(2031, 1, 15);
        final com.soliscode.quant.market.BondMarket market = Markets.US_TREASURY_BOND_MARKET;
        final CashflowSchedule schedule = CashflowSchedule.of(List.of(
                new com.soliscode.quant.cashflows.FullPrincipalPayment(maturity, 105.0, 100.0)), 100.0);
        final com.soliscode.quant.rate.InterestRateBasis basis = InterestRateBases.DEFAULT;
        final Priceable premium = new Priceable() {
            @Override
            public Market getMarket() {
                return market;
            }

            @Override
            public PricingTerms getPricingTerms() {
                return PricingTerms.builder(schedule, market.getMarketConvention(),
                        com.soliscode.quant.market.PriceConvention.CLEAN_PRICE)
                        .setYieldBasis(basis)
                        .setTimeMeasure(TimeMeasure.discountBond(List.of(),
                                market.getMarketConvention().getZeroCouponConvention()))
                        .build();
            }
        };
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .prepare(premium, TRADE, settle);
        // One payment of 105 at maturity, its scheduled date, the date the Treasury market discounts to.
        assertEquals(105.0 * basis.discountFactor(0.04, settle, maturity), prepared.priceFromYield(0.04));
        assertThat(prepared.yieldFromPrice(prepared.priceFromYield(0.04))).isCloseTo(0.04, within(1e-12));
    }

    /// A call of the caller's own that reads a factor of the scenario to decide its exercise.
    private static final class FactorReadingCall extends EmbeddedFullCallOption {

        FactorReadingCall() {
            super(100.0, new AmericanOptionStyle(LocalDate.of(2029, 1, 15), LocalDate.of(2031, 1, 15), 0), false);
        }

        @Override
        public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
                final double originalNotional, final double currentNotional, final Scenario scenario) {
            scenario.requireFactor(BENCHMARK);
            return super.isExercised(presentValue, strategy, originalNotional, currentNotional, scenario);
        }
    }

    @Test
    @DisplayName("a discount bond's options read the context's scenario on the primitive path")
    void discountBondOptionsReadTheScenario() {
        final ZeroCouponBond zero = new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setOfferingYield(0.04)
                .addOption(new FactorReadingCall())
                .build();
        final Scenario scenario = scenario(zero.getMarket(), 0.04, 0.03);
        final PreparedInstrument prepared = prepare(zero, PricingContext.builder(scenario).build());
        assertThat(prepared.yieldFromPrice(prepared.priceFromYield(0.05))).isCloseTo(0.05, within(1e-5));
    }

    @Test
    @DisplayName("a curve that does not reach maturity fails the z-spread's calls alone")
    void shortCurve() {
        final FixedCouponBond bond = treasury();
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, bond.getMarket()).getSettleDate();
        final ZeroRateCurve shortCurve = new ZeroRateCurve.Builder(new DiscreteCurve.Builder()
                .setHigherExtrapolation(ExtrapolationMethods.NONE))
                .setBaseDate(settle)
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, 0.04)
                .addPoint(2.0, 0.04)
                .build();
        final Scenario scenario = Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(),
                shortCurve);
        final PreparedInstrument prepared = prepare(bond, PricingContext.builder(scenario).build());
        assertThat(prepared.yieldFromPrice(prepared.priceFromYield(0.04))).isCloseTo(0.04, within(1e-5));
        final Class<? extends RuntimeException> refusal = assertThrows(RuntimeException.class,
                () -> shortCurve.getAtDate(bond.getMaturityDate())).getClass();
        assertEquals(refusal, assertThrows(RuntimeException.class, () -> prepared.priceFromZSpread(0.01)).getClass());
        assertEquals(refusal, assertThrows(RuntimeException.class, () -> prepared.zSpreadFromPrice(100.0)).getClass());

        // A bond settled after its last cash flow, on a curve that ends two years before that settlement: with
        // nothing to discount, the curve is asked nothing, and the price is the walk's zero, as before.
        final LocalDate late = LocalDate.of(2056, 1, 1);
        final ZeroRateCurve early = new ZeroRateCurve.Builder(new DiscreteCurve.Builder()
                .setHigherExtrapolation(ExtrapolationMethods.NONE))
                .setBaseDate(LocalDate.of(2052, 1, 1))
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, 0.04)
                .addPoint(2.0, 0.04)
                .build();
        final PreparedInstrument matured = PricingEngine.of(PricingContext.builder(Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), early)).build()).prepare(bond, late, late);
        assertEquals(0.0, matured.priceFromZSpread(0.01));

        // A curve whose day count refuses the bond's later dates: prepare and the yield ask it nothing.
        final ZeroRateCurve refusing = new ZeroRateCurve.Builder()
                .setBaseDate(settle)
                .setBasis(new com.soliscode.quant.rate.InterestRateBasis(
                        REFUSES_AFTER_2028,
                        com.soliscode.quant.rate.CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL))
                .addPoint(0.5, 0.04)
                .addPoint(2.0, 0.04)
                .build();
        final PreparedInstrument onRefusing = prepare(bond, PricingContext.builder(Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), refusing)).build());
        assertThat(onRefusing.yieldFromPrice(onRefusing.priceFromYield(0.04))).isCloseTo(0.04, within(1e-5));
        assertThrows(IllegalStateException.class, () -> onRefusing.priceFromZSpread(0.01));
    }

    @Test
    @DisplayName("floating cash flows are read from the context's scenario")
    void floatingUnderTwoScenarios() {
        final FixedCouponBond bond = floating();
        final Scenario low = scenario(bond.getMarket(), 0.04, 0.02);
        final Scenario high = scenario(bond.getMarket(), 0.04, 0.06);
        final PreparedInstrument underLow = prepare(bond, marketContext(bond, low));
        final PreparedInstrument underHigh = prepare(bond, marketContext(bond, high));
        final double lowPrice = priceFromYield(bond, 0.05, low);
        final double highPrice = priceFromYield(bond, 0.05, high);
        assertEquals(lowPrice, underLow.priceFromYield(0.05));
        assertEquals(highPrice, underHigh.priceFromYield(0.05));
        assertThat(highPrice).isGreaterThan(lowPrice);
        // The scenario is part of the compile step's key for terms that depend on it.
        assertNotEquals(underLow.yieldKey(), underHigh.yieldKey());
    }

    @Test
    @DisplayName("the compile key holds the scenario for floating cash flows or options, and tells forms apart")
    void compileKey() {
        final FixedCouponBond bullet = treasury();
        final Scenario one = scenario(bullet.getMarket(), 0.04, 0.03);
        final Scenario two = scenario(bullet.getMarket(), 0.04, 0.03);
        assertEquals(prepare(bullet, PricingContext.builder(one).build()).yieldKey(),
                prepare(bullet, PricingContext.builder(two).build()).yieldKey());
        final FixedCouponBond withCall = callable();
        assertNotEquals(prepare(withCall, PricingContext.builder(one).build()).yieldKey(),
                prepare(withCall, PricingContext.builder(two).build()).yieldKey());
        final PreparedInstrument prepared = prepare(bullet, PricingContext.builder(one).build());
        assertNotEquals(prepared.yieldKey(), prepared.spreadKey());
        assertNotEquals(prepared.yieldKey(), prepare(treasury(), PricingContext.builder(one).build()).yieldKey());
        assertNull(prepare(bullet, PricingContext.builder(Scenario.empty()).build()).spreadKey());
    }

    @Test
    @DisplayName("without settings of its own, a solve takes section 12.4's defaults and bounds no closed form")
    void defaultSettings() {
        final FixedCouponBond bond = treasury();
        final Scenario scenario = scenario(bond.getMarket(), 0.04, 0.03);
        final PreparedInstrument prepared = prepare(bond, PricingContext.builder(scenario).build());
        final double price = prepared.priceFromYield(0.045);
        // The default yield config's accuracy is 1e-5 on the yield.
        assertThat(prepared.yieldFromPrice(price)).isCloseTo(0.045, within(1e-5));
        assertThat(prepared.zSpreadFromPrice(prepared.priceFromZSpread(0.01))).isCloseTo(0.01, within(1e-5));
        // A yield outside the default bounds [-0.10, 0.20] cannot be solved.
        final double far = prepared.priceFromYield(0.3);
        assertThrows(com.soliscode.quant.math.solver.SolverException.class, () -> prepared.yieldFromPrice(far));
    }

    @Test
    @DisplayName("the context's settings, BRENT among them, are each variable's")
    void contextSettings() {
        final FixedCouponBond bond = callable();
        final Scenario scenario = scenario(bond.getMarket(), 0.04, 0.03);
        final SolverConfig brent = new SolverConfig(SolverMethod.BRENT, 1e-10, 1e-8, 200, -0.5, 1.0);
        final PreparedInstrument prepared = prepare(bond, PricingContext.builder(scenario)
                .setYieldSolverConfig(brent).setZSpreadSolverConfig(brent).build());
        assertThat(prepared.yieldFromPrice(prepared.priceFromYield(0.3))).isCloseTo(0.3, within(1e-9));
        assertThat(prepared.zSpreadFromPrice(prepared.priceFromZSpread(0.25))).isCloseTo(0.25, within(1e-9));
    }

    @Test
    @DisplayName("each method refuses a value that is not finite, naming it")
    void refusesNonFinite() {
        final FixedCouponBond bond = treasury();
        final PreparedInstrument prepared = prepare(bond,
                PricingContext.builder(scenario(bond.getMarket(), 0.04, 0.03)).build());
        assertThat(assertThrows(IllegalArgumentException.class, () -> prepared.priceFromYield(Double.NaN)))
                .hasMessageContaining("yield");
        assertThat(assertThrows(IllegalArgumentException.class,
                () -> prepared.yieldFromPrice(Double.POSITIVE_INFINITY))).hasMessageContaining("price");
        assertThat(assertThrows(IllegalArgumentException.class,
                () -> prepared.priceFromZSpread(Double.NEGATIVE_INFINITY))).hasMessageContaining("spread");
        assertThat(assertThrows(IllegalArgumentException.class, () -> prepared.zSpreadFromPrice(Double.NaN)))
                .hasMessageContaining("price");
    }

    @Test
    @DisplayName("without the market's curve, the z-spread methods throw and the yield methods still work")
    void noCurve() {
        final FixedCouponBond bond = treasury();
        final PreparedInstrument prepared = prepare(bond, PricingContext.builder(Scenario.empty()).build());
        assertThrows(MissingFactorException.class, () -> prepared.priceFromZSpread(0.01));
        assertThrows(MissingFactorException.class, () -> prepared.zSpreadFromPrice(100.0));
        assertThat(prepared.yieldFromPrice(prepared.priceFromYield(0.04))).isCloseTo(0.04, within(1e-5));
    }

    @Test
    @DisplayName("a yield or z-spread is refused where no cash flow remains")
    void nothingRemains() {
        final FixedCouponBond bond = treasury();
        final LocalDate late = LocalDate.of(2056, 1, 1);
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(
                scenario(bond.getMarket(), 0.04, 0.03)).build()).prepare(bond, late, late);
        assertThrows(IllegalArgumentException.class, () -> prepared.yieldFromPrice(100.0));
        assertThrows(IllegalArgumentException.class, () -> prepared.zSpreadFromPrice(100.0));
        assertEquals(0.0, prepared.priceFromYield(0.04));
    }

    @Test
    @DisplayName("terms with no yield basis have no yield, but a z-spread")
    void noYieldBasis() {
        final FixedCouponBond bond = treasury();
        final Priceable noBasis = new Priceable() {
            @Override
            public Market getMarket() {
                return bond.getMarket();
            }

            @Override
            public PricingTerms getPricingTerms() {
                return PricingTerms.builder(bond.getCashflows(), bond.getMarket().getMarketConvention(),
                        bond.getPriceConvention()).build();
            }
        };
        final Scenario scenario = scenario(bond.getMarket(), 0.04, 0.03);
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(scenario).build())
                .prepare(noBasis, TRADE, Quote.ofPrice(100.0, TRADE, bond.getMarket()).getSettleDate());
        assertThrows(IllegalStateException.class, () -> prepared.priceFromYield(0.04));
        assertThrows(IllegalStateException.class, () -> prepared.yieldFromPrice(100.0));
        assertEquals(bond.priceFromZSpread(Quote.ofZSpread(0.01, TRADE, bond.getMarket()), scenario),
                prepared.priceFromZSpread(0.01));
    }

    @Test
    @DisplayName("the engine refuses a null instrument or date, naming it, and keeps its context")
    void engine() {
        final PricingContext context = PricingContext.builder(Scenario.empty()).build();
        final PricingEngine engine = PricingEngine.of(context);
        assertEquals(context, engine.getContext());
        assertThat(assertThrows(NullPointerException.class, () -> PricingEngine.of(null))).hasMessage("context");
        assertThat(assertThrows(NullPointerException.class, () -> engine.prepare(null, TRADE, TRADE)))
                .hasMessage("instrument");
        assertThat(assertThrows(NullPointerException.class, () -> engine.prepare(treasury(), null, TRADE)))
                .hasMessage("tradeDate");
        assertThat(assertThrows(NullPointerException.class, () -> engine.prepare(treasury(), TRADE, null)))
                .hasMessage("settleDate");
    }

    @Test
    @DisplayName("a context's settings are its builder's, and toBuilder and withScenario keep them")
    void context() {
        final Scenario scenario = Scenario.empty();
        final PricingContext bare = PricingContext.builder(scenario).build();
        assertEquals(scenario, bare.getScenario());
        assertThat(bare.getYieldSolverConfig()).isEmpty();
        assertThat(bare.getZSpreadSolverConfig()).isEmpty();
        final SolverConfig yieldConfig = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG;
        final SolverConfig spreadConfig = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG;
        final PricingContext set = PricingContext.builder(scenario).setYieldSolverConfig(yieldConfig)
                .setZSpreadSolverConfig(spreadConfig).build();
        final Scenario other = Scenario.empty().overrideFactor(BENCHMARK,
                new ConstantRatePath(0.01, InterestRateBases.DEFAULT, 0.5));
        final PricingContext moved = set.withScenario(other);
        assertEquals(other, moved.getScenario());
        assertEquals(Optional.of(yieldConfig), moved.getYieldSolverConfig());
        assertEquals(Optional.of(spreadConfig), moved.toBuilder().build().getZSpreadSolverConfig());
        assertThrows(NullPointerException.class, () -> PricingContext.builder(null));
        assertThrows(NullPointerException.class, () -> set.withScenario(null));
    }

    @Test
    @DisplayName("a bond's terms are its own, and a zero's times are a discount bond's")
    void bondTerms() {
        final ZeroCouponBond zero = zero();
        final PricingTerms terms = zero.getPricingTerms();
        assertThat(terms.getTimeMeasure()).isEqualTo(TimeMeasure.discountBond(zero.getPeriodDates(),
                zero.getMarket().getMarketConvention().getZeroCouponConvention()));
        assertEquals(zero.getCashflows(), terms.getCashflows());
        assertEquals(zero.getOptions(), terms.getOptions());
        final OptionConvention convention = zero.getOptionConvention();
        assertEquals(convention, terms.getDefaultOptionConvention());
        assertEquals(Optional.of(zero.getYieldBasis()), terms.getYieldBasis());
        final FixedCouponBond bullet = treasury();
        assertEquals(TimeMeasure.couponPeriods(List.of()), bullet.getPricingTerms().getTimeMeasure());
        assertThat(bullet.getPricingTerms().isScenarioDependent()).isFalse();
        assertThat(floating().getPricingTerms().isScenarioDependent()).isTrue();
    }
}
