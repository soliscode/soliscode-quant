/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Month;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.LatticeModel;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PerpetualTail;
import com.soliscode.quant.pricing.PreparedInstrument;
import com.soliscode.quant.pricing.Priceable;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.PeriodicCompounding;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.within;

/// The value of a perpetual bond (F-002 requirements R-21, design section 6): against the closed form of the UK Debt
/// Management Office for undated gilts, against 6,000 years of payments added up outside the code, and with calls.
@DisplayName("A perpetual bond")
class PerpetualBondTest {

    private static final double EXACT = 1e-10;
    private static final LocalDate START = LocalDate.of(2025, 12, 1);
    private static final LocalDate SETTLE = LocalDate.of(2026, 2, 10);
    private static final LocalDate TRADE = SETTLE.minusDays(1);
    private static final LocalDate CALL = LocalDate.of(2030, 6, 1);
    private static final BondMarket TREASURY = Markets.US_TREASURY_BOND_MARKET;
    /// The share of the first period left at settlement: 111 of its 182 days.
    private static final double FIRST = 111.0 / 182.0;
    private static final double ACCRUED = 2.5 * 71.0 / 182.0;
    /// A caller's compounding that does not say it is geometric.
    private static final Compounding OWN = new PeriodicCompounding() { };

    private static Leg.Builder perpetual(final LocalDate start, final CouponTerms coupon,
            final ScheduleTerms schedule) {
        return TestLegs.leg(start, start.plusYears(1)).setMaturity(Maturity.perpetual())
                .addCoupons(new CouponSegment(start, coupon, schedule));
    }

    private static Bond.Builder treasury() {
        return Bond.builder().setMarket(TREASURY).setLeg(perpetual(START, actual(0.05),
                TestLegs.months(6).build()).build());
    }

    /// A coupon on Actual/Actual (ICMA), as a gilt's is.
    private static CouponTerms actual(final double rate) {
        return TestLegs.fixed(rate).setBasis(TestLegs.basis(DayCounts.ACTUAL_ACTUAL_ICMA)).build();
    }

    private static Quote priceOf(final double price, final Market market) {
        return new PriceQuote(price, TRADE, SETTLE, market);
    }

    private static Quote yieldOf(final double yield, final Market market) {
        return new YieldQuote(yield, TRADE, SETTLE, market);
    }

    private static Analysis analyze(final Priceable bond, final Quote quote, final Measure<?>... measures) {
        return PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond, quote,
                Set.of(measures));
    }

    private static MeasureErrorKind failure(final MeasureResult<?> result) {
        assertThat(result.isValue()).as(result.toString()).isFalse();
        return ((MeasureResult.Failure<?>) result).kind();
    }

    /// The DMO's formula for undated gilts, dirty: v^(r/s)·[d1 + d2·v + c·v²/(f·(1 − v))] (*Formulae for Calculating
    /// Gilt Prices from Yields*, 3rd edition, 2005, pages 17 to 19), with v = 1/(1 + y/f).
    private static double dmo(final double yield, final double annual, final int frequency, final double share) {
        final double v = 1.0 / (1.0 + yield / frequency);
        final double each = annual / frequency;
        return Math.pow(v, share) * (each + each * v + annual * v * v / (frequency * (1.0 - v)));
    }

    @ParameterizedTest(name = "at a yield of {0}")
    @ValueSource(doubles = {0.002, 0.01, 0.03, 0.05, 0.12})
    @DisplayName("agrees with the DMO's closed form for undated gilts, and its yield is the one priced from")
    void closedForm(final double yield) {
        final Bond bond = treasury().build();
        final Analysis analysis = analyze(bond, yieldOf(yield, TREASURY), Measures.PRESENT_VALUE, Measures.PRICE);
        final double dirty = dmo(yield, 5.0, 2, FIRST);

        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(dirty, within(EXACT));
        assertThat(analysis.get(Measures.PRICE)).isCloseTo(dirty - ACCRUED, within(EXACT));
        assertThat(analyze(bond, priceOf(dirty - ACCRUED, TREASURY), Measures.YIELD).get(Measures.YIELD))
                .isCloseTo(yield, within(1e-7));
    }

    @Test
    @DisplayName("has the derivatives of the closed form in its yield")
    void derivatives() {
        final Analysis analysis = analyze(treasury().build(), yieldOf(0.04, TREASURY), Measures.MODIFIED_DURATION,
                Measures.MODIFIED_CONVEXITY);
        final double step = 1e-4;
        final double up = dmo(0.04 + step, 5.0, 2, FIRST);
        final double down = dmo(0.04 - step, 5.0, 2, FIRST);
        final double value = dmo(0.04, 5.0, 2, FIRST);

        // Central differences, good to about step² times the third derivative over the value, some 1e4.
        assertThat(analysis.get(Measures.MODIFIED_DURATION)).isCloseTo((down - up) / (2.0 * step * value),
                within(3e-4));
        assertThat(analysis.get(Measures.MODIFIED_CONVEXITY)).isCloseTo((up - 2.0 * value + down) / step / step / value,
                within(2e-2));
    }

    @Test
    @DisplayName("does not depend on how far the coupons are made")
    void horizon() {
        final EmbeddedOption late = new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(
                LocalDate.of(2260, 6, 1), 0), false);
        final Bond near = treasury().build();
        final Bond far = treasury().addOption(late).build();

        assertThat(near.getPricingTerms().getPerpetualTail()).contains(new PerpetualTail(LocalDate.of(2186, 6, 1),
                LocalDate.of(2190, 6, 1)));
        assertThat(far.getPricingTerms().getPerpetualTail().orElseThrow().last()).isEqualTo(LocalDate.of(2310, 6, 1));
        for (final double yield : new double[] {0.005, 0.02, 0.05}) {
            // The Treasury market's convention exercises no option.
            assertThat(analyze(far, yieldOf(yield, TREASURY), Measures.PRESENT_VALUE).get(Measures.PRESENT_VALUE))
                    .isCloseTo(analyze(near, yieldOf(yield, TREASURY), Measures.PRESENT_VALUE)
                            .get(Measures.PRESENT_VALUE), within(EXACT));
        }
    }

    @Test
    @DisplayName("that pays every nine months agrees with its closed form, 3.75/((1 + y)^0.75 - 1)")
    void nineMonths() {
        final LocalDate start = LocalDate.of(2026, 3, 1);
        final Bond bond = Bond.builder().setYieldBasis(annual(DayCounts.THIRTY_360_ISDA)).setLeg(perpetual(start,
                TestLegs.fixed(0.05).build(), unadjusted(9)).build()).build();

        assertThat(bond.getPricingTerms().getPerpetualTail().map(tail -> tail.cycleStart().plusYears(12)
                .equals(tail.last()))).contains(true);
        for (final double yield : new double[] {0.01, 0.05}) {
            assertThat(analyze(bond, new YieldQuote(yield, start, start, bond.getMarket()), Measures.PRESENT_VALUE)
                    .get(Measures.PRESENT_VALUE)).isCloseTo(3.75 / (Math.pow(1.0 + yield, 0.75) - 1.0), within(EXACT));
        }
    }

    private static InterestRateBasis annual(final DayCount dayCount) {
        return new InterestRateBasis(dayCount, CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    }

    private static ScheduleTerms unadjusted(final int months) {
        return TestLegs.months(months).setCouponAdjustment(DateAdjustments.NONE).build();
    }

    /// A 5% annual coupon on Actual/365, settling on 1 January 2026, when it starts. The expected values are of 6,000
    /// years of payments, added up to 40 digits in Python.
    @ParameterizedTest(name = "yield {0}, coupon periods {1}")
    @CsvSource({
        "0.05, false,  99.998363964273, 1e-7", "0.03, false, 166.665016979714, 2e-6",
        "0.01, false, 499.998348193248, 2e-5", "0.05, true,  100.066387666659, 3e-6",
        "0.03, true,  166.777511673180, 9e-5", "0.01, true,  500.330774861359, 4e-3"})
    @DisplayName("whose coupon varies with the days is within the errors that the design states")
    void varyingCoupon(final double yield, final boolean couponPeriods, final double exact, final double error) {
        final LocalDate start = LocalDate.of(2026, 1, 1);
        final Bond.Builder builder = Bond.builder().setLeg(perpetual(start, TestLegs.fixed(0.05)
                .setBasis(TestLegs.basis(DayCounts.ACTUAL_365_FIXED)).build(), unadjusted(12)).build());
        final Bond bond = couponPeriods ? builder.setMarket(TREASURY).build()
                : builder.setYieldBasis(annual(DayCounts.ACTUAL_365_FIXED)).build();
        final double value = analyze(bond, new YieldQuote(yield, start, start, bond.getMarket()),
                Measures.PRESENT_VALUE).get(Measures.PRESENT_VALUE);

        // "About" the figure of the table: no more than twice it, and no better than a tenth.
        assertThat(Math.abs(value - exact)).isBetween(error / 10.0, error * 2.0);
    }

    /// The same, with its interest following its dates to Monday from a weekend and its discounting not. The expected
    /// values are Python's too.
    @ParameterizedTest(name = "yield {0}")
    @CsvSource({"0.05, 100.072350997537, 1e-4", "0.03, 166.783474704038, 3e-3", "0.01, 500.336686334229, 0.3"})
    @DisplayName("whose interest follows weekends that its discounting does not is within the errors stated")
    void weekends(final double yield, final double exact, final double error) {
        final LocalDate start = LocalDate.of(2026, 1, 1);
        final LegCashflows cashflows = CashflowGenerator.generate(perpetual(start, TestLegs.fixed(0.05)
                .setBasis(TestLegs.basis(DayCounts.ACTUAL_365_FIXED)).build(), TestLegs.months(12)
                .setInterestFollowsAdjustment(true).build()).build());
        final InterestRateBasis basis = treasury().setLeg(perpetual(start, TestLegs.fixed(0.05).build(),
                unadjusted(12)).build()).build().getYieldBasis();
        final PricingTerms terms = PricingTerms.builder(cashflows.schedule(), MarketConvention.DEFAULT,
                        PriceConvention.DIRTY_PRICE).setYieldBasis(basis)
                .setDiscountTo(cashflow -> cashflow.getScheduledDate().withDayOfMonth(1))
                .setPerpetualTail(cashflows.tail().orElseThrow()).build();
        final double value = analyze(new OfTerms(terms), new YieldQuote(yield, start, start,
                Markets.DEFAULT_BOND_MARKET), Measures.PRESENT_VALUE).get(Measures.PRESENT_VALUE);

        assertThat(value).isCloseTo(exact, within(2.0 * error));
    }

    /// An instrument of nothing but its terms.
    private record OfTerms(PricingTerms terms) implements Priceable {

        @Override
        public Market getMarket() {
            return Markets.DEFAULT_BOND_MARKET;
        }

        @Override
        public PricingTerms getPricingTerms() {
            return terms;
        }
    }

    @Test
    @DisplayName("on a US corporate market takes its yield basis on the grid of its coupons")
    void corporate() {
        final BondMarket market = Markets.US_CORPORATE_BOND_MARKET;
        final Bond bond = Bond.builder().setMarket(market).setLeg(perpetual(START, TestLegs.fixed(0.06).build(),
                TestLegs.months(6).build()).build()).build();

        assertThat(bond.isPerpetual()).isTrue();
        assertThatIllegalStateException().isThrownBy(bond::getMaturityDate);
        assertThat(bond.getYieldBasis().getFrequency()).isEqualTo(Frequency.SEMIANNUAL);
        // 111 of the 180 days on 30/360 from 10 February to 1 June.
        assertThat(analyze(bond, yieldOf(0.055, market), Measures.PRESENT_VALUE).get(Measures.PRESENT_VALUE))
                .isCloseTo(dmo(0.055, 6.0, 2, 111.0 / 180.0), within(EXACT));
    }

    @Test
    @DisplayName("on a curve is worth its payments on the curve's rates, and its spreads and bumps have values")
    void onCurve() {
        final Bond bond = treasury().build();
        final ZeroRateCurve curve = Floaters.curve(SETTLE, 0.05, 0.05);
        final Scenario scenario = Scenario.of(TREASURY.getDiscountCurveSymbol(), curve);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario).build());

        // Added up in Python over 6,000 years, each payment on the weekday it is made.
        assertThat(engine.analyze(bond, Quote.ofZSpread(0.0, TRADE, SETTLE, TREASURY), Set.of(Measures.PRESENT_VALUE))
                .get(Measures.PRESENT_VALUE)).isCloseTo(99.650509608480, within(1e-3));
        final Analysis analysis = engine.analyze(bond, priceOf(80.0, TREASURY), Set.of(Measures.Z_SPREAD, Measures.OAS,
                Measures.EFFECTIVE_DURATION, Measures.Z_SPREAD_DURATION, Measures.Z_SPREAD_REDEMPTION_DATE,
                Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE));
        final double spread = analysis.get(Measures.Z_SPREAD);
        assertThat(analysis.get(Measures.OAS)).isCloseTo(spread, within(1e-9));
        assertThat(engine.analyze(bond, Quote.ofZSpread(spread, TRADE, SETTLE, TREASURY), Set.of(Measures.PRICE))
                .get(Measures.PRICE)).isCloseTo(80.0, within(1e-4));
        // The bump of a flat curve moves the value as its spread does, but for the third order, h²/y³ for a value of
        // 1/y: 0.026 for the bump h of 0.0025 at a rate y of 0.0625.
        assertThat(analysis.get(Measures.EFFECTIVE_DURATION)).isCloseTo(analysis.get(Measures.Z_SPREAD_DURATION),
                within(3e-2));
        for (final Measure<?> measure : List.of(Measures.Z_SPREAD_REDEMPTION_DATE, Measures.AVERAGE_LIFE,
                Measures.MAXIMUM_LIFE)) {
            assertThat(failure(analysis.result(measure))).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        }
        final PreparedInstrument prepared = engine.prepare(bond, TRADE, SETTLE);
        assertThat(prepared.priceFromZSpread(prepared.zSpreadFromPrice(80.0))).isCloseTo(80.0, within(1e-4));
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.priceFromZSpread(-0.05))
                .withMessageStartingWith("spread");
    }

    // ----------------------------------------------------------------------------------------------------------------
    // No finite value
    // ----------------------------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "at a yield of {0}")
    @ValueSource(doubles = {0.0, -0.01, -3.0})
    @DisplayName("has no finite value at a yield of 0 or less, and a quote of one is refused")
    void noFiniteValue(final double yield) {
        final Bond bond = treasury().build();
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .prepare(bond, TRADE, SETTLE);

        final Analysis analysis = analyze(bond, yieldOf(yield, TREASURY), Measures.PRICE, Measures.PRICE_TO_WORST);
        assertThat(failure(analysis.result(Measures.PRICE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThat(failure(analysis.result(Measures.PRICE_TO_WORST))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.priceFromYield(yield))
                .withMessageStartingWith("yield");
    }

    @Test
    @DisplayName("is solved for a yield above 0 however high its price")
    void highPrice() {
        final double yield = analyze(treasury().build(), priceOf(1000.0, TREASURY), Measures.YIELD).get(Measures.YIELD);

        assertThat(dmo(yield, 5.0, 2, FIRST) - ACCRUED).isCloseTo(1000.0, within(1e-4));
    }

    @Test
    @DisplayName("of a negative notional is worth the same with the other sign")
    void negativeNotional() {
        final Bond bond = treasury().setLeg(perpetual(START, actual(0.05), TestLegs.months(6).build())
                .setNotional(-100.0).build()).build();

        final Analysis analysis = analyze(bond, yieldOf(0.04, TREASURY), Measures.PRESENT_VALUE);
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(-dmo(0.04, 5.0, 2, FIRST), within(EXACT));
        assertThat(analyze(bond, priceOf(-dmo(0.04, 5.0, 2, FIRST) + ACCRUED, TREASURY), Measures.YIELD_TO_WORST)
                .get(Measures.YIELD_TO_WORST)).isCloseTo(0.04, within(1e-7));
        assertThat(failure(analyze(bond, yieldOf(-0.01, TREASURY), Measures.PRICE).result(Measures.PRICE)))
                .isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }

    @Test
    @DisplayName("settled in the cycle that repeats is refused, naming both dates")
    void settledTooLate() {
        final LocalDate late = LocalDate.of(2187, 1, 5);
        final Analysis analysis = analyze(treasury().build(), new YieldQuote(0.05, late, late, TREASURY),
                Measures.PRICE);

        assertThat(failure(analysis.result(Measures.PRICE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThat(analysis.result(Measures.PRICE).toString()).contains("2187-01-05", "2186-06-01");
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calls
    // ----------------------------------------------------------------------------------------------------------------

    private static EmbeddedOption call(final LocalDate date) {
        return new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(date, 0), false);
    }

    /// The dirty value of nine coupons from 1 June 2026 and a redemption at par on 1 June 2030.
    private static double toCall(final double yield) {
        final double v = 1.0 / (1.0 + yield / 2.0);
        double value = 100.0 * Math.pow(v, 8);
        for (int k = 0; k <= 8; k++) {
            value += 2.5 * Math.pow(v, k);
        }
        return Math.pow(v, FIRST) * value;
    }

    @Test
    @DisplayName("callable at par, and priced above it, has the call's yield to worst, date and price")
    void worstIsTheCall() {
        final double clean = toCall(0.03) - ACCRUED;
        final Analysis analysis = analyze(treasury().addOption(call(CALL)).build(), priceOf(clean, TREASURY),
                Measures.YIELD_TO_WORST, Measures.WORST_DATE, Measures.WORST_PRICE, Measures.YIELD,
                Measures.REDEMPTION_DATE);

        assertThat(analysis.get(Measures.YIELD_TO_WORST)).isCloseTo(0.03, within(1e-6));
        assertThat(analysis.get(Measures.WORST_DATE)).isEqualTo(LocalDate.of(2030, 6, 1));
        assertThat(analysis.get(Measures.WORST_PRICE)).isCloseTo(100.0, within(1e-12));
        assertThat(dmo(analysis.get(Measures.YIELD), 5.0, 2, FIRST) - ACCRUED).isCloseTo(clean, within(1e-4));
        assertThat(failure(analysis.result(Measures.REDEMPTION_DATE))).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
    }

    @Test
    @DisplayName("callable at par, and priced below it, has its own yield to worst, and no worst date or price")
    void worstIsPerpetual() {
        final double clean = dmo(0.06, 5.0, 2, FIRST) - ACCRUED;
        final Analysis analysis = analyze(treasury().addOption(call(CALL)).build(), priceOf(clean, TREASURY),
                Measures.YIELD_TO_WORST, Measures.WORST_DATE, Measures.WORST_PRICE);

        assertThat(analysis.get(Measures.YIELD_TO_WORST)).isCloseTo(0.06, within(1e-6));
        assertThat(failure(analysis.result(Measures.WORST_DATE))).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        assertThat(failure(analysis.result(Measures.WORST_PRICE))).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
    }

    @Test
    @DisplayName("priced above what a near call pays has a yield to worst below 0")
    void negativeYieldToWorst() {
        final Analysis analysis = analyze(treasury().addOption(call(LocalDate.of(2026, 6, 1))).build(),
                priceOf(103.0, TREASURY), Measures.YIELD_TO_WORST);

        // One payment of 102.5 in 111 of 182 days, at simple interest in the last period.
        final double simple = (102.5 / (103.0 + ACCRUED) - 1.0) * 2.0 / FIRST;
        assertThat(simple).isNegative();
        assertThat(analysis.get(Measures.YIELD_TO_WORST)).isCloseTo(simple, within(1e-6));
    }

    @ParameterizedTest(name = "from {0}")
    @ValueSource(doubles = {-1.0, -0.9, -0.1})
    @DisplayName("called and dear has yields below 0, from a solver's bound where the call's value is infinite too")
    void negativeYieldToWorstFromAnyBound(final double bound) {
        final Bond bond = Bond.builder().setMarket(Markets.DEFAULT_BOND_MARKET).setLeg(perpetual(START, actual(0.05),
                        TestLegs.months(6).build()).build()).setYieldBasis(new InterestRateBasis(
                        DayCounts.ACTUAL_365_FIXED, CompoundingMethod.PERIODIC, Frequency.ANNUAL))
                .addOption(call(LocalDate.of(2026, 6, 1))).build();
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty())
                .setOptionConvention(OptionConventions.ALL_OPTIMAL)
                .setYieldSolverConfig(new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-10, 200, bound, 1.0)).build())
                .analyze(bond, priceOf(103.0, bond.getMarket()), Set.of(Measures.YIELD_TO_WORST, Measures.YIELD));

        // One payment of 102.5 in 111 days: (102.5/(103 + accrued))^(365/111) - 1.
        final double toTheCall = Math.pow(102.5 / (103.0 + ACCRUED), 365.0 / 111.0) - 1.0;
        assertThat(analysis.get(Measures.YIELD_TO_WORST)).isCloseTo(toTheCall, within(1e-8));
        // The issuer calls it at any yield so low.
        assertThat(analysis.get(Measures.YIELD)).isCloseTo(toTheCall, within(1e-8));
    }

    @ParameterizedTest(name = "from {0}")
    @ValueSource(doubles = {-3.0, -2.5, -2.0, -1.99, -0.1})
    @DisplayName("called years away has a yield below 0 from a solver's bound at or past the end of the domain")
    void negativeYieldFromOutsideTheDomain(final double bound) {
        final Bond bond = treasury().addOption(call(LocalDate.of(2037, 6, 1))).build();
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.empty())
                .setOptionConvention(OptionConventions.ALL_OPTIMAL)
                .setYieldSolverConfig(new SolverConfig(1e-10, 300, bound, 0.2)).build()).prepare(bond, TRADE, SETTLE);

        // 23 coupons of 2.5, from 1 June 2026 to 1 June 2037, and 100 with the last.
        double value = 100.0 * Math.pow(0.99, -FIRST - 22.0);
        for (int i = 0; i < 23; i++) {
            value += 2.5 * Math.pow(0.99, -FIRST - i);
        }
        assertThat(prepared.priceFromYield(-0.02)).isCloseTo(value - ACCRUED, within(1e-9));
        assertThat(prepared.yieldFromPrice(value - ACCRUED)).isCloseTo(-0.02, within(1e-8));
    }

    @ParameterizedTest(name = "at a spread of {0}")
    @ValueSource(doubles = {-1.05, -1.06, -1.1})
    @DisplayName("has no value at a spread that takes the rate at its cycle's start, and not its end, below -100%")
    void outsideTheDomainAtTheCycleStart(final double spread) {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(perpetual(start, TestLegs.fixed(0.05).build(),
                unadjusted(12)).build()).build();
        final PerpetualTail tail = bond.getPricingTerms().getPerpetualTail().orElseThrow();
        // 3% to the cycle's start, and 20% at its end, compounded once a year.
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(start).setBasis(new InterestRateBasis(
                        DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.ANNUAL))
                .addPoint(0.0, 0.03).addPoint(ChronoUnit.DAYS.between(start, tail.cycleStart()) / 365.25, 0.03)
                .addPoint(ChronoUnit.DAYS.between(start, tail.last()) / 365.25, 0.2).build();

        assertThat(failure(PricingEngine.of(PricingContext.builder(Scenario.of(TREASURY.getDiscountCurveSymbol(),
                curve)).build()).analyze(bond, Quote.ofZSpread(spread, start, start, TREASURY),
                Set.of(Measures.PRESENT_VALUE)).result(Measures.PRESENT_VALUE)))
                .isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }

    @Test
    @DisplayName("has no OAS, as it has no z-spread, in a range that is all below its lowest finite value")
    void spreadRangeWithoutAValue() {
        final Scenario scenario = Scenario.of(TREASURY.getDiscountCurveSymbol(), Floaters.curve(SETTLE, 0.05, 0.05));
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario)
                        .setZSpreadSolverConfig(new SolverConfig(1e-12, 100, -0.10, -0.06)).build())
                .analyze(treasury().build(), priceOf(100.0, TREASURY), Set.of(Measures.OAS, Measures.Z_SPREAD));

        assertThat(failure(analysis.result(Measures.Z_SPREAD))).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
        assertThat(failure(analysis.result(Measures.OAS))).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
    }

    @Test
    @DisplayName("that nothing redeems has no lives, whether or not there is a curve, and a callable one needs it")
    void livesWithoutACurve() {
        for (final Measure<?> life : List.of(Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE)) {
            assertThat(failure(analyze(treasury().build(), priceOf(100.0, TREASURY), life).result(life)))
                    .isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
            assertThat(failure(PricingEngine.of(PricingContext.builder(Scenario.empty())
                            .setOptionConvention(OptionConventions.ALL_ALWAYS).build())
                    .analyze(treasury().addOption(call(CALL)).build(), priceOf(100.0, TREASURY), Set.of(life))
                    .result(life))).isEqualTo(MeasureErrorKind.MISSING_DATA);
        }
    }

    @ParameterizedTest(name = "settled on {0}")
    @ValueSource(strings = {"2150-03-01", "2192-03-01"})
    @DisplayName("quoted by a formula's accrual accrues past the horizon of a bond without its late option")
    void formulaAccrualWithALateOption(final LocalDate settle) {
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(perpetual(START, TestLegs.fixed(0.05).build(),
                        unadjusted(6)).build()).addOption(call(LocalDate.of(2200, 6, 1)))
                .setQuotation(Quotations.formulaAccrual(DayCounts.THIRTY_360_ISDA, DayCounts.THIRTY_360_ISDA)).build();
        final Analysis analysis = analyze(bond, new YieldQuote(0.05, settle, settle, TREASURY), Measures.PRICE,
                Measures.PRESENT_VALUE);

        // Three of the six months from 1 December have passed.
        assertThat(analysis.get(Measures.PRESENT_VALUE) - analysis.get(Measures.PRICE)).isCloseTo(1.25,
                within(EXACT));
    }

    @Test
    @DisplayName("with negative coupons has no value at a yield of 0, and no issuer calls it there")
    void negativeCoupons() {
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(perpetual(START, actual(-0.05),
                TestLegs.months(6).build()).build()).addOption(call(CALL)).build();
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.empty())
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).build());

        assertThatIllegalArgumentException().isThrownBy(() -> engine.prepare(bond, TRADE, SETTLE).priceFromYield(0.0))
                .withMessageStartingWith("yield: a perpetual");
        assertThat(failure(engine.analyze(bond, yieldOf(0.0, TREASURY), Set.of(Measures.PRESENT_VALUE))
                .result(Measures.PRESENT_VALUE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThat(engine.analyze(bond, yieldOf(0.04, TREASURY), Set.of(Measures.PRESENT_VALUE))
                .get(Measures.PRESENT_VALUE)).isCloseTo(-dmo(0.04, 5.0, 2, FIRST), within(EXACT));
    }

    @ParameterizedTest(name = "of a notional of {0}, at a yield of {1}")
    @CsvSource({"100, 0.0125", "100, 0.04", "-100, 0.0125", "-100, 0.04"})
    @DisplayName("with negative coupons, and callable, has its own yield as its yield to worst")
    void negativeCouponsToWorst(final double notional, final double yield) {
        final Leg leg = perpetual(START, actual(-0.05), TestLegs.months(6).build()).setNotional(notional).build();
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(leg).addOption(call(CALL)).build();
        final double price = analyze(bond, yieldOf(yield, TREASURY), Measures.PRICE).get(Measures.PRICE);

        assertThat(Math.abs(price)).isCloseTo(dmo(yield, 5.0, 2, FIRST) - ACCRUED, within(EXACT));
        assertThat(analyze(bond, priceOf(price, TREASURY), Measures.YIELD_TO_WORST).get(Measures.YIELD_TO_WORST))
                .isCloseTo(yield, within(1e-7));
    }

    @Test
    @DisplayName("whose coupons net to 0 has no value at a yield of 0, where their sum has no limit, and one above it")
    void couponsThatNetToZero() {
        final Bond bond = Bond.builder().setMarket(TREASURY)
                .setLeg(perpetual(START, new Alternating(), TestLegs.months(6).build()).build()).build();

        assertThat(failure(analyze(bond, yieldOf(0.0, TREASURY), Measures.PRESENT_VALUE)
                .result(Measures.PRESENT_VALUE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        // 2.5·v^F·(1 - v + v² - ...) = 2.5·v^F/(1 + v).
        final double v = 1.0 / 1.02;
        assertThat(analyze(bond, yieldOf(0.04, TREASURY), Measures.PRESENT_VALUE).get(Measures.PRESENT_VALUE))
                .isCloseTo(2.5 * Math.pow(v, FIRST) / (1.0 + v), within(EXACT));
    }

    @ParameterizedTest(name = "at a yield of {0}")
    @ValueSource(doubles = {1e-15, 1e-12, 1e-9, 1e-7, 2e-6, 1e-5, 1.2e-4, 1.3e-4, 0.04})
    @DisplayName("whose coupons net to 0 has the value and derivatives of its closed form however low its yield")
    void couponsThatNetToZeroNearTheEdge(final double yield) {
        final Bond bond = Bond.builder().setMarket(TREASURY)
                .setLeg(perpetual(START, new Alternating(), TestLegs.months(6).build()).build()).build();
        final Analysis analysis = analyze(bond, yieldOf(yield, TREASURY), Measures.PRESENT_VALUE,
                Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY);

        // P = 2.5·v^F/(1 + v) and v' = -v²/2, so -P'/P = D = (v/2)·(F - v/(1 + v)), and P''/P = D² - D'.
        final double v = 1.0 / (1.0 + yield / 2.0);
        final double left = FIRST - v / (1.0 + v);
        final double duration = 0.5 * v * left;
        final double slope = -0.25 * v * v * left + 0.25 * v * v * v / ((1.0 + v) * (1.0 + v));
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(2.5 * Math.pow(v, FIRST) / (1.0 + v),
                within(1e-9));
        assertThat(analysis.get(Measures.MODIFIED_DURATION)).isCloseTo(duration, within(1e-5));
        assertThat(analysis.get(Measures.MODIFIED_CONVEXITY)).isCloseTo(duration * duration - slope, within(1e-2));
    }

    @ParameterizedTest(name = "at a yield of {0}")
    @ValueSource(doubles = {0.001, 0.01, 0.05, 0.1})
    @DisplayName("whose coupons net to 0 has the yield it is priced from, on any settlement date and on a flat curve")
    void couponsThatNetToZeroThereAndBack(final double yield) {
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final Bond bond = Bond.builder().setMarket(market)
                .setLeg(perpetual(START, new Alternating(), unadjusted(6)).build()).build();
        for (int days = 0; days < 400; days += 9) {
            final LocalDate settle = START.plusDays(days);
            final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.of(
                    market.getDiscountCurveSymbol(), Floaters.curve(settle, 0.02, 0.02))).build())
                    .prepare(bond, settle, settle);

            assertThat(prepared.yieldFromPrice(prepared.priceFromYield(yield))).as("settled on " + settle)
                    .isCloseTo(yield, within(1e-6));
            assertThat(prepared.zSpreadFromPrice(prepared.priceFromZSpread(yield))).as("settled on " + settle)
                    .isCloseTo(yield, within(1e-6));
        }
    }

    /// Pays 2.5 in June, and takes 2.5 in December.
    private record Alternating() implements CouponTerms {

        @Override
        public InterestPayment coupon(final CouponPeriod period) {
            return actual(period.scheduled().getEndDate().getMonth() == Month.JUNE ? 0.05 : -0.05).coupon(period);
        }

        @Override
        public Optional<LocalDate> repeatsFrom() {
            return Optional.of(LocalDate.MIN);
        }
    }

    @ParameterizedTest(name = "at a yield of {0}")
    @ValueSource(doubles = {-1.9, -0.01, 0.0, 0.04})
    @DisplayName("whose coupon steps to 0 for good has a value and a duration at any yield")
    void couponThatEnds(final double yield) {
        final CouponTerms coupon = FixedCouponTerms.builder().setRates(List.of(new RateStep(START, 0.05),
                        new RateStep(LocalDate.of(2030, 12, 1), 0.0)))
                .setBasis(TestLegs.basis(DayCounts.ACTUAL_ACTUAL_ICMA)).build();
        final Bond bond = Bond.builder().setMarket(TREASURY)
                .setLeg(perpetual(START, coupon, TestLegs.months(6).build()).build()).build();
        final Analysis analysis = analyze(bond, yieldOf(yield, TREASURY), Measures.PRESENT_VALUE, Measures.DV01);

        // Ten coupons of 2.5, from 1 June 2026 to 1 December 2030.
        double value = 0.0;
        double slope = 0.0;
        for (int i = 0; i < 10; i++) {
            final double periods = FIRST + i;
            value += 2.5 * Math.pow(1.0 + yield / 2.0, -periods);
            slope += 2.5 * periods / 2.0 * Math.pow(1.0 + yield / 2.0, -periods - 1.0);
        }
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(value, within(EXACT * Math.max(1.0, value)));
        assertThat(analysis.get(Measures.DV01)).isCloseTo(slope * 1e-4, within(EXACT * Math.max(1.0, slope)));
        if (yield < BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getMinValue()) {
            return;
        }
        assertThat(analyze(bond, priceOf(value - ACCRUED, TREASURY), Measures.YIELD).get(Measures.YIELD))
                .isCloseTo(yield, within(1e-7));
    }

    @ParameterizedTest(name = "from the start of {0}")
    @ValueSource(ints = {1950, 2026})
    @DisplayName("that pays every 43 months, whose cycle is 172 years, has a value from its start to 86 years on")
    void longCycle(final int year) {
        final LocalDate start = LocalDate.of(year, 1, 1);
        final Bond bond = Bond.builder().setMarket(Markets.US_CORPORATE_BOND_MARKET).setLeg(perpetual(start,
                TestLegs.fixed(0.05).build(), unadjusted(43)).build()).setYieldBasis(new InterestRateBasis(
                DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.ANNUAL)).build();

        // Each coupon is 5% for 43/12 years; the 13th period starts 43 years on.
        final double each = 5.0 * 43.0 / 12.0;
        final double expected = each / (Math.pow(1.05, 43.0 / 12.0) - 1.0);
        for (final LocalDate settle : List.of(start, start.plusYears(43), start.plusYears(86))) {
            assertThat(analyze(bond, new YieldQuote(0.05, settle, settle, bond.getMarket()), Measures.PRESENT_VALUE)
                    .get(Measures.PRESENT_VALUE)).isCloseTo(expected, within(EXACT));
        }
    }

    @Test
    @DisplayName("has no value at a yield whose compound factor is below 0, though its distant factors come to 0")
    void outsideTheDomain() {
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(perpetual(START, actual(0.05), unadjusted(12))
                .build()).build();
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .prepare(bond, START, START);

        // (1 - 101)^164 is above the largest double, and the years to each coupon are whole.
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.priceFromYield(-101.0))
                .withMessageStartingWith("yield: a perpetual");
    }

    @ParameterizedTest(name = "at a yield of {0}")
    @ValueSource(doubles = {0.5, 3.0, 4.2, 5.0})
    @DisplayName("has a duration and a convexity at a yield so high that its distant factors are next to nothing")
    void veryHighYield(final double yield) {
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(perpetual(START, actual(0.05), unadjusted(6))
                .build()).setYieldBasis(new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                CompoundingMethod.CONTINUOUS, Frequency.ANNUAL)).build();
        final Analysis analysis = analyze(bond, yieldOf(yield, TREASURY), Measures.PRESENT_VALUE,
                Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY);

        double value = 0.0;
        double first = 0.0;
        double second = 0.0;
        // 100 years of coupons: at 50% the rest is worth less than 1e-20.
        for (int i = 1; i <= 200; i++) {
            final double years = ChronoUnit.DAYS.between(SETTLE, START.plusMonths(6L * i)) / 365.0;
            final double each = 2.5 * Math.exp(-yield * years);
            value += each;
            first += each * years;
            second += each * years * years;
        }
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(value, within(EXACT));
        assertThat(analysis.get(Measures.MODIFIED_DURATION)).isCloseTo(first / value, within(EXACT));
        assertThat(analysis.get(Measures.MODIFIED_CONVEXITY)).isCloseTo(second / value, within(EXACT));
    }

    @Test
    @DisplayName("called in full by the convention has the call's dates and lives")
    void calledByTheConvention() {
        final Bond bond = treasury().addOption(call(CALL)).build();
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.of(
                        TREASURY.getDiscountCurveSymbol(), Floaters.curve(SETTLE, 0.03, 0.03)))
                .setOptionConvention(OptionConventions.ALL_ALWAYS).build());
        final Analysis analysis = engine.analyze(bond, yieldOf(0.04, TREASURY), Set.of(Measures.PRESENT_VALUE,
                Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE,
                Measures.Z_SPREAD_REDEMPTION_DATE));

        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(toCall(0.04), within(EXACT));
        assertThat(analysis.get(Measures.REDEMPTION_DATE)).isEqualTo(CALL);
        assertThat(analysis.get(Measures.REDEMPTION_PRICE)).isCloseTo(100.0, within(1e-12));
        assertThat(analysis.get(Measures.Z_SPREAD_REDEMPTION_DATE)).isEqualTo(CALL);
        // 1,572 days on Actual/365 from 10 February 2026.
        assertThat(analysis.get(Measures.AVERAGE_LIFE)).isCloseTo(1572.0 / 365.0, within(1e-12));
        assertThat(analysis.get(Measures.MAXIMUM_LIFE)).isCloseTo(1572.0 / 365.0, within(1e-12));
    }

    @Test
    @DisplayName("called in part keeps the rest of its tail, and is not redeemed")
    void partialCall() {
        final Bond bond = treasury().addOption(new EmbeddedPartialCallOption(100.0, 40.0,
                new EuropeanOptionStyle(CALL, 0), false)).build();
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.empty())
                .setOptionConvention(OptionConvention.builder().setDefaultStrategy(
                        ExerciseStrategy.ALWAYS_PROPORTIONAL).build()).build());
        final Analysis analysis = engine.analyze(bond, yieldOf(0.04, TREASURY), Set.of(Measures.PRESENT_VALUE,
                Measures.REDEMPTION_DATE, Measures.MODIFIED_DURATION));

        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(0.6 * dmo(0.04, 5.0, 2, FIRST)
                + 0.4 * toCall(0.04), within(EXACT));
        assertThat(failure(analysis.result(Measures.REDEMPTION_DATE))).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        final double step = 1e-4;
        final double up = 0.6 * dmo(0.04 + step, 5.0, 2, FIRST) + 0.4 * toCall(0.04 + step);
        final double down = 0.6 * dmo(0.04 - step, 5.0, 2, FIRST) + 0.4 * toCall(0.04 - step);
        assertThat(analysis.get(Measures.MODIFIED_DURATION)).isCloseTo((down - up) / 2.0 / step
                / analysis.get(Measures.PRESENT_VALUE), within(3e-4));
        assertThat(failure(engine.analyze(bond, yieldOf(-0.01, TREASURY), Set.of(Measures.PRICE))
                .result(Measures.PRICE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        // No redemption to worst is in full, so the yield to worst is solved above 0.
        final double high = analyze(bond, priceOf(400.0, TREASURY), Measures.YIELD_TO_WORST)
                .get(Measures.YIELD_TO_WORST);
        assertThat(high).isPositive();
    }

    @Test
    @DisplayName("whose call depends on rates has no measure of a lattice model, and has its yields")
    void onALattice() {
        final Bond bond = treasury().addOption(new EmbeddedFullCallOption(100.0, new AmericanOptionStyle(CALL,
                LocalDate.of(2140, 1, 1), 0), false)).build();
        assertThat(bond.getPricingTerms().getPerpetualTail().orElseThrow().last())
                .isEqualTo(LocalDate.of(2190, 6, 1));
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.of(
                        TREASURY.getDiscountCurveSymbol(), Floaters.curve(SETTLE, 0.05, 0.05))
                        .overrideFactor(TREASURY.getVolatilitySymbol(), new ConstantFactorPath<>(0.1)))
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).setModel(LatticeModel.bdt()).build());
        final Analysis analysis = engine.analyze(bond, priceOf(90.0, TREASURY), Set.of(Measures.OAS, Measures.VEGA,
                Measures.AVERAGE_LIFE, Measures.EFFECTIVE_DURATION, Measures.YIELD, Measures.Z_SPREAD));

        for (final Measure<?> measure : List.of(Measures.OAS, Measures.VEGA, Measures.AVERAGE_LIFE,
                Measures.EFFECTIVE_DURATION)) {
            assertThat(failure(analysis.result(measure))).as(measure.getName())
                    .isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        }
        assertThat(analysis.get(Measures.YIELD)).isPositive();
        assertThat(analysis.get(Measures.Z_SPREAD)).isPositive();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The yield's compounding
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("refuses a yield basis that is not geometric, at build(), in a quote and in a measure")
    void notGeometric() {
        for (final Compounding compounding : List.of(CompoundingMethod.SIMPLE, CompoundingMethod.SIMPLE_FRACTION,
                CompoundingMethod.SIMPLE_DISCOUNT, OWN)) {
            final InterestRateBasis basis = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, compounding,
                    Frequency.SEMIANNUAL);
            final Bond bond = treasury().build();

            assertThatIllegalArgumentException().isThrownBy(() -> treasury().setYieldBasis(basis).build())
                    .withMessageStartingWith("yieldBasis");
            final Analysis fromYield = analyze(bond, new YieldQuote(0.05, TRADE, SETTLE, TREASURY, basis),
                    Measures.PRICE);
            assertThat(failure(fromYield.result(Measures.PRICE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
            assertThat(fromYield.result(Measures.PRICE).toString()).contains("yieldBasis", compounding.name());
            final Measure<Double> measure = Measures.yield(basis);
            final Analysis fromPrice = analyze(bond, priceOf(95.0, TREASURY), measure);
            assertThat(failure(fromPrice.result(measure))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
            assertThat(fromPrice.result(measure).toString()).contains("yieldBasis");
        }
    }

    @Test
    @DisplayName("refuses the library's quotations to a maturity, and a caller's view that is not geometric when asked")
    void quotations() {
        assertThatIllegalArgumentException().isThrownBy(() -> treasury().setQuotation(Quotations.simpleYield(
                DayCounts.ACTUAL_365_FIXED, DayCounts.ACTUAL_365_FIXED)).build()).withMessageStartingWith("maturity");
        assertThatIllegalArgumentException().isThrownBy(() -> treasury().setQuotation(Quotations.toStatedMaturity())
                .build()).withMessageStartingWith("maturity");
        final InterestRateBasis simple = TestLegs.ACT_360;
        final Bond own = treasury().setQuotation((terms, cashflows) -> Optional.of((settle, scenario) ->
                YieldFlows.of(cashflows.schedule(), 0.0).withBasis(simple))).build();
        assertThat(failure(analyze(own, priceOf(95.0, TREASURY), Measures.YIELD).result(Measures.YIELD)))
                .isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }

    @Test
    @DisplayName("is quoted on what is outstanding, which is all of it")
    void outstanding() {
        final Bond bond = treasury().setQuotation(Quotations.OUTSTANDING).build();

        assertThat(analyze(bond, yieldOf(0.04, TREASURY), Measures.PRICE).get(Measures.PRICE))
                .isCloseTo(dmo(0.04, 5.0, 2, FIRST) - ACCRUED, within(1e-9));
    }

    @Test
    @DisplayName("a caller's view whose cash flows do not end with the cycle is refused when it is asked")
    void viewOfOtherCashflows() {
        final Bond dated = Bond.builder().setMarket(TREASURY).setLeg(TestLegs.leg(START, LocalDate.of(2190, 6, 1),
                TestLegs.fixed(0.05).build(), TestLegs.months(6).build())).build();
        final Bond own = treasury().setQuotation((terms, cashflows) -> Optional.of((settle, scenario) ->
                YieldFlows.of(dated.getCashflows(), 0.0))).build();
        final Analysis analysis = analyze(own, priceOf(95.0, TREASURY), Measures.YIELD);

        assertThat(failure(analysis.result(Measures.YIELD))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThat(analysis.result(Measures.YIELD).toString()).contains("principal");
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The terms the engine takes
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("terms with a tail that their cash flows and options do not go with are refused")
    void tailRefusals() {
        final Bond bond = treasury().build();
        final PerpetualTail tail = bond.getPricingTerms().getPerpetualTail().orElseThrow();

        refused(bond, new PerpetualTail(tail.last(), tail.last().plusYears(4)), "perpetualTail");
        refused(bond, new PerpetualTail(LocalDate.of(2100, 6, 1), LocalDate.of(2104, 6, 1)), "perpetualTail");
        final Bond dated = Bond.builder().setMarket(TREASURY).setLeg(TestLegs.leg(START, LocalDate.of(2040, 6, 1),
                TestLegs.fixed(0.05).build(), TestLegs.months(6).build())).build();
        refused(dated, new PerpetualTail(LocalDate.of(2036, 6, 1), LocalDate.of(2040, 6, 1)), "perpetualTail");
        assertThatIllegalArgumentException().isThrownBy(() -> PricingTerms.builder(bond.getCashflows(),
                        TREASURY.getMarketConvention(), PriceConvention.CLEAN_PRICE).setPerpetualTail(tail)
                .setOptions(List.of(call(tail.last().plusYears(1)))).build()).withMessageStartingWith("options");
        assertThatIllegalArgumentException().isThrownBy(() -> new PerpetualTail(START, START));
        assertThatIllegalArgumentException().isThrownBy(() -> new CompiledCashflows.Cycle(START, START));
    }

    private static void refused(final Bond bond, final PerpetualTail tail, final String name) {
        final PricingTerms.Builder builder = PricingTerms.builder(bond.getCashflows(), TREASURY.getMarketConvention(),
                PriceConvention.CLEAN_PRICE).setPerpetualTail(tail);
        assertThatIllegalArgumentException().isThrownBy(builder::build).withMessageStartingWith(name);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Floating
    // ----------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("that floats is at par at a margin of its spread, and its margin and price go there and back")
    void discountMargin() {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final Bond bond = Floaters.note(perpetual(start, floating(0.01), unadjusted(3)).build());
        final Scenario scenario = Floaters.scenario(new ForwardRatePath(Floaters.INDEX,
                Floaters.curve(start, 0.03, 0.05), Period.ofMonths(3), Floaters.ACT_360,
                Floaters.percents("2026-01-15 4")));
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(scenario).build()).prepare(bond,
                start, start);

        // Each coupon of (r + s)·τ is what a factor of 1 + (r + s)·τ takes off, so the value is 100 for ever.
        assertThat(prepared.priceFromDiscountMargin(0.01)).isCloseTo(100.0, within(1e-9));
        assertThat(prepared.discountMarginFromPrice(prepared.priceFromDiscountMargin(0.015)))
                .isCloseTo(0.015, within(1e-7));
        assertThat(PricingEngine.of(PricingContext.builder(scenario).build()).analyze(bond, new PriceQuote(100.0,
                start, start, TREASURY), Set.of(Measures.DISCOUNT_MARGIN)).get(Measures.DISCOUNT_MARGIN))
                .isCloseTo(0.01, within(1e-7));
    }

    /// Month ends, with payments moved back into their month, as the last one is: 31 January 2190 is a Sunday. The
    /// expected values are of 3,000 years of payments added up outside the code, by the margin's own periods.
    @ParameterizedTest(name = "at a margin of {0}")
    @CsvSource({"0.01, 100.00609032329098", "0.015, 90.91518677758969"})
    @DisplayName("that floats and pays on adjusted month ends has a price from its margin, and a margin from its price")
    void discountMarginOnMonthEnds(final double margin, final double expected) {
        final LocalDate start = LocalDate.of(2026, 1, 31);
        final Bond bond = Floaters.note(perpetual(start, floating(0.01), TestLegs.months(3)
                .setRoll(RollConventions.END_OF_MONTH).setCouponAdjustment(DateAdjustments.MODIFIED_FOLLOWING).build())
                .build(), Markets.DEFAULT_BOND_MARKET);
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Floaters.scenario(
                new ForwardRatePath(Floaters.INDEX, Floaters.curve(start, 0.03, 0.05), Period.ofMonths(3),
                        Floaters.ACT_360, Floaters.percents("2026-01-31 4")))).build()).prepare(bond, start, start);

        assertThat(prepared.priceFromDiscountMargin(margin)).isCloseTo(expected, within(1e-4));
        assertThat(prepared.discountMarginFromPrice(prepared.priceFromDiscountMargin(margin)))
                .isCloseTo(margin, within(1e-7));
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.priceFromDiscountMargin(-0.05))
                .withMessageStartingWith("margin: a perpetual").withMessageContaining("-0.05 over an index of 0.04");
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.priceFromDiscountMargin(Double.MAX_VALUE * 2))
                .withMessageStartingWith("margin");
    }

    private static FloatingCouponTerms floating(final double spread) {
        return new FloatingCouponTerms(IndexedRate.of(Floaters.INDEX, spread), Floaters.ACT_360,
                new TermRateObservation(0, Calendars.NONE,
                        FixingTime.IN_ADVANCE));
    }

    @Test
    @DisplayName("pays no principal, and its coupons are never the last")
    void cashflows() {
        final LegCashflows cashflows = CashflowGenerator.generate(treasury().build().getTerms());

        assertThat(cashflows.schedule().stream().noneMatch(Cashflow::isPrincipal)).isTrue();
        assertThat(cashflows.couponPeriods().stream().noneMatch(CouponPeriod::last)).isTrue();
        assertThat(cashflows.redemptionDate()).isEqualTo(LocalDate.of(2190, 6, 1));
        assertThat(cashflows.couponPeriods()).isEqualTo(CashflowGenerator.generate(treasury().build().getTerms().leg())
                .couponPeriods());
    }

    /// A 5% perpetual paid twice a year, or one of the rate given, in the Treasury market.
    private static Bond paying(final double rate) {
        return Bond.builder().setMarket(TREASURY).setLeg(perpetual(START, TestLegs.fixed(rate).build(),
                TestLegs.months(6).build()).build()).build();
    }

    private static ZeroRateCurve flatCurve(final Compounding compounding, final double rate) {
        return new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(new InterestRateBasis(
                        DayCounts.ACTUAL_365_FIXED, compounding, Frequency.ANNUAL))
                .addPoint(0.0, rate).addPoint(10.0, rate).build();
    }

    private static MeasureResult<Double> atSpread(final Bond bond, final ZeroRateCurve curve, final double spread,
            final LocalDate settle) {
        return PricingEngine.of(PricingContext.builder(Scenario.of(TREASURY.getDiscountCurveSymbol(), curve)).build())
                .analyze(bond, Quote.ofZSpread(spread, settle, settle, TREASURY), Set.of(Measures.PRESENT_VALUE))
                .result(Measures.PRESENT_VALUE);
    }

    @Test
    @DisplayName("with negative coupons has no OAS at a positive price for the reason that it has no z-spread")
    void noSpreadForANegativeCoupon() {
        final Scenario scenario = Scenario.of(TREASURY.getDiscountCurveSymbol(), Floaters.curve(SETTLE, 0.02, 0.02));
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario).build())
                .analyze(paying(-0.05), priceOf(50.0, TREASURY), Set.of(Measures.OAS, Measures.Z_SPREAD));

        assertThat(failure(analysis.result(Measures.Z_SPREAD))).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
        assertThat(failure(analysis.result(Measures.OAS))).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
    }

    @Test
    @DisplayName("has its OAS sought within the bounds given, on a curve whose rates have an upper limit")
    void upperBoundOnASimpleDiscountCurve() {
        final Scenario scenario = Scenario.of(TREASURY.getDiscountCurveSymbol(),
                flatCurve(CompoundingMethod.SIMPLE_DISCOUNT, 0.0));
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario)
                        .setZSpreadSolverConfig(new SolverConfig(1e-10, 100, 0.0005, 0.2)).build())
                .analyze(paying(0.05), priceOf(2000.0, TREASURY), Set.of(Measures.OAS, Measures.Z_SPREAD));

        assertThat(failure(analysis.result(Measures.OAS))).isEqualTo(failure(analysis.result(Measures.Z_SPREAD)));
        assertThat(analysis.result(Measures.OAS).toString()).contains("[5.0E-4, 0.2]");
    }

    @Test
    @DisplayName("has no value at the spread that is a simple discount's limit over its cycle")
    void atTheLimitOfASimpleDiscount() {
        final Bond bond = paying(0.05);
        final double years = DayCounts.ACTUAL_365_FIXED.yearFraction(SETTLE,
                bond.getPricingTerms().getPerpetualTail().orElseThrow().last());
        double limit = 1.0 / years;
        while (1.0 - limit * years > 0.0) {
            limit = Math.nextUp(limit);
        }

        final ZeroRateCurve curve = flatCurve(CompoundingMethod.SIMPLE_DISCOUNT, 0.0);
        assertThat(atSpread(bond, curve, 0.5 * limit, SETTLE).isValue()).isTrue();
        assertThat(failure(atSpread(bond, curve, limit, SETTLE))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }

    @Test
    @DisplayName("has a value at a spread so high that its last factor is 0, whatever the curve's compounding")
    void factorsThatUnderflow() {
        for (final Compounding compounding : List.of(CompoundingMethod.PERIODIC, OWN)) {
            assertThat(atSpread(paying(0.05), flatCurve(compounding, 0.03), 1e4, SETTLE).isValue()).isTrue();
        }
    }

    @Test
    @DisplayName("has no value at a spread that takes settlement's own rate below -100%, on a curve dated before it")
    void outsideTheDomainAtSettlement() {
        final LocalDate settle = LocalDate.of(2026, 1, 15);
        final Bond bond = Bond.builder().setMarket(TREASURY).setLeg(perpetual(settle, TestLegs.fixed(0.05).build(),
                unadjusted(12)).build()).build();
        // 3% to settlement, two years on, and 120% from soon after it.
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(settle.minusYears(2))
                .setBasis(new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC,
                        Frequency.ANNUAL))
                .addPoint(0.0, 0.03).addPoint(2.01, 0.03).addPoint(2.5, 1.2).addPoint(200.0, 1.2).build();

        assertThat(atSpread(bond, curve, -0.45, settle).isValue()).isTrue();
        // At -1.04 settlement's factor would be (-0.01)^2, which is positive.
        assertThat(failure(atSpread(bond, curve, -1.04, settle))).isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }
}
