/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.schedule.StubConvention;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.terms.TestLegs.fixed;
import static com.soliscode.quant.terms.TestLegs.leg;
import static com.soliscode.quant.terms.TestLegs.months;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Terms that make no cash flows are refused when they are built, naming the part (F-002 requirement R-05).
@DisplayName("Invalid terms are refused, naming the part")
class TermsRefusalTest {

    private static final LocalDate JAN_2025 = LocalDate.of(2025, 1, 15);
    private static final LocalDate JUL_2025 = LocalDate.of(2025, 7, 15);
    private static final LocalDate JAN_2026 = LocalDate.of(2026, 1, 15);
    private static final LocalDate JUL_2026 = LocalDate.of(2026, 7, 15);

    private static void assertRefused(final String part, final Executable terms) {
        assertThat(assertThrows(IllegalArgumentException.class, terms).getMessage()).startsWith(part);
    }

    private static Leg semiannual(final CouponTerms coupon) {
        return leg(JAN_2025, JUL_2026, coupon, months(6).build());
    }

    private static Leg repaid(final PrincipalTerms principal) {
        return semiannual(fixed(0.04).build()).toBuilder().setPrincipal(principal).build();
    }

    /// A repayment of a part of the notional at par, on a date of the schedule.
    private static PrincipalPayment part(final PrincipalPeriods periods, final LocalDate date, final double amount) {
        return new PartialPrincipalPayment(periods.paymentDate(date), periods.scheduledDate(date), amount, amount);
    }

    @Test
    @DisplayName("a segment that does not start on a period end of the one before")
    void segmentOffPeriodEnd() {
        final CouponSegment first = new CouponSegment(JAN_2025, fixed(0.04).build(), months(6).build());
        assertRefused("coupons", () -> leg(JAN_2025, JUL_2026).addCoupons(first)
                .addCoupons(new CouponSegment(LocalDate.of(2025, 10, 15), fixed(0.05).build(), months(3).build()))
                .build());
    }

    @Test
    @DisplayName("no segments, a first one off the start date, two out of order, and one from the maturity")
    void segments() {
        final CouponSegment first = new CouponSegment(JAN_2025, fixed(0.04).build(), months(6).build());
        final CouponSegment second = new CouponSegment(JUL_2025, fixed(0.04).build(), months(6).build());
        final CouponSegment atMaturity = new CouponSegment(JUL_2026, fixed(0.04).build(), months(6).build());
        assertRefused("coupons", () -> leg(JAN_2025, JUL_2026).build());
        assertRefused("coupons", () -> leg(JAN_2025, JUL_2026).addCoupons(second).build());
        assertRefused("coupons", () -> leg(JAN_2025, JUL_2026).setCoupons(List.of(first, first)).build());
        assertRefused("coupons", () -> leg(JAN_2025, JUL_2026).setCoupons(List.of(first, atMaturity)).build());
    }

    @Test
    @DisplayName("a notional that is 0 or not finite, and a maturity not after the start")
    void notionalAndMaturity() {
        final Leg leg = semiannual(fixed(0.04).build());
        for (final double notional : new double[] {0.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertRefused("notional", () -> leg.toBuilder().setNotional(notional).build());
        }
        assertRefused("maturity", () -> leg.toBuilder().setMaturityDate(JAN_2025).build());
    }

    @Test
    @DisplayName("a rate that steps inside a coupon period, or starts after the first")
    void rateSteps() {
        assertRefused("rates", () -> semiannual(fixed(0.04).setRates(List.of(RateStep.always(0.04),
                new RateStep(LocalDate.of(2025, 10, 15), 0.05))).build()));
        assertRefused("rates", () -> semiannual(fixed(0.04).setRates(List.of(new RateStep(JUL_2025, 0.05))).build()));
        assertRefused("rates", () -> fixed(0.04).setRates(List.of()).build());
        assertRefused("rates", () -> fixed(0.04).setRates(List.of(new RateStep(JUL_2025, 0.05),
                new RateStep(JAN_2025, 0.04))).build());
    }

    @Test
    @DisplayName("a full first coupon where the first period is longer than a regular one")
    void fullFirstCouponOnALongPeriod() {
        assertRefused("firstCoupon", () -> leg(LocalDate.of(2024, 11, 15), JUL_2026,
                fixed(0.04).setFirstCoupon(FirstCoupon.FULL).build(),
                months(6).setStub(StubConvention.LONG_INITIAL).build()));
    }

    @Test
    @DisplayName("COUPON_PERIODS with a period in days, or with interest that follows the adjusted dates")
    void couponPeriodsSchedule() {
        final FixedCouponTerms coupon = fixed(0.04).setAmountRule(FixedCoupon.AmountRule.COUPON_PERIODS).build();
        assertRefused("amountRule", () -> new CouponSegment(JAN_2025, coupon,
                months(6).setPeriod(Period.ofDays(28)).build()));
        assertRefused("amountRule", () -> new CouponSegment(JAN_2025, coupon,
                months(6).setInterestFollowsAdjustment(true).build()));
        assertDoesNotThrow(() -> new CouponSegment(JAN_2025, coupon, months(6).build()));
    }

    @Test
    @DisplayName("a day count for the amount of an odd period that the coupon would not read")
    void unreadOddPeriodDayCount() {
        final Optional<DayCount> odd = Optional.of(DayCounts.ACTUAL_360);
        final FixedCouponTerms.Builder coupon = fixed(0.04).setOddPeriodDayCount(odd);
        assertRefused("oddPeriodDayCount", () -> coupon.copy().setAccrualDayCount(DayCounts.ACTUAL_360).build());
        coupon.setAmountRule(FixedCoupon.AmountRule.COUPON_PERIODS);
        assertRefused("oddPeriodDayCount", coupon::build);
        final FixedCouponTerms read = coupon.setAccrualDayCount(DayCounts.ACTUAL_360).build();
        assertDoesNotThrow(() -> read.toBuilder().build());
    }

    /// 15 November 2025 is a Saturday, so the first segment accrues to Monday the 17th and the next period is short.
    @Test
    @DisplayName("COUPON_PERIODS after a segment whose interest ran past the date it starts on")
    void couponPeriodsAfterFollowedInterest() {
        final LocalDate may = LocalDate.of(2025, 5, 15);
        final LocalDate november = LocalDate.of(2025, 11, 15);
        final FixedCouponTerms coupon = fixed(0.04).setAmountRule(FixedCoupon.AmountRule.COUPON_PERIODS).build();
        assertRefused("amountRule", () -> leg(may, LocalDate.of(2026, 5, 15))
                .addCoupons(new CouponSegment(may, fixed(0.04).build(),
                        months(6).setInterestFollowsAdjustment(true).build()))
                .addCoupons(new CouponSegment(november, coupon, months(6).build())).build());
    }

    /// Saturday 15 and Sunday 16 November 2025 both move to Monday the 17th.
    @Test
    @DisplayName("a period that has no days left once its dates are adjusted")
    void emptyAdjustedPeriod() {
        assertRefused("interestFollowsAdjustment", () -> leg(LocalDate.of(2025, 11, 14), LocalDate.of(2025, 11, 18),
                fixed(0.04).build(),
                months(6).setPeriod(Period.ofDays(1)).setInterestFollowsAdjustment(true).build()));
    }

    /// Every two days back from Sunday 9 November 2025: Friday the 7th, and the long first period from Thursday the
    /// 6th, part of the regular ones from Wednesday the 5th. The Sunday moves back to that Friday, where the last of
    /// those starts.
    @Test
    @DisplayName("a stub whose reference period has no days left once its dates are adjusted")
    void emptyAdjustedReferencePeriod() {
        assertRefused("interestFollowsAdjustment", () -> leg(LocalDate.of(2025, 11, 6), LocalDate.of(2025, 11, 9),
                fixed(0.04).build(), months(6).setPeriod(Period.ofDays(2)).setStub(StubConvention.LONG_INITIAL)
                        .setCouponAdjustment(DateAdjustments.PRECEDING).setInterestFollowsAdjustment(true).build()));
    }

    /// The coupon scheduled on Saturday 31 January 2026 is paid on Monday 2 February. Where its interest runs to that
    /// Monday, the next coupon cannot be ex-coupon on Sunday the 1st, before its own interest starts.
    @Test
    @DisplayName("an ex-coupon date that is not after the coupon's interest starts")
    void exCouponBeforeAccrual() {
        final LocalDate july2025 = LocalDate.of(2025, 7, 31);
        final LocalDate july2026 = LocalDate.of(2026, 7, 31);
        final ExCouponRule rule = exCoupon(5).setReplacements(Map.of(july2026, LocalDate.of(2026, 2, 1))).build();
        final ScheduleTerms.Builder schedule = months(6).setRoll(RollConventions.END_OF_MONTH).setExCoupon(rule);

        assertRefused("exCoupon", () -> leg(july2025, july2026, fixed(0.04).build(),
                schedule.setInterestFollowsAdjustment(true).build()));
        assertDoesNotThrow(() -> leg(july2025, july2026, fixed(0.04).build(),
                schedule.setInterestFollowsAdjustment(false).build()));
        assertRefused("exCoupon", () -> leg(JAN_2025, JUL_2026, fixed(0.04).build(),
                months(6).setExCoupon(exCoupon(181).build()).build()));
    }

    @Test
    @DisplayName("a replaced ex-coupon date for a date with no coupon")
    void exCouponReplacementOfNothing() {
        final ExCouponRule rule = exCoupon(5).setReplacements(Map.of(LocalDate.of(2025, 7, 16), JUL_2025)).build();
        assertRefused("exCoupon", () -> leg(JAN_2025, JUL_2026, fixed(0.04).build(),
                months(6).setExCoupon(rule).build()));
        assertRefused("exCoupon", () -> leg(JAN_2025, JUL_2026, new NoCoupon(),
                months(6).setExCoupon(rule).build()));
    }

    /// The coupon of Friday 15 August 2025, paid on Wednesday the 20th after a lag of three business days, is the
    /// seller's from the Friday, so it cannot be ex only from Tuesday the 19th. A coupon of Saturday 15 November, paid
    /// on Monday the 17th, may be ex from the Sunday: nothing settles in between.
    @Test
    @DisplayName("an ex-coupon date in a payment lag, after the coupon's interest ends")
    void exCouponInThePaymentLag() {
        final ExCouponRule dayBeforePayment = exCoupon(1).setAnchor(ExCouponRule.Anchor.PAYMENT_DATE).build();
        final LocalDate may = LocalDate.of(2025, 5, 15);
        assertRefused("exCoupon", () -> leg(may, LocalDate.of(2025, 8, 15), fixed(0.04).build(),
                months(3).setPaymentLag(3).setExCoupon(dayBeforePayment).build()));

        final Leg weekend = leg(may, LocalDate.of(2025, 11, 15), fixed(0.04).build(),
                months(6).setExCoupon(dayBeforePayment).build());
        assertEquals(LocalDate.of(2025, 11, 16), CashflowGenerator.generate(weekend).couponPeriods().getFirst()
                .exCouponDate().orElseThrow());
    }

    @Test
    @DisplayName("an ex-coupon date mistyped by a year, or a day after the coupon's own date")
    void exCouponAfterTheCoupon() {
        final ExCouponRule mistyped = exCoupon(5).setReplacements(Map.of(JUL_2025, LocalDate.of(2026, 7, 5)))
                .build();
        assertRefused("exCoupon", () -> leg(JAN_2025, JUL_2026, fixed(0.04).build(),
                months(6).setExCoupon(mistyped).build()));
        assertRefused("exCoupon", () -> leg(JAN_2025, JUL_2026, fixed(0.04).build(), months(6)
                .setExCoupon(exCoupon(0).setFirstWithout(ExCouponRule.FirstWithout.NEXT_DAY).build()).build()));
        assertDoesNotThrow(() -> leg(JAN_2025, JUL_2026, fixed(0.04).build(),
                months(6).setExCoupon(exCoupon(0).build()).build()));
    }

    @Test
    @DisplayName("a principal payment that depends on the market")
    void uncertainPrincipal() {
        final PrincipalPayment uncertain = new PartialPrincipalPayment(JUL_2026, 100.0) {
            @Override
            public boolean isCertain() {
                return false;
            }
        };
        assertThat(assertThrows(IllegalArgumentException.class, () -> repaid(periods -> List.of(uncertain)))
                .getMessage()).startsWith("principal").contains("depends on the market");
    }

    @Test
    @DisplayName("a period of zero for a periodic coupon, though not where there is none")
    void zeroPeriod() {
        final ScheduleTerms atMaturity = months(6).setPeriod(Period.ZERO).build();
        assertRefused("period", () -> new CouponSegment(JAN_2025, fixed(0.04).build(), atMaturity));
        assertDoesNotThrow(() -> leg(JAN_2025, JUL_2026, new NoCoupon(), atMaturity));
        assertDoesNotThrow(() -> leg(JAN_2025, JUL_2026,
                new InterestAtMaturityTerms(0.04, TestLegs.THIRTY_360), atMaturity));
    }

    @Test
    @DisplayName("a schedule that does not fit the leg's dates: its roll, its stub and its regular dates")
    void scheduleOffTheLeg() {
        final FixedCouponTerms coupon = fixed(0.04).build();
        assertRefused("schedule", () -> leg(JAN_2025, JUL_2026, coupon,
                months(6).setRoll(RollConventions.dayOfMonth(20)).build()));
        assertRefused("schedule", () -> leg(JAN_2025.plusMonths(1), JUL_2026, coupon,
                months(6).setStub(StubConvention.NONE).build()));
        assertRefused("schedule", () -> leg(JAN_2025, JUL_2026, coupon,
                months(6).setFirstRegularDate(JAN_2025.minusMonths(6)).build()));
        assertRefused("schedule", () -> leg(JAN_2025, JUL_2026, coupon,
                months(6).setLastRegularDate(JUL_2026.plusMonths(6)).build()));
    }

    private static ExCouponRule.Builder exCoupon(final int days) {
        return ExCouponRule.builder().setCount(days, ExCouponRule.DayKind.CALENDAR_DAYS)
                .setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE).setCalendar(Calendars.WEEKENDS_ONLY)
                .setFirstWithout(ExCouponRule.FirstWithout.ON_DATE);
    }

    @Test
    @DisplayName("repayments that redeem less than the notional, or more")
    void repaymentsOffTheNotional() {
        assertRefused("principal", () -> repaid(periods -> List.of(part(periods, JUL_2026, 99.0))));
        assertRefused("principal", () -> repaid(periods -> List.of()));
        assertRefused("principal", () -> repaid(periods -> List.of(part(periods, JUL_2025, 60.0),
                part(periods, JAN_2026, 60.0), new FullPrincipalPayment(JUL_2026))));
        assertRefused("principal", () -> repaid(periods -> List.of(part(periods, JUL_2025, -10.0),
                part(periods, JUL_2026, 110.0))));
        assertRefused("principal", () -> repaid(periods -> List.of(part(periods, JUL_2026, Double.NaN))));
    }

    @Test
    @DisplayName("a repayment on no payment date, or paid on another day than its date is")
    void repaymentsOffTheDates() {
        final LocalDate october = LocalDate.of(2025, 10, 15);
        assertRefused("principal", () -> repaid(periods -> List.of(part(periods, october, 100.0))));
        assertRefused("principal", () -> repaid(periods -> List.of(new FullPrincipalPayment(october))));
        assertRefused("principal", () -> repaid(periods -> List.of(
                new FullPrincipalPayment(JUL_2026.plusDays(1), JUL_2026))));
    }

    @Test
    @DisplayName("a repayment at maturity paid with the last coupon's lag, which the redemption does not have")
    void redemptionPaidWithTheCouponsLag() {
        final Leg.Builder leg = leg(JAN_2025, JUL_2026)
                .addCoupons(new CouponSegment(JAN_2025, fixed(0.04).build(), months(6).setPaymentLag(2).build()));
        // Two business days after Wednesday 15 July 2026.
        assertRefused("principal", () -> leg.copy().setPrincipal(periods -> List.of(
                new FullPrincipalPayment(LocalDate.of(2026, 7, 17), JUL_2026))).build());
        assertDoesNotThrow(() -> leg.copy().setPrincipal(periods -> List.of(
                new FullPrincipalPayment(JUL_2026, JUL_2026))).build());
    }

    /// Interest to Saturday 15 November 2025 runs to Monday the 17th, when the leg matures too. The coupon is paid two
    /// days later than the redemption, so of two repayments scheduled that Monday the redemption is applied first: all
    /// that is left, and then 40 more.
    @Test
    @DisplayName("repayments of one date that redeem too much in the order they are paid, whatever order they are in")
    void repaymentsOfOneDate() {
        final LocalDate may = LocalDate.of(2025, 5, 15);
        final LocalDate saturday = LocalDate.of(2025, 11, 15);
        final LocalDate monday = LocalDate.of(2025, 11, 17);
        final Leg.Builder leg = leg(may, monday)
                .addCoupons(new CouponSegment(may, fixed(0.04).build(), months(6).setStub(StubConvention.SHORT_FINAL)
                        .setInterestFollowsAdjustment(true).setPaymentLag(2).build()))
                .addCoupons(new CouponSegment(saturday, new NoCoupon(), months(6).build()));

        assertRefused("principal", () -> leg.copy().setPrincipal(periods -> List.of(part(periods, saturday, 40.0),
                new FullPrincipalPayment(periods.paymentDate(monday), periods.scheduledDate(monday)))).build());
        assertDoesNotThrow(() -> leg.copy().setPrincipal(periods -> List.of(part(periods, saturday, 40.0),
                part(periods, monday, 60.0))).build());
    }

    /// Half on 15 January 2026 and half at maturity, at 4%: coupons of 2, 2 and 1.
    @Test
    @DisplayName("a caller's own repayments on the coupon dates are used as the library's are")
    void callersRepayments() {
        final LegCashflows cashflows = CashflowGenerator.generate(repaid(periods -> List.of(
                part(periods, JUL_2026, 50.0), part(periods, JAN_2026, 50.0))));

        assertEquals(5.0, CashflowCalculations.totalInterestPayment(cashflows.schedule(), Scenario.empty()), 1e-12);
    }

    @Test
    @DisplayName("a payment of a notional that is not repaid, which has none")
    void notionalNotRepaid() {
        final Leg leg = semiannual(fixed(0.04).build());

        final LegCashflows cashflows = CashflowGenerator.generate(
                leg.toBuilder().setPrincipal(new Unpaid(List.of())).build());
        assertArrayEquals(new double[] {2.0, 2.0, 2.0}, TestLegs.amounts(cashflows), 1e-12);
        assertEquals(3, cashflows.schedule().size());
        assertRefused("principal", () -> leg.toBuilder()
                .setPrincipal(new Unpaid(List.of(new FullPrincipalPayment(JUL_2026)))).build());
    }

    @Test
    @DisplayName("a leg with neither coupons nor principal, which pays nothing")
    void nothingPaid() {
        assertRefused("principal", () -> semiannual(new NoCoupon()).toBuilder()
                .setPrincipal(new Unpaid(List.of())).build());
    }

    @Test
    @DisplayName("a caller's coupon on other dates than its period's")
    void couponOffItsPeriod() {
        final FixedRate rate = new FixedRate(0.04, TestLegs.THIRTY_360);
        assertRefused("coupon", () -> semiannual(period -> {
            final SchedulePeriod accrual = period.accrual();
            return new FixedCoupon(rate, new SchedulePeriod(accrual.getStartDate(), accrual.getEndDate(),
                    accrual.getStartDate(), accrual.getEndDate().plusDays(1), accrual.getRefStartDate(),
                    accrual.getRefEndDate(), PeriodLength.REGULAR));
        }));
        assertRefused("coupon", () -> semiannual(period -> new FixedCoupon(rate, period.accrual().getStartDate(),
                period.accrual().getEndDate().minusDays(1))));
        assertRefused("coupon", () -> leg(JAN_2025, JUL_2026, period -> new FixedCoupon(rate, period.accrual()),
                months(6).setExCoupon(exCoupon(5).build()).build()));
    }

    /// Interest to Saturday 15 November 2025 runs to Monday the 17th, so a coupon made of the next period's scheduled
    /// dates would count two days again. The leg's first coupon may start before the leg, as a full one does.
    @Test
    @DisplayName("a caller's coupon that accrues from another day than its period does, but for an earlier first one")
    void couponFromAnotherDay() {
        final FixedRate rate = new FixedRate(0.04, TestLegs.THIRTY_360);
        final LocalDate may = LocalDate.of(2025, 5, 15);
        final ScheduleTerms followed = months(6).setInterestFollowsAdjustment(true).build();
        assertRefused("coupon", () -> leg(may, LocalDate.of(2026, 5, 15))
                .addCoupons(new CouponSegment(may, fixed(0.04).build(), followed))
                .addCoupons(new CouponSegment(LocalDate.of(2025, 11, 15),
                        period -> new FixedCoupon(rate, period.scheduled()), followed)).build());
        assertRefused("coupon", () -> semiannual(period -> new FixedCoupon(rate, JAN_2025,
                period.accrual().getEndDate())));
        assertRefused("coupon", () -> semiannual(period -> new FixedCoupon(rate,
                period.accrual().getStartDate().plusDays(1), period.accrual().getEndDate())));
        assertDoesNotThrow(() -> semiannual(period -> new FixedCoupon(rate, period.first()
                ? JAN_2025.minusMonths(1) : period.accrual().getStartDate(), period.accrual().getEndDate())));
    }

    @Test
    @DisplayName("a caller's coupon that accrues to another day than the one it is scheduled on")
    void couponToAnotherDay() {
        final FixedRate rate = new FixedRate(0.04, TestLegs.THIRTY_360);
        assertRefused("coupon", () -> semiannual(period -> {
            final SchedulePeriod accrual = period.accrual();
            return new FixedCoupon(rate, new SchedulePeriod(accrual.getStartDate(), accrual.getEndDate().minusDays(1),
                    accrual.getStartDate(), period.paymentDate(), accrual.getRefStartDate(), accrual.getRefEndDate(),
                    PeriodLength.REGULAR)) {
                @Override
                public LocalDate getScheduledDate() {
                    return accrual.getEndDate();
                }
            };
        }));
    }

    /// No coupon from 15 January to 15 October 2025, then semiannual coupons to 15 July 2026: the short period to 15
    /// January 2026 is part of one from 15 July 2025, when the leg pays no interest.
    @Test
    @DisplayName("a full first coupon that would accrue over a time without coupons")
    void fullFirstCouponAfterNone() {
        final LocalDate october = LocalDate.of(2025, 10, 15);
        final Leg.Builder leg = leg(JAN_2025, JUL_2026)
                .addCoupons(new CouponSegment(JAN_2025, new NoCoupon(), months(6).build()));
        assertRefused("coupon", () -> leg.copy().addCoupons(new CouponSegment(october,
                fixed(0.04).setFirstCoupon(FirstCoupon.FULL).build(), months(6).build())).build());
        assertDoesNotThrow(() -> leg.copy().addCoupons(new CouponSegment(october,
                fixed(0.04).build(), months(6).build())).build());
    }

    /// At −150% compounded annually, a year and a half grows 1 to −0.5 to the power of 1.5, not a real number. Two
    /// years grow it to 0.25, which is one, but the interest accrued on the way there is not.
    @Test
    @DisplayName("a coupon or a repayment whose amount is not a finite number")
    void amountsNotFinite() {
        final InterestRateBasis annually = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.PERIODIC, Frequency.ANNUAL);
        final InterestAtMaturityTerms atMaturity = new InterestAtMaturityTerms(-1.5, annually);
        assertRefused("rate", () -> semiannual(atMaturity));
        assertRefused("rate", () -> leg(JAN_2025, JAN_2025.plusYears(2), atMaturity, months(6).build()));
        assertRefused("rates", () -> leg(JAN_2025, JAN_2025.plusYears(2), fixed(-1.5).setBasis(annually)
                .setAmountRule(FixedCoupon.AmountRule.COMPOUNDED).build(), months(12).build()));
        assertDoesNotThrow(() -> semiannual(new InterestAtMaturityTerms(-0.01, annually)));
        assertRefused("coupon", () -> leg(JAN_2025, JUL_2026).setNotional(Double.MAX_VALUE).addCoupons(
                new CouponSegment(JAN_2025, fixed(100.0).build(), months(6).build())).build());
        assertRefused("principal", () -> repaid(periods -> List.of(
                new PartialPrincipalPayment(JUL_2026, JUL_2026, Double.POSITIVE_INFINITY, 100.0))));
    }

    @Test
    @DisplayName("a day count that cannot measure the periods")
    void dayCountOffThePeriods() {
        final ScheduleTerms weekly = months(6).setPeriod(Period.ofDays(7)).build();
        final InterestRateBasis icma = TestLegs.basis(DayCounts.ACTUAL_ACTUAL_ICMA);
        assertRefused("basis", () -> leg(JAN_2025, JUL_2025, fixed(0.04).setBasis(icma).build(), weekly));
        assertRefused("accrualDayCount", () -> leg(JAN_2025, JUL_2025, fixed(0.04).setBasis(TestLegs.ACT_360)
                .setAccrualDayCount(DayCounts.ACTUAL_ACTUAL_ICMA).build(), weekly));
        assertRefused("basis", () -> leg(JAN_2025, JAN_2025.plusDays(7), new InterestAtMaturityTerms(0.04, icma),
                weekly));
        assertRefused("accrualDayCount", () -> semiannual(fixed(0.04).setAccrualDayCount(new NotANumber()).build()));
    }

    /// Under COUPON_PERIODS a regular period pays 2 whatever its days, but its accrued interest is a share of them.
    @Test
    @DisplayName("a day count that cannot measure the accrued interest, where the amount does not need it")
    void dayCountOfTheAccruedInterestAlone() {
        assertRefused("basis", () -> semiannual(fixed(0.04).setBasis(TestLegs.basis(new NotANumber()))
                .setAmountRule(FixedCoupon.AmountRule.COUPON_PERIODS).build()));
    }

    /// Compounded no times a year, 5% would grow 1 to (1 + 0.05/0)^0 = 1, so the coupon would be 0. A method that does
    /// not read the frequency has no such trouble: 5% simple over a year and a half is 7.5 on 100.
    @Test
    @DisplayName("compounding at a frequency of no times a year, where the method needs one")
    void compoundingWithoutAFrequency() {
        for (final Compounding compounding : List.of(CompoundingMethod.PERIODIC, CompoundingMethod.SIMPLE_FRACTION)) {
            final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, compounding,
                    Frequency.AT_MATURITY);
            assertRefused("basis", () -> new InterestAtMaturityTerms(0.05, basis));
            for (final FixedCoupon.AmountRule rule : FixedCoupon.AmountRule.values()) {
                assertRefused("basis", () -> fixed(0.05).setBasis(basis).setAmountRule(rule).build());
            }
        }
        final InterestRateBasis simple = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE,
                Frequency.AT_MATURITY);
        assertArrayEquals(new double[] {7.5}, TestLegs.amounts(CashflowGenerator.generate(
                semiannual(new InterestAtMaturityTerms(0.05, simple)))), 1e-12);
        assertDoesNotThrow(() -> new InterestAtMaturityTerms(0.05, simple.withCompounding(
                CompoundingMethod.CONTINUOUS)));
    }

    @Test
    @DisplayName("a schedule with a negative lag or period, or regular dates out of order")
    void schedule() {
        assertRefused("paymentLag", () -> months(6).setPaymentLag(-1).build());
        assertRefused("period", () -> months(-6).build());
        assertRefused("firstRegularDate", () -> months(6).setFirstRegularDate(JAN_2026).setLastRegularDate(JUL_2025)
                .build());
        assertRefused("count", () -> exCoupon(-1).build());
    }

    @Test
    @DisplayName("numbers that are not finite, and prices that are not positive")
    void numbers() {
        assertRefused("rate", () -> RateStep.always(Double.NaN));
        assertRefused("rate", () -> new InterestAtMaturityTerms(Double.POSITIVE_INFINITY, TestLegs.THIRTY_360));
        assertRefused("redemptionPrice", () -> new BulletPrincipal(0.0));
        assertRefused("redemptionPrice", () -> new BulletPrincipal(Double.POSITIVE_INFINITY));
        assertRefused("level", () -> new IndexBase.Level(0.0));
        assertRefused("level", () -> new IndexBase.Level(Double.POSITIVE_INFINITY));
        assertRefused("price", () -> new Offering(Double.NaN, OptionalDouble.empty()));
        assertRefused("yield", () -> new Offering(100.0, OptionalDouble.of(Double.NaN)));
    }

    /// A caller's day count that is wrong.
    private record NotANumber() implements DayCount {

        @Override
        public String name() {
            return "NaN";
        }

        @Override
        public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
            return 0;
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
            return Double.NaN;
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate,
                final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
            return Double.NaN;
        }
    }

    /// A notional that sets the interest, and is not to be paid.
    ///
    /// @param given the payments it gives all the same.
    record Unpaid(List<PrincipalPayment> given) implements PrincipalTerms {

        @Override
        public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
            return given;
        }

        @Override
        public boolean repaysNotional() {
            return false;
        }
    }

    @Test
    @DisplayName("a fixed rate outside what its compounding allows is refused, and any rate at simple interest is not")
    void rateOutsideItsCompounding() {
        assertRefused("rates", () -> yearly(2.0, CompoundingMethod.SIMPLE_DISCOUNT));
        assertRefused("rates", () -> yearly(-3.0, CompoundingMethod.PERIODIC));
        assertDoesNotThrow(() -> yearly(0.5, CompoundingMethod.SIMPLE_DISCOUNT));
        assertDoesNotThrow(() -> yearly(-0.5, CompoundingMethod.PERIODIC));
        assertDoesNotThrow(() -> yearly(-3.0, CompoundingMethod.CONTINUOUS));
        assertDoesNotThrow(() -> yearly(-3.0, CompoundingMethod.SIMPLE));
    }

    private static Leg yearly(final double rate, final Compounding compounding) {
        return leg(JAN_2025, JAN_2026, fixed(rate).setBasis(new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                compounding, Frequency.SEMIANNUAL)).build(), months(12).build());
    }
}
