/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.MarketConvention.DiscountTo;
import com.soliscode.quant.market.MarketConvention.FinalPeriodStart;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.ZeroCouponConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The market convention's parameters of the final period and of the redemption's date (F-002 requirements R-31 and
/// R-32), each against the payments discounted by hand. Australia's Treasury Bonds take simple interest on actual/365
/// once the coupon before the last has gone ex (AFMA, *Long Term Government Debt Securities Conventions*, July 2020);
/// Spain discounts the redemption to the date it is paid on and the coupons before it to their theoretical dates
/// (Orden ECM/2/2026, article 14).
@DisplayName("The final period and the redemption's date")
class FinalPeriodRuleTest {

    private static final double TOLERANCE = 1e-9;
    private static final double YIELD = 0.04;
    private static final LocalDate JANUARY_2026 = LocalDate.of(2026, 1, 15);
    private static final LocalDate JULY_2026 = LocalDate.of(2026, 7, 15);
    private static final LocalDate JANUARY_2027 = LocalDate.of(2027, 1, 15);
    private static final InterestRateBasis FINAL = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
            CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);
    private static final InterestRateBasis BASIS = new InterestRateBasis(new CouponPeriodDayCount(JANUARY_2026, 6, 15,
            DayCounts.ACTUAL_ACTUAL_ICMA, CouponPeriodDayCount.PeriodLength.COUNTED), CompoundingMethod.PERIODIC,
            Frequency.SEMIANNUAL, FINAL);
    private static final FixedRate RATE = new FixedRate(0.05, new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));

    private static BondMarket market(final MarketConvention convention) {
        return new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET).setDefaultCalendar(Calendars.WEEKENDS_ONLY)
                .setDefaultPaymentCalendar(Calendars.WEEKENDS_ONLY).setDefaultSettlementDateOffset(0)
                .setDefaultDateAdjustment(DateAdjustments.FOLLOWING)
                .setMarketConvention(convention).build();
    }

    private static BondMarket market(final FinalPeriodStart start) {
        return market(MarketConvention.builder().setFinalPeriodStart(start).build());
    }

    /// A 5% bond to 15 January 2027, each coupon ex a week before it is paid.
    private static CashflowSchedule bond() {
        final List<Cashflow> flows = new ArrayList<>();
        for (LocalDate start = LocalDate.of(2025, 7, 15); start.isBefore(JANUARY_2027); start = start.plusMonths(6)) {
            final LocalDate end = start.plusMonths(6);
            flows.add(new FixedCoupon(RATE, new SchedulePeriod(start, end, start, end, PeriodLength.REGULAR),
                    Optional.of(end.minusDays(7))));
        }
        flows.add(new FullPrincipalPayment(JANUARY_2027));
        return CashflowSchedule.of(flows, 100.0);
    }

    private static CashflowInstrument.Builder instrument(final CashflowSchedule flows, final BondMarket market) {
        return CashflowInstrument.builder(flows, market, BASIS, PriceConvention.DIRTY_PRICE);
    }

    private static double price(final Priceable instrument, final LocalDate settle, final boolean called) {
        return PricingEngine.of(PricingContext.builder(Scenario.empty())
                .setOptionConvention(called ? OptionConventions.ALL_ALWAYS : OptionConventions.ALL_NEVER).build())
                .analyze(instrument, Quote.ofYield(YIELD, settle, instrument.getMarket()), Measures.PRICE)
                .getDouble(Measures.PRICE);
    }

    @Test
    @DisplayName("one payment date remains once the coupon before the last has gone ex, days before the last period")
    void onePaymentDateRemains() {
        final CashflowInstrument australia = instrument(bond(), market(FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS))
                .build();
        final CashflowInstrument other = instrument(bond(), market(FinalPeriodStart.LAST_REGULAR_DATE)).build();
        // Ex on 8 July: settled on the 10th, 189 days from the last payment, and 5/181 of a period and one from it.
        final LocalDate ex = LocalDate.of(2026, 7, 10);
        assertThat(price(australia, ex, false)).isCloseTo(102.5 / (1.0 + YIELD * 189 / 365), within(TOLERANCE));
        assertThat(price(other, ex, false)).isCloseTo(102.5 * Math.pow(1.02, -(1.0 + 5.0 / 181)), within(TOLERANCE));
        // With two coupons to come, on 7 July, neither is in its final period; from 15 July both are.
        final double both = 2.5 * Math.pow(1.02, -8.0 / 181) + 102.5 * Math.pow(1.02, -(1.0 + 8.0 / 181));
        final double last = 102.5 / (1.0 + YIELD * 183 / 365);
        for (final CashflowInstrument instrument : List.of(australia, other)) {
            assertThat(price(instrument, LocalDate.of(2026, 7, 7), false)).isCloseTo(both, within(TOLERANCE));
            assertThat(price(instrument, LocalDate.of(2026, 7, 16), false)).isCloseTo(last, within(TOLERANCE));
        }
    }

    @Test
    @DisplayName("a stream redeemed by an exercise is in its final period by the same rule")
    void redeemedByAnExercise() {
        final CashflowInstrument called = instrument(bond(), market(FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS))
                .setOptions(List.of(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(JULY_2026, 0), false)))
                .build();
        // 176 days from 20 January to the call on 15 July, whose coupon is the only one before the redemption.
        assertThat(price(called, LocalDate.of(2026, 1, 20), true))
                .isCloseTo(102.5 / (1.0 + YIELD * 176 / 365), within(TOLERANCE));
    }

    @Test
    @DisplayName("the rule reads the terms' interest payments, so a view of the redemption alone is a bond's still")
    void viewOfTheRedemption() {
        final CashflowSchedule redemption = CashflowSchedule.of(List.of(new FullPrincipalPayment(JANUARY_2027)), 100.0);
        final CashflowInstrument viewed = instrument(bond(), market(FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS))
                .setYieldView((date, scenario) -> YieldFlows.of(redemption, 0.0)).build();
        assertThat(price(viewed, LocalDate.of(2026, 1, 20), false))
                .isCloseTo(100.0 / (1.0 + YIELD * 360 / 365), within(TOLERANCE));
    }

    @Test
    @DisplayName("interest payments with no principal are in their final period when one date remains")
    void interestAlone() {
        final List<Cashflow> flows = List.of(
                new FixedCoupon(RATE, JANUARY_2026, JULY_2026), new FixedCoupon(RATE, JULY_2026, JANUARY_2027));
        final CashflowInstrument strip = instrument(CashflowSchedule.of(flows, 100.0),
                market(FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS)).build();
        assertThat(price(strip, LocalDate.of(2026, 7, 16), false))
                .isCloseTo(2.5 / (1.0 + YIELD * 183 / 365), within(TOLERANCE));
        assertThat(price(strip, LocalDate.of(2026, 7, 7), false)).isCloseTo(
                2.5 * Math.pow(1.02, -8.0 / 181) + 2.5 * Math.pow(1.02, -(1.0 + 8.0 / 181)), within(TOLERANCE));
    }

    @ParameterizedTest
    @EnumSource(FinalPeriodStart.class)
    @DisplayName("interest that goes on after the last repayment is in its final period when its own last one is")
    void interestAfterTheLastRepayment(final FinalPeriodStart start) {
        final CashflowSchedule flows = CashflowSchedule.of(List.of(new PartialPrincipalPayment(JANUARY_2026, 50.0),
                new FixedCoupon(RATE, JANUARY_2026, JULY_2026), new FixedCoupon(RATE, JULY_2026, JANUARY_2027)), 100.0);
        final CashflowInstrument repaid = instrument(flows, market(start)).build();
        assertThat(price(repaid, LocalDate.of(2026, 1, 20), false)).isCloseTo(
                1.25 * Math.pow(1.02, -176.0 / 181) + 1.25 * Math.pow(1.02, -(1.0 + 176.0 / 181)), within(TOLERANCE));
        assertThat(price(repaid, LocalDate.of(2026, 7, 16), false))
                .isCloseTo(1.25 / (1.0 + YIELD * 183 / 365), within(TOLERANCE));
    }

    @ParameterizedTest
    @EnumSource(FinalPeriodStart.class)
    @DisplayName("terms of principal alone keep the rule of their period dates, of one payment or of two")
    void principalAlone(final FinalPeriodStart start) {
        final ZeroCouponConvention zeros = ZeroCouponConvention.builder()
                .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS).setFrequency(Frequency.SEMIANNUAL)
                .setCompounding(CompoundingMethod.PERIODIC).setPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA)
                .setFinalPeriodCompounding(CompoundingMethod.SIMPLE).build();
        final BondMarket market = market(MarketConvention.builder().setFinalPeriodStart(start)
                .setZeroCouponConvention(zeros).build());
        final Bond zero = Bond.builder().setMarket(market)
                .setFirstSettleDate(JANUARY_2026).setMaturityDate(LocalDate.of(2036, 1, 15))
                .setOfferingYield(0.04).build();
        // Twenty whole periods, compounded, however few payments there are.
        assertThat(price(zero, JANUARY_2026, false)).isCloseTo(100.0 * Math.pow(1.02, -20.0), within(1e-8));

        final CashflowSchedule instalments = CashflowSchedule.of(List.of(
                new PartialPrincipalPayment(JANUARY_2026, 40.0), new FullPrincipalPayment(JANUARY_2027)), 100.0);
        final CashflowInstrument loan = instrument(instalments, market).setTimeMeasure(TimeMeasure.couponPeriods(
                List.of(LocalDate.of(2025, 7, 15), JANUARY_2026, JULY_2026, JANUARY_2027))).build();
        // Settled on the first instalment's date, so with one payment left, two whole periods away.
        assertThat(price(loan, JANUARY_2026, false)).isCloseTo(60.0 * Math.pow(1.02, -2.0), within(TOLERANCE));
    }

    @Test
    @DisplayName("the final period's day count and compounding are the convention's, each else the yield basis's")
    void finalPeriodBasis() {
        final MarketConvention periods = MarketConvention.builder()
                .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS).build();
        final InterestRateBasis none = yieldBasis(periods);
        assertThat(none.getFinalPeriodBasis()).isEmpty();

        final InterestRateBasis counted = yieldBasis(periods.toBuilder()
                .setFinalPeriodDayCount(DayCounts.ACTUAL_365_FIXED).build()).getFinalPeriodBasis().orElseThrow();
        assertThat(counted.getDayCount()).isEqualTo(DayCounts.ACTUAL_365_FIXED);
        assertThat(counted.getCompounding()).isEqualTo(none.getCompounding());

        final InterestRateBasis both = yieldBasis(periods.toBuilder()
                .setFinalPeriodDayCount(DayCounts.ACTUAL_365_FIXED)
                .setFinalPeriodCompounding(CompoundingMethod.SIMPLE).build()).getFinalPeriodBasis().orElseThrow();
        assertThat(both.getDayCount()).isEqualTo(DayCounts.ACTUAL_365_FIXED);
        assertThat(both.getCompounding()).isEqualTo(CompoundingMethod.SIMPLE);

        final InterestRateBasis compounded = yieldBasis(periods.toBuilder()
                .setFinalPeriodCompounding(CompoundingMethod.SIMPLE).build()).getFinalPeriodBasis().orElseThrow();
        assertThat(compounded.getDayCount()).isEqualTo(none.getDayCount());
    }

    private static InterestRateBasis yieldBasis(final MarketConvention convention) {
        return Bond.builder().setMarket(market(convention)).setFirstSettleDate(JANUARY_2026)
                .setMaturityDate(LocalDate.of(2031, 1, 15)).setAnnualRate(0.05).build().getYieldBasis();
    }

    @Test
    @DisplayName("Spain: the redemption and its coupon are discounted to the payment date, the others as scheduled")
    void scheduledExceptRedemption() {
        // Coupons due Saturday 31 October 2026, paid Monday 2 November, and Sunday 31 October 2027, paid Monday 1
        // November, with the redemption.
        final LocalDate first = LocalDate.of(2026, 10, 31);
        final LocalDate last = LocalDate.of(2027, 10, 31);
        final BondMarket spain = market(MarketConvention.builder()
                .setDiscountTo(DiscountTo.SCHEDULED_EXCEPT_REDEMPTION).build());
        final InterestRateBasis annual = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);
        final FixedRate rate = new FixedRate(0.03, new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.SIMPLE, Frequency.ANNUAL));
        final CashflowSchedule flows = CashflowSchedule.of(List.of(
                new FixedCoupon(rate, LocalDate.of(2025, 10, 31), first, LocalDate.of(2026, 11, 2),
                        FixedCoupon.AmountRule.DAY_COUNT),
                new FixedCoupon(rate, first, last, LocalDate.of(2027, 11, 1), FixedCoupon.AmountRule.DAY_COUNT),
                new FullPrincipalPayment(LocalDate.of(2027, 11, 1), last)), 100.0);
        final CashflowInstrument bono = CashflowInstrument.builder(flows, spain, annual, PriceConvention.DIRTY_PRICE)
                .build();
        // From 1 October 2026: 30 days to 31 October 2026, and 396 to 1 November 2027.
        assertThat(price(bono, LocalDate.of(2026, 10, 1), false)).isCloseTo(3.0 * Math.pow(1.04, -30.0 / 365)
                + 103.0 * Math.pow(1.04, -396.0 / 365), within(TOLERANCE));

        assertThat(flows.stream().map(DiscountTo.PAYMENT_DATE.dateFor(flows)))
                .containsExactly(LocalDate.of(2026, 11, 2), LocalDate.of(2027, 11, 1), LocalDate.of(2027, 11, 1));
        assertThat(flows.stream().map(DiscountTo.SCHEDULED_DATE.dateFor(flows))).containsExactly(first, last, last);
        final CashflowSchedule coupons = CashflowSchedule.of(List.of(flows.get(0), flows.get(1)), 100.0);
        assertThat(coupons.stream().map(DiscountTo.SCHEDULED_EXCEPT_REDEMPTION.dateFor(coupons)))
                .containsExactly(first, last);
    }

    @Test
    @DisplayName("a bond in such a market is discounted as its cash flows are")
    void scheduledExceptRedemptionOfABond() {
        final BondMarket spain = market(MarketConvention.builder()
                .setDiscountTo(DiscountTo.SCHEDULED_EXCEPT_REDEMPTION).build());
        final Bond bond = Bond.builder().setMarket(spain)
                .setFirstSettleDate(LocalDate.of(2025, 10, 31)).setMaturityDate(LocalDate.of(2027, 10, 31))
                .setAnnualRate(0.03).build();
        final CashflowInstrument flows = CashflowInstrument.builder(bond.getCashflows(), spain, bond.getYieldBasis(),
                bond.getPriceConvention()).build();
        final LocalDate settle = LocalDate.of(2026, 9, 1);
        assertThat(price(bond, settle, false)).isEqualTo(price(flows, settle, false));
        final LocalDate redeemed = LocalDate.of(2027, 11, 1);
        assertThat(bond.getCashflows().finalRedemption().orElseThrow().getDate()).isEqualTo(redeemed);
        for (final Cashflow flow : bond.getCashflows()) {
            assertThat(bond.getPricingTerms().getDiscountTo().apply(flow)).isEqualTo(
                    flow.getScheduledDate().equals(LocalDate.of(2027, 10, 31)) ? redeemed : flow.getScheduledDate());
        }
    }

    @Test
    @DisplayName("a coupon scheduled after the last repayment is discounted to its own scheduled date")
    void scheduledExceptRedemptionThenACoupon() {
        final LocalDate repaid = LocalDate.of(2026, 10, 31);
        final LocalDate last = LocalDate.of(2027, 10, 31);
        final FixedRate rate = new FixedRate(0.03, new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.SIMPLE, Frequency.ANNUAL));
        final CashflowSchedule flows = CashflowSchedule.of(List.of(
                new PartialPrincipalPayment(LocalDate.of(2026, 11, 2), repaid, 50.0, 50.0),
                new FixedCoupon(rate, repaid, last, LocalDate.of(2027, 11, 1), FixedCoupon.AmountRule.DAY_COUNT)),
                100.0);

        assertThat(flows.stream().map(DiscountTo.SCHEDULED_EXCEPT_REDEMPTION.dateFor(flows)))
                .containsExactly(LocalDate.of(2026, 11, 2), last);
    }
}
