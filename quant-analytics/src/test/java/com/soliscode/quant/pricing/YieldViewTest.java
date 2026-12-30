/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntToDoubleFunction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/// The engine with a yield view and with a scale of the exercise prices (F-002 design section 5). The money amounts
/// here are 2.5 times the quoted ones, so a view of the quoted amounts with a unit of 2.5 must give the price of the
/// same bond priced in money over 2.5, and every other measure as it was.
@DisplayName("A yield view and an exercise scale in the engine")
class YieldViewTest {

    private static final double UNIT = 2.5;
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate CALL = LocalDate.of(2028, 3, 1);
    private static final LocalDate MATURITY = LocalDate.of(2031, 3, 1);
    private static final Symbol<Double> INDEX = Symbol.of("T-0092 index", Double.class);
    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final BondMarket MARKET = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).setDefaultSettlementDateOffset(0).build();
    private static final CashflowSchedule MONEY = bullet(100.0 * UNIT);
    private static final CashflowSchedule QUOTED = bullet(100.0);
    /// 6% on 100 for the 134 days of 30/360 from 1 September to 15 January.
    private static final double QUOTED_ACCRUED = 6.0 * 134 / 360;
    /// Every measure that is a number and does not need a volatility.
    private static final List<Measure<Double>> MONEY_MEASURES = List.of(Measures.PRESENT_VALUE, Measures.ACCRUED,
            Measures.YIELD, Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY, Measures.DV01,
            Measures.YIELD_TO_WORST, Measures.Z_SPREAD, Measures.Z_SPREAD_DURATION, Measures.AVERAGE_LIFE);

    private static CashflowSchedule bullet(final double notional) {
        final FixedRate rate = new FixedRate(0.06, BASIS.withCompounding(CompoundingMethod.SIMPLE));
        final List<Cashflow> flows = new ArrayList<>();
        for (LocalDate start = LocalDate.of(2025, 3, 1); start.isBefore(MATURITY); start = start.plusMonths(6)) {
            flows.add(new FixedCoupon(rate, start, start.plusMonths(6)));
        }
        flows.add(new FullPrincipalPayment(MATURITY));
        return CashflowSchedule.of(flows, notional);
    }

    private static CashflowInstrument.Builder builder(final PriceConvention convention) {
        return CashflowInstrument.builder(MONEY, MARKET, BASIS, convention);
    }

    /// A call of the original notional at a price for it.
    private static List<EmbeddedOption> call(final double price) {
        return List.of(new EmbeddedFullCallOption(price, new EuropeanOptionStyle(CALL, 0), false));
    }

    private static YieldFlows quoted() {
        return YieldFlows.of(QUOTED, QUOTED_ACCRUED).withUnit(UNIT);
    }

    private static Scenario curve() {
        return AnalyzeAgainstBondTest.scenario(MARKET, 0.04);
    }

    private static PricingEngine engine(final Scenario scenario, final OptionConvention convention) {
        return PricingEngine.of(PricingContext.builder(scenario).setOptionConvention(convention)
                .setModel(DiscountingModel.INSTANCE).build());
    }

    private static Analysis analyze(final PricingEngine engine, final Priceable instrument, final Quote quote) {
        final LinkedHashSet<Measure<?>> all = new LinkedHashSet<>(MONEY_MEASURES);
        all.add(Measures.PRICE);
        all.add(Measures.PRICE_TO_WORST);
        all.add(Measures.REDEMPTION_PRICE);
        return engine.analyze(instrument, quote, all);
    }

    static List<PriceConvention> conventions() {
        return List.of(PriceConvention.CLEAN_PRICE, PriceConvention.DIRTY_PRICE);
    }

    @ParameterizedTest
    @MethodSource("conventions")
    @DisplayName("a view in another unit gives the money price over the unit, and every other measure as it was")
    void unitOfTheQuote(final PriceConvention convention) {
        final CashflowInstrument inMoney = builder(convention).setOptions(call(255.0)).build();
        // The call's price is for the original notional, in money: over the unit it is the quote's.
        final CashflowInstrument inUnits = builder(convention).setOptions(call(255.0))
                .setYieldView((date, scenario) -> quoted().withExerciseScale(1.0 / UNIT)).build();
        final PricingEngine engine = engine(curve(), OptionConventions.ALL_OPTIMAL);
        final Quote[][] quotes = {
            {Quote.ofPrice(260.0, SETTLE, MARKET), Quote.ofPrice(260.0 / UNIT, SETTLE, MARKET)},
            {Quote.ofYield(0.05, SETTLE, MARKET), Quote.ofYield(0.05, SETTLE, MARKET)},
            {Quote.ofZSpread(0.01, SETTLE, MARKET), Quote.ofZSpread(0.01, SETTLE, MARKET)},
        };
        for (final Quote[] pair : quotes) {
            final Analysis expected = analyze(engine, inMoney, pair[0]);
            final Analysis actual = analyze(engine, inUnits, pair[1]);
            for (final Measure<Double> measure : MONEY_MEASURES) {
                final double value = expected.getDouble(measure);
                assertThat(actual.getDouble(measure)).as("%s from %s", measure.getName(), pair[1])
                        .isCloseTo(value, within(1e-9 * Math.max(1.0, Math.abs(value))));
            }
            for (final Measure<Double> price : List.of(Measures.PRICE, Measures.PRICE_TO_WORST,
                    Measures.REDEMPTION_PRICE)) {
                assertThat(actual.getDouble(price)).as("%s from %s", price.getName(), pair[1])
                        .isCloseTo(expected.getDouble(price) / UNIT, within(1e-9 * 100.0));
            }
        }
        final PreparedInstrument money = engine.prepare(inMoney, SETTLE, SETTLE);
        final PreparedInstrument units = engine.prepare(inUnits, SETTLE, SETTLE);
        assertThat(units.priceFromYield(0.05)).isCloseTo(money.priceFromYield(0.05) / UNIT, within(1e-9));
        assertThat(units.priceFromZSpread(0.01)).isCloseTo(money.priceFromZSpread(0.01) / UNIT, within(1e-9));
        assertThat(units.yieldFromPrice(104.0)).isCloseTo(money.yieldFromPrice(260.0), within(1e-9));
        assertThat(units.zSpreadFromPrice(104.0)).isCloseTo(money.zSpreadFromPrice(260.0), within(1e-9));
    }

    @Test
    @DisplayName("the view's basis takes the terms' place, and a basis the caller names takes both's")
    void basisOrder() {
        final InterestRateBasis annual = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);
        final CashflowInstrument viewed = builder(PriceConvention.CLEAN_PRICE)
                .setYieldView((date, scenario) -> quoted().withBasis(annual)).build();
        final Quote quote = Quote.ofPrice(104.0, SETTLE, MARKET);
        final PricingEngine engine = engine(Scenario.empty(), OptionConventions.ALL_NEVER);
        final double own = engine.analyze(viewed, quote, Measures.YIELD).getDouble(Measures.YIELD);
        final double named = engine.analyze(viewed, quote, Measures.yield(BASIS)).getDouble(Measures.yield(BASIS));
        // One yield compounded twice a year is the other compounded once: (1 + y/2)^2 = 1 + Y.
        assertThat((1.0 + named / 2.0) * (1.0 + named / 2.0) - 1.0).isCloseTo(own, within(1e-7));
        assertThat(own).isNotCloseTo(named, within(1e-4));
    }

    @Test
    @DisplayName("the view is asked once for a call of analyze, and once to prepare")
    void askedOnce() {
        final AtomicInteger asked = new AtomicInteger();
        final CashflowInstrument viewed = builder(PriceConvention.CLEAN_PRICE).setOptions(call(255.0))
                .setYieldView((date, scenario) -> {
                    asked.incrementAndGet();
                    return quoted().withExerciseScale(1.0 / UNIT);
                }).build();
        final PricingEngine engine = engine(curve(), OptionConventions.ALL_OPTIMAL);
        analyze(engine, viewed, Quote.ofPrice(104.0, SETTLE, MARKET));
        assertThat(asked).hasValue(1);
        final PreparedInstrument prepared = engine.prepare(viewed, SETTLE, SETTLE);
        prepared.yieldFromPrice(prepared.priceFromYield(0.05));
        assertThat(asked).hasValue(2);
    }

    @Test
    @DisplayName("a cache shared by two scenarios keeps each one's view, though the terms do not depend on one")
    void cachedByScenario() {
        // The view's cash flows are the scenario's index times the quoted ones.
        final CashflowInstrument viewed = builder(PriceConvention.CLEAN_PRICE).setYieldView((date, scenario) ->
                YieldFlows.of(bullet(100.0 * scenario.requireFactor(INDEX)), 0.0)).build();
        assertThat(viewed.getPricingTerms().isScenarioDependent()).isFalse();
        final PricingCache cache = PricingCache.bounded(16);
        final double[] prices = new double[2];
        for (int i = 0; i < 2; i++) {
            final Scenario scenario = Scenario.of(INDEX, 1.0 + i);
            prices[i] = PricingEngine.of(PricingContext.builder(scenario).setCache(cache).build())
                    .analyze(viewed, Quote.ofYield(0.05, SETTLE, MARKET), Measures.PRICE).getDouble(Measures.PRICE);
        }
        assertThat(prices[1]).isCloseTo(2.0 * prices[0], within(1e-9));
    }

    /// An instrument of terms of its own, whose accrued interest `CashflowInstrument` does not let a caller set.
    private record Accruing(PricingTerms terms) implements Priceable {

        @Override
        public BondMarket getMarket() {
            return MARKET;
        }

        @Override
        public PricingTerms getPricingTerms() {
            return terms;
        }
    }

    private static PricingTerms.Builder dirtyTerms(final boolean withView) {
        final PricingTerms.Builder terms = PricingTerms.builder(MONEY, MARKET.getMarketConvention(),
                PriceConvention.DIRTY_PRICE).setYieldBasis(BASIS);
        return withView ? terms.setYieldView((date, scenario) -> quoted()) : terms;
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("a dirty price needs no accrued interest, so where it is missing only ACCRUED fails")
    void dirtyPriceWithoutAccruedInterest(final boolean withView) {
        final PricingTerms.DateAmount none = (date, scenario) -> scenario.requireFactor(INDEX);
        final Priceable expected = new Accruing(dirtyTerms(withView).build());
        final Priceable instrument = new Accruing(dirtyTerms(withView).setAccruedInterest(none).build());
        final PricingEngine engine = engine(curve(), OptionConventions.ALL_NEVER);
        for (final Quote quote : List.of(Quote.ofPrice(withView ? 104.0 : 260.0, SETTLE, MARKET),
                Quote.ofYield(0.05, SETTLE, MARKET), Quote.ofZSpread(0.01, SETTLE, MARKET))) {
            final Analysis analysis = analyze(engine, instrument, quote);
            final Analysis whole = analyze(engine, expected, quote);
            assertFails(analysis, Measures.ACCRUED, MeasureErrorKind.MISSING_DATA);
            for (final Measure<Double> measure : List.of(Measures.PRICE, Measures.PRICE_TO_WORST,
                    Measures.PRESENT_VALUE, Measures.YIELD, Measures.DV01, Measures.Z_SPREAD)) {
                assertThat(analysis.getDouble(measure)).as("%s from %s", measure.getName(), quote)
                        .isEqualTo(whole.getDouble(measure));
            }
        }
        final PreparedInstrument prepared = engine.prepare(instrument, SETTLE, SETTLE);
        final PreparedInstrument whole = engine.prepare(expected, SETTLE, SETTLE);
        assertThat(prepared.priceFromYield(0.05)).isEqualTo(whole.priceFromYield(0.05));
        assertThat(prepared.priceFromZSpread(0.01)).isEqualTo(whole.priceFromZSpread(0.01));
    }

    private static void assertFails(final Analysis analysis, final Measure<?> measure, final MeasureErrorKind kind) {
        final MeasureResult.Failure<?> failure = assertInstanceOf(MeasureResult.Failure.class,
                analysis.result(measure), measure.getName());
        assertThat(failure.kind()).as(measure.getName()).isEqualTo(kind);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("a view that throws fails what needs it: everything from a price or a yield, and from a z-spread the "
            + "prices and the yields alone")
    void viewThatThrows(final boolean missing) {
        final CashflowInstrument viewed = builder(PriceConvention.CLEAN_PRICE).setYieldView((date, scenario) -> {
            if (missing) {
                scenario.requireFactor(INDEX);
            }
            throw new IllegalArgumentException("no quote on " + date);
        }).build();
        final MeasureErrorKind kind = missing ? MeasureErrorKind.MISSING_DATA : MeasureErrorKind.INVALID_INPUT;
        final PricingEngine engine = engine(curve(), OptionConventions.ALL_NEVER);
        for (final Quote quote : List.of(Quote.ofPrice(104.0, SETTLE, MARKET),
                Quote.ofYield(0.05, SETTLE, MARKET))) {
            final Analysis analysis = analyze(engine, viewed, quote);
            for (final Measure<?> measure : MONEY_MEASURES) {
                assertFails(analysis, measure, kind);
            }
            assertFails(analysis, Measures.PRICE, kind);
            assertFails(analysis, Measures.PRICE_TO_WORST, kind);
        }
        final Analysis analysis = engine.analyze(viewed, Quote.ofZSpread(0.01, SETTLE, MARKET), Measures.PRICE,
                Measures.PRICE_TO_WORST, Measures.YIELD, Measures.yield(BASIS), Measures.DV01, Measures.YIELD_TO_WORST,
                Measures.PRESENT_VALUE, Measures.ACCRUED, Measures.Z_SPREAD, Measures.OAS, Measures.AVERAGE_LIFE);
        for (final Measure<?> measure : List.of(Measures.PRICE, Measures.PRICE_TO_WORST, Measures.YIELD,
                Measures.yield(BASIS), Measures.DV01, Measures.YIELD_TO_WORST)) {
            assertFails(analysis, measure, kind);
        }
        for (final Measure<?> measure : List.of(Measures.PRESENT_VALUE, Measures.ACCRUED, Measures.Z_SPREAD,
                Measures.OAS, Measures.AVERAGE_LIFE)) {
            assertThat(analysis.result(measure).isValue()).as(measure.getName()).isTrue();
        }
        assertThatThrownBy(() -> engine.prepare(viewed, SETTLE, SETTLE))
                .isInstanceOf(missing ? MissingFactorException.class : IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a discount bond's view must be one principal payment")
    void discountBondView() {
        final CashflowSchedule redemption = CashflowSchedule.of(List.of(new FullPrincipalPayment(MATURITY)), 100.0);
        final TimeMeasure measure = TimeMeasure.discountBond(List.of(),
                MARKET.getMarketConvention().getZeroCouponConvention());
        final Quote quote = Quote.ofYield(0.05, SETTLE, MARKET);
        final PricingEngine engine = engine(Scenario.empty(), OptionConventions.ALL_NEVER);

        final CashflowInstrument one = CashflowInstrument.builder(redemption, MARKET, BASIS,
                PriceConvention.CLEAN_PRICE).setTimeMeasure(measure)
                .setYieldView((date, scenario) -> YieldFlows.of(redemption, 0.0)).build();
        // 5 years and 46 days of 30/360 from 15 January 2026 to 1 March 2031.
        assertThat(engine.analyze(one, quote, Measures.PRICE).getDouble(Measures.PRICE))
                .isCloseTo(100.0 * Math.pow(1.025, -2.0 * (5.0 + 46.0 / 360.0)), within(1e-9));

        final CashflowInstrument coupons = CashflowInstrument.builder(redemption, MARKET, BASIS,
                PriceConvention.CLEAN_PRICE).setTimeMeasure(measure)
                .setYieldView((date, scenario) -> YieldFlows.of(QUOTED, 0.0)).build();
        assertFails(engine.analyze(coupons, quote, Measures.YIELD), Measures.YIELD, MeasureErrorKind.INVALID_INPUT);
    }

    /// The present value in money of the coupons to the call and of 250 times a scale there, at a yield, each payment
    /// discounted by hand: n half-years less the 134/180 of one gone.
    private static double calledAt(final double scale, final double yield) {
        double value = 0.0;
        for (int n = 1; n <= 5; n++) {
            value += (n == 5 ? 7.5 + 250.0 * scale : 7.5) * Math.pow(1.0 + yield / 2.0, -(n - 134.0 / 180.0));
        }
        return value;
    }

    @Test
    @DisplayName("the terms' scale multiplies the exercise price in the test and in the payment, not the interest")
    void exerciseScaleOnTheYield() {
        final Quote quote = Quote.ofYield(0.05, SETTLE, MARKET);
        final PricingEngine engine = engine(Scenario.empty(), OptionConventions.ALL_OPTIMAL);
        // At 5% the bond is worth more than its call price of 250 on the call date, and less than 1.2 times it.
        for (final double scale : new double[] {1.0, 0.9}) {
            final CashflowInstrument scaled = builder(PriceConvention.DIRTY_PRICE).setOptions(call(250.0))
                    .setExerciseScale((date, scenario) -> date.equals(CALL) ? scale : Double.NaN).build();
            final Analysis analysis = engine.analyze(scaled, quote, Measures.PRICE, Measures.REDEMPTION_PRICE,
                    Measures.REDEMPTION_DATE);
            assertThat(analysis.getDouble(Measures.PRICE)).isCloseTo(calledAt(scale, 0.05), within(1e-9));
            assertThat(analysis.getDouble(Measures.REDEMPTION_PRICE)).isCloseTo(250.0 * scale, within(1e-9));
            assertThat(analysis.get(Measures.REDEMPTION_DATE)).isEqualTo(CALL);
        }
        final CashflowInstrument dear = builder(PriceConvention.DIRTY_PRICE).setOptions(call(250.0))
                .setExerciseScale((date, scenario) -> 1.2).build();
        final CashflowInstrument never = builder(PriceConvention.DIRTY_PRICE).build();
        assertThat(engine.analyze(dear, quote, Measures.PRICE).getDouble(Measures.PRICE))
                .isEqualTo(engine.analyze(never, quote, Measures.PRICE).getDouble(Measures.PRICE));
    }

    @Test
    @DisplayName("the terms' scale is on the z-spread's walk and the lattice, with a view or without")
    void exerciseScaleOnTheCurve() {
        final Scenario scenario = curve();
        final var zeros = scenario.requireFactor(MARKET.getDiscountCurveSymbol());
        double expected = 0.0;
        for (final Cashflow flow : MONEY.remaining(SETTLE, scenario)) {
            if (!flow.isPrincipal() && !flow.getDate().isAfter(CALL)) {
                expected += 7.5 * zeros.discountFactor(SETTLE, flow.getDate(), 0.01);
            }
        }
        expected += 250.0 * 0.9 * zeros.discountFactor(SETTLE, CALL, 0.01);

        final CashflowInstrument scaled = builder(PriceConvention.DIRTY_PRICE).setOptions(call(250.0))
                .setExerciseScale((date, s) -> 0.9)
                .setYieldView((date, s) -> quoted().withExerciseScale(0.9 / UNIT)).build();
        assertThat(engine(scenario, OptionConventions.ALL_OPTIMAL).analyze(scaled,
                Quote.ofZSpread(0.01, SETTLE, MARKET), Measures.PRESENT_VALUE).getDouble(Measures.PRESENT_VALUE))
                .isCloseTo(expected, within(1e-9));
        // At a volatility of zero the lattice is the curve.
        final PricingEngine lattice = PricingEngine.of(PricingContext.builder(scenario.overrideFactor(
                MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(0.0)))
                .setOptionConvention(OptionConventions.ALL_OPTIMAL)
                .setModel(LatticeModel.bdt(LatticeModel.Scope.ALL)).build());
        final Quote oas = Quote.ofOAS(0.0, SETTLE, MARKET);
        final double onLattice = lattice.analyze(scaled, oas, Measures.PRESENT_VALUE)
                .getDouble(Measures.PRESENT_VALUE);
        final double onCurve = engine(scenario, OptionConventions.ALL_OPTIMAL).analyze(scaled,
                Quote.ofZSpread(0.0, SETTLE, MARKET), Measures.PRESENT_VALUE).getDouble(Measures.PRESENT_VALUE);
        assertThat(onLattice).isCloseTo(onCurve, within(1e-6));
    }

    /// The present value in money with 100 of the 250 called at 250 for the whole, times 0.9: every coupon to the call,
    /// 90 there, and three fifths of what is left. The eleven coupons from 1 March 2026 end at maturity, the fifth is
    /// at the call.
    private static double partlyCalled(final IntToDoubleFunction discountFactor) {
        double value = 100.0 * 0.9 * discountFactor.applyAsDouble(5) + 0.6 * 250.0 * discountFactor.applyAsDouble(11);
        for (int n = 1; n <= 11; n++) {
            value += (n <= 5 ? 7.5 : 0.6 * 7.5) * discountFactor.applyAsDouble(n);
        }
        return value;
    }

    @Test
    @DisplayName("a partial exercise pays its share at the scale, on the yield's walk, the curve and the lattice")
    void exerciseScaleOnAPartialCall() {
        final OptionConvention proportional = new OptionConvention.Builder()
                .setDefaultStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL).build();
        final CashflowInstrument scaled = builder(PriceConvention.DIRTY_PRICE).setOptions(List.of(
                new EmbeddedPartialCallOption(250.0, 100.0, new EuropeanOptionStyle(CALL, 0), false)))
                .setExerciseScale((date, scenario) -> 0.9).build();
        final Scenario scenario = curve().overrideFactor(MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
        final double onYield = engine(scenario, proportional).analyze(scaled,
                Quote.ofYield(0.05, SETTLE, MARKET), Measures.PRICE).getDouble(Measures.PRICE);
        assertThat(onYield).isCloseTo(partlyCalled(n -> Math.pow(1.025, -(n - 134.0 / 180.0))), within(1e-9));

        final var zeros = scenario.requireFactor(MARKET.getDiscountCurveSymbol());
        final double byHand = partlyCalled(n -> zeros.discountFactor(SETTLE,
                LocalDate.of(2025, 9, 1).plusMonths(6L * n), 0.0));
        final double onCurve = engine(scenario, proportional).analyze(scaled,
                Quote.ofZSpread(0.0, SETTLE, MARKET), Measures.PRESENT_VALUE).getDouble(Measures.PRESENT_VALUE);
        assertThat(onCurve).isCloseTo(byHand, within(1e-9));
        final double onLattice = PricingEngine.of(PricingContext.builder(scenario)
                .setOptionConvention(proportional)
                .setModel(LatticeModel.bdt(LatticeModel.Scope.ALL)).build())
                .analyze(scaled, Quote.ofOAS(0.0, SETTLE, MARKET), Measures.PRESENT_VALUE)
                .getDouble(Measures.PRESENT_VALUE);
        assertThat(onLattice).isCloseTo(byHand, within(1e-6));
    }

    @Test
    @DisplayName("a discount bond's call is at the scale")
    void exerciseScaleOnADiscountBond() {
        // Called at 90 x 0.9 = 81; at 5% the redemption is worth 86.2 on the call date, so 90 itself is not paid.
        final CashflowInstrument zero = CashflowInstrument.builder(
                CashflowSchedule.of(List.of(new FullPrincipalPayment(MATURITY)), 100.0), MARKET, BASIS,
                PriceConvention.CLEAN_PRICE).setTimeMeasure(TimeMeasure.discountBond(List.of(),
                        MARKET.getMarketConvention().getZeroCouponConvention()))
                .setOptions(call(90.0)).setExerciseScale((date, scenario) -> 0.9).build();
        assertThat(engine(Scenario.empty(), OptionConventions.ALL_OPTIMAL).analyze(zero,
                Quote.ofYield(0.05, SETTLE, MARKET), Measures.PRICE).getDouble(Measures.PRICE))
                .isCloseTo(81.0 * Math.pow(1.025, -(5.0 - 134.0 / 180.0)), within(1e-9));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY})
    @DisplayName("a scale that is not positive and finite on an exercise date is refused, naming it")
    void exerciseScaleRefused(final double scale) {
        final CashflowInstrument scaled = builder(PriceConvention.CLEAN_PRICE).setOptions(call(250.0))
                .setExerciseScale((date, scenario) -> scale).build();
        final PricingEngine engine = engine(curve(), OptionConventions.ALL_OPTIMAL);
        final Analysis analysis = engine.analyze(scaled, Quote.ofPrice(250.0, SETTLE, MARKET), Measures.PRESENT_VALUE,
                Measures.YIELD, Measures.Z_SPREAD);
        assertThat(analysis.result(Measures.PRESENT_VALUE).isValue()).isTrue();
        for (final Measure<Double> measure : List.of(Measures.YIELD, Measures.Z_SPREAD)) {
            final MeasureResult.Failure<Double> failure = assertInstanceOf(MeasureResult.Failure.class,
                    analysis.result(measure));
            assertThat(failure.kind()).isEqualTo(MeasureErrorKind.INVALID_INPUT);
            assertThat(failure.message()).contains("exerciseScale").contains(CALL.toString());
        }
        assertThatIllegalArgumentException().isThrownBy(() -> engine.prepare(scaled, SETTLE, SETTLE))
                .withMessageContaining("exerciseScale");
    }

    @Test
    @DisplayName("a view's defaults, its copies with one change, and what it refuses")
    void yieldFlows() {
        final YieldFlows plain = YieldFlows.of(QUOTED, 1.0);
        assertThat(plain.unit()).isEqualTo(1.0);
        assertThat(plain.exerciseScale().at(CALL, Scenario.empty())).isEqualTo(1.0);
        assertThat(plain.basis()).isEmpty();
        assertThat(plain.referenceRate()).isNaN();
        assertThat(plain.notionalScale()).isEqualTo(1.0);

        final YieldFlows full = plain.withUnit(2.0).withExerciseScale(3.0).withBasis(BASIS).withReferenceRate(0.04)
                .withNotionalScale(0.5);
        assertThat(full.withUnit(2.0).withExerciseScale(3.0).withBasis(BASIS).withReferenceRate(0.04).notionalScale())
                .isEqualTo(0.5);
        assertThat(full.cashflows()).isSameAs(QUOTED);
        assertThat(full.accruedInterest()).isEqualTo(1.0);
        assertThat(full.unit()).isEqualTo(2.0);
        assertThat(full.exerciseScale().at(CALL, Scenario.empty())).isEqualTo(3.0);
        assertThat(full.basis()).contains(BASIS);
        assertThat(full.referenceRate()).isEqualTo(0.04);
        for (final double unit : new double[] {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> plain.withUnit(unit)).withMessageContaining("unit");
            assertThatIllegalArgumentException().isThrownBy(() -> plain.withNotionalScale(unit))
                    .withMessageContaining("notionalScale");
        }
        assertThatIllegalArgumentException().isThrownBy(() -> YieldFlows.of(QUOTED, Double.NaN))
                .withMessageContaining("accruedInterest");
        for (final double rate : new double[] {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> plain.withReferenceRate(rate))
                    .withMessageContaining("referenceRate");
        }
        assertThat(full.withReferenceRate(Double.NaN).referenceRate()).isNaN();
    }
}
