/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.schedule.StubConvention;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.terms.TestLegs.ACT_360;
import static com.soliscode.quant.terms.TestLegs.amounts;
import static com.soliscode.quant.terms.TestLegs.fixed;
import static com.soliscode.quant.terms.TestLegs.interest;
import static com.soliscode.quant.terms.TestLegs.leg;
import static com.soliscode.quant.terms.TestLegs.months;
import static com.soliscode.quant.terms.TestLegs.paidOn;
import static com.soliscode.quant.terms.TestLegs.principal;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The cash flows of fixed, zero-coupon and interest-at-maturity legs (F-002 requirements R-08, R-09, R-14 and R-17).
///
/// Every figure is worked by hand beside its test, from the calendar and the day counts of ISDA 2006 section 4.16:
/// 30/360 gives a half year of regular dates exactly 180 days, and Actual/360 the days between the dates. The
/// tolerance, 1e-12 per 100, covers the rounding of a few products of doubles.
@DisplayName("The cash flows a leg's terms make")
class CashflowGeneratorTest {

    private static final double TOLERANCE = 1e-12;

    private static final LocalDate JAN_2025 = LocalDate.of(2025, 1, 15);
    private static final LocalDate JUL_2025 = LocalDate.of(2025, 7, 15);
    private static final LocalDate JAN_2026 = LocalDate.of(2026, 1, 15);
    private static final LocalDate JUL_2026 = LocalDate.of(2026, 7, 15);
    private static final LocalDate JAN_2027 = LocalDate.of(2027, 1, 15);

    private static final LocalDate MAY = LocalDate.of(2025, 5, 15);
    private static final LocalDate AUGUST = LocalDate.of(2025, 8, 15);
    /// A Saturday.
    private static final LocalDate NOVEMBER = LocalDate.of(2025, 11, 15);
    private static final LocalDate NOVEMBER_MONDAY = LocalDate.of(2025, 11, 17);
    /// A Sunday.
    private static final LocalDate FEBRUARY = LocalDate.of(2026, 2, 15);
    private static final LocalDate FEBRUARY_MONDAY = LocalDate.of(2026, 2, 16);

    @Test
    @DisplayName("a fixed leg pays its rate over each period and its notional at the end")
    void fixedLeg() {
        final LegCashflows cashflows = CashflowGenerator.generate(
                leg(JAN_2025, JAN_2026, fixed(0.04).build(), months(6).build()));

        assertArrayEquals(new double[] {2.0, 2.0}, amounts(cashflows), TOLERANCE);
        assertEquals(List.of(JUL_2025, JAN_2026), paidOn(cashflows));
        assertEquals(JAN_2026, principal(cashflows).getDate());
        assertEquals(100.0, principal(cashflows).getCashAmount(Scenario.empty(), 100.0), TOLERANCE);
        assertEquals(100.0, cashflows.schedule().getOriginalNotional());
        assertEquals(List.of(JAN_2025, JUL_2025, JAN_2026), cashflows.regularDates());
        assertEquals(JAN_2026, cashflows.redemptionDate());
        assertEquals(List.of(true, false), cashflows.couponPeriods().stream().map(CouponPeriod::first).toList());
        assertEquals(List.of(false, true), cashflows.couponPeriods().stream().map(CouponPeriod::last).toList());
    }

    @Test
    @DisplayName("a leg's cash flows are positive whichever side it is")
    void paidLeg() {
        final Leg received = leg(JAN_2025, JAN_2026, fixed(0.04).build(), months(6).build());

        final LegCashflows paid = CashflowGenerator.generate(received.toBuilder().setSide(Side.PAY).build());

        assertArrayEquals(new double[] {2.0, 2.0}, amounts(paid), TOLERANCE);
        assertEquals(100.0, principal(paid).getCashAmount(Scenario.empty(), 100.0), TOLERANCE);
    }

    /// 4% to 15 January 2026 and 5% after it: halves of 2 and then of 2.5.
    @Test
    @DisplayName("a rate that steps up pays each period the rate in force when it starts")
    void rateSteps() {
        final FixedCouponTerms stepUp = fixed(0.04)
                .setRates(List.of(new RateStep(JAN_2025, 0.04), new RateStep(JAN_2026, 0.05))).build();

        assertArrayEquals(new double[] {2.0, 2.0, 2.5, 2.5},
                amounts(CashflowGenerator.generate(leg(JAN_2025, JAN_2027, stepUp, months(6).build()))), TOLERANCE);
    }

    /// Issued on 15 March 2025 for a coupon on 15 July: 120 of 180 days at 6%, 2 prorated and 3 in full. On 15 April
    /// the prorated coupon has accrued 30 days, 0.5, and the full one 90 days from 15 January, 1.5, which the buyer
    /// pays the seller ("adjustment being made on sale for accrued interest", Danmarks Nationalbank, terms of DGB 2.00%
    /// 2028).
    @Test
    @DisplayName("a full first coupon pays the whole period and accrues from where it would have started")
    void fullFirstCoupon() {
        final LocalDate issue = LocalDate.of(2025, 3, 15);
        final LocalDate april = LocalDate.of(2025, 4, 15);
        final LegCashflows prorated = CashflowGenerator.generate(
                leg(issue, JUL_2026, fixed(0.06).build(), months(6).build()));

        assertArrayEquals(new double[] {2.0, 3.0, 3.0}, amounts(prorated), TOLERANCE);
        assertEquals(0.5, prorated.accruedInterest(april, Scenario.empty()), TOLERANCE);
        assertEquals(List.of(JUL_2025, JAN_2026, JUL_2026), prorated.regularDates());

        for (final FixedCoupon.AmountRule rule : List.of(FixedCoupon.AmountRule.DAY_COUNT,
                FixedCoupon.AmountRule.COUPON_PERIODS)) {
            final LegCashflows full = CashflowGenerator.generate(leg(issue, JUL_2026,
                    fixed(0.06).setFirstCoupon(FirstCoupon.FULL).setAmountRule(rule).build(), months(6).build()));

            assertArrayEquals(new double[] {3.0, 3.0, 3.0}, amounts(full), TOLERANCE, rule.toString());
            assertEquals(1.5, full.accruedInterest(april, Scenario.empty()), TOLERANCE, rule.toString());
        }
    }

    /// From 15 January to 15 April 2025 there are 90 days (16 + 28 + 31 + 15), and 90 by 30/360 too. The coupon is 2 by
    /// 30/360 whatever counts the accrual, which is 100 × 0.04 × 90/365 by Actual/365 (Fixed).
    @Test
    @DisplayName("a day count for accrued interest alone leaves the coupons as they are")
    void separateAccrualDayCount() {
        final LocalDate april = LocalDate.of(2025, 4, 15);
        final LegCashflows cashflows = CashflowGenerator.generate(leg(JAN_2025, JAN_2026,
                fixed(0.04).setAccrualDayCount(DayCounts.ACTUAL_365_FIXED).build(), months(6).build()));

        assertArrayEquals(new double[] {2.0, 2.0}, amounts(cashflows), TOLERANCE);
        assertEquals(4.0 * 90 / 365, cashflows.accruedInterest(april, Scenario.empty()), TOLERANCE);
    }

    /// 15 August 2026 is a Saturday. Indian government securities pay a coupon on the next working day and the
    /// redemption on the one before (Reserve Bank of India, *Government Securities Market in India: A Primer*, Q 1.4):
    /// the principal on Friday the 14th and the coupon on Monday the 17th. The coupon is still on the notional that the
    /// Friday repaid, 3.5 at 7%, so the leg pays 7 of interest in all.
    @Test
    @DisplayName("a redemption moved back is paid before the last coupon, which keeps its notional")
    void redemptionAdjustment() {
        final LocalDate maturity = LocalDate.of(2026, 8, 15);
        final LegCashflows cashflows = CashflowGenerator.generate(leg(AUGUST, maturity, fixed(0.07).build(),
                months(6).setRedemptionAdjustment(DateAdjustments.PRECEDING).build()));

        assertEquals(List.of(FEBRUARY_MONDAY, LocalDate.of(2026, 8, 17)), paidOn(cashflows));
        assertEquals(LocalDate.of(2026, 8, 14), principal(cashflows).getDate());
        assertEquals(maturity, principal(cashflows).getScheduledDate());
        assertEquals(7.0, CashflowCalculations.totalInterestPayment(cashflows.schedule(), Scenario.empty()),
                TOLERANCE);
    }

    /// Two business days after Friday 15 August 2025 is Tuesday the 19th. 15 November is a Saturday, moved to Monday
    /// the 17th, and two after that is Wednesday the 19th. The principal is not delayed.
    @Test
    @DisplayName("a payment lag delays the coupons after their dates are adjusted, and not the principal")
    void paymentLag() {
        final LegCashflows cashflows = CashflowGenerator.generate(
                leg(MAY, NOVEMBER, fixed(0.04).build(), months(3).setPaymentLag(2).build()));

        assertEquals(List.of(LocalDate.of(2025, 8, 19), LocalDate.of(2025, 11, 19)), paidOn(cashflows));
        assertEquals(List.of(AUGUST, NOVEMBER),
                interest(cashflows).stream().map(Cashflow::getScheduledDate).toList());
        assertArrayEquals(new double[] {1.0, 1.0}, amounts(cashflows), TOLERANCE);
        assertEquals(NOVEMBER_MONDAY, principal(cashflows).getDate());
        assertEquals(2.0, CashflowCalculations.totalInterestPayment(cashflows.schedule(), Scenario.empty()),
                TOLERANCE);
    }

    /// Periods of 28 days, as Mexico's Bonos have: 100 × 0.09 × 28/360 = 0.7 each.
    @Test
    @DisplayName("periods may be counted in days")
    void periodsInDays() {
        final LegCashflows cashflows = CashflowGenerator.generate(
                leg(LocalDate.of(2025, 1, 2), LocalDate.of(2025, 3, 27), fixed(0.09).setBasis(ACT_360).build(),
                        months(1).setPeriod(Period.ofDays(28)).build()));

        assertEquals(List.of(LocalDate.of(2025, 1, 30), LocalDate.of(2025, 2, 27), LocalDate.of(2025, 3, 27)),
                paidOn(cashflows));
        assertArrayEquals(new double[] {0.7, 0.7, 0.7}, amounts(cashflows), TOLERANCE);
    }

    /// At 3.6% by Actual/360, 100 earns 0.01 a day. Unadjusted, the periods from 15 May have 92, 92 and 92 days. Moved
    /// with the payments, to Friday 15 August, Monday 17 November and Monday 16 February, they have 92, 94 and 91.
    @Test
    @DisplayName("interest that follows the adjusted dates accrues to them, and starts again from them")
    void interestFollowsAdjustment() {
        final FixedCouponTerms coupon = fixed(0.036).setBasis(ACT_360).build();
        final LegCashflows unadjusted = CashflowGenerator.generate(leg(MAY, FEBRUARY, coupon, months(3).build()));
        final LegCashflows followed = CashflowGenerator.generate(
                leg(MAY, FEBRUARY, coupon, months(3).setInterestFollowsAdjustment(true).build()));

        assertArrayEquals(new double[] {0.92, 0.92, 0.92}, amounts(unadjusted), TOLERANCE);
        assertArrayEquals(new double[] {0.92, 0.94, 0.91}, amounts(followed), TOLERANCE);
        assertEquals(paidOn(unadjusted), paidOn(followed));
        assertEquals(FEBRUARY, unadjusted.redemptionDate());
        assertEquals(FEBRUARY_MONDAY, followed.redemptionDate());
        assertEquals(FEBRUARY_MONDAY, principal(followed).getScheduledDate());
        assertEquals(2.77, CashflowCalculations.totalInterestPayment(followed.schedule(), Scenario.empty()),
                TOLERANCE);
    }

    /// From 15 January to Saturday 15 November 2025 there are 304 days, and 306 to Monday the 17th: 3.04 and 3.06 at
    /// 3.6% simple by Actual/360.
    @Test
    @DisplayName("interest at maturity is one payment, with the principal")
    void interestAtMaturity() {
        final InterestAtMaturityTerms coupon = new InterestAtMaturityTerms(0.036,
                new InterestRateBasis(DayCounts.ACTUAL_360, CompoundingMethod.SIMPLE, Frequency.ANNUAL));
        final LegCashflows unadjusted = CashflowGenerator.generate(leg(JAN_2025, NOVEMBER, coupon,
                months(12).build()));
        final LegCashflows followed = CashflowGenerator.generate(leg(JAN_2025, NOVEMBER, coupon,
                months(12).setInterestFollowsAdjustment(true).build()));

        assertArrayEquals(new double[] {3.04}, amounts(unadjusted), TOLERANCE);
        assertArrayEquals(new double[] {3.06}, amounts(followed), TOLERANCE);
        for (final LegCashflows cashflows : List.of(unadjusted, followed)) {
            assertEquals(List.of(NOVEMBER_MONDAY), paidOn(cashflows));
            assertEquals(NOVEMBER_MONDAY, principal(cashflows).getDate());
            assertEquals(List.of(), cashflows.regularDates());
        }
        assertEquals(NOVEMBER, unadjusted.redemptionDate());
        assertEquals(NOVEMBER_MONDAY, followed.redemptionDate());
    }

    @Test
    @DisplayName("a leg without coupons pays its principal alone, on the next business day")
    void noCoupon() {
        final LegCashflows cashflows = CashflowGenerator.generate(
                leg(JAN_2025, NOVEMBER, new NoCoupon(), months(6).setInterestFollowsAdjustment(true).build()));

        assertEquals(1, cashflows.schedule().size());
        assertEquals(NOVEMBER, principal(cashflows).getScheduledDate());
        assertEquals(NOVEMBER_MONDAY, principal(cashflows).getDate());
        assertEquals(List.of(), cashflows.couponPeriods());
        assertEquals(0.0, cashflows.accruedInterest(JUL_2025, Scenario.empty()));
    }

    /// Semiannual at 4% to 15 January 2026, then quarterly at 6%: 2, 2, then 1.5 twice.
    @Test
    @DisplayName("a second segment changes the coupon and the frequency from its start")
    void segments() {
        final Leg leg = leg(JAN_2025, JUL_2026)
                .addCoupons(new CouponSegment(JAN_2025, fixed(0.04).build(), months(6).build()))
                .addCoupons(new CouponSegment(JAN_2026, fixed(0.06).build(), months(3).build())).build();

        final LegCashflows cashflows = CashflowGenerator.generate(leg);

        final LocalDate april = LocalDate.of(2026, 4, 15);
        assertArrayEquals(new double[] {2.0, 2.0, 1.5, 1.5}, amounts(cashflows), TOLERANCE);
        assertEquals(List.of(JUL_2025, JAN_2026, april, JUL_2026), paidOn(cashflows));
        assertEquals(List.of(JAN_2025, JUL_2025, JAN_2026, april, JUL_2026), cashflows.regularDates());
        assertEquals(List.of(true, false, false, false),
                cashflows.couponPeriods().stream().map(CouponPeriod::first).toList());
    }

    /// Beijing's calendar covers 2018 to 2027. Its segment ends in June 2027, and the leg two years later. Sunday 15
    /// June 2025 and Monday 15 December 2025 are the first two dates, and 4% pays 2 for each half year.
    @Test
    @DisplayName("a segment's calendar need not cover the years after it")
    void segmentWithinItsCalendar() {
        final LocalDate start = LocalDate.of(2025, 6, 15);
        final LocalDate change = LocalDate.of(2027, 6, 15);
        final CouponSegment beijing = new CouponSegment(start, fixed(0.04).build(),
                months(6).setCalendar(Calendars.BEIJING).build());
        final Leg leg = leg(start, LocalDate.of(2029, 6, 15)).addCoupons(beijing)
                .addCoupons(new CouponSegment(change, fixed(0.04).build(), months(6).build())).build();

        final LegCashflows cashflows = CashflowGenerator.generate(leg);

        assertArrayEquals(new double[] {2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0, 2.0}, amounts(cashflows), TOLERANCE);
        assertEquals(CashflowGenerator.generate(leg(start, change).addCoupons(beijing).build()).couponPeriods()
                .stream().map(CouponPeriod::scheduled).toList(),
                cashflows.couponPeriods().subList(0, 4).stream().map(CouponPeriod::scheduled).toList());
    }

    /// No coupon to 15 January 2026, then 4% semiannually: 2 and 2, accruing from that date.
    @Test
    @DisplayName("coupons may start after a time without any")
    void deferredCoupons() {
        final Leg leg = leg(JAN_2025, JAN_2027)
                .addCoupons(new CouponSegment(JAN_2025, new NoCoupon(), months(6).build()))
                .addCoupons(new CouponSegment(JAN_2026, fixed(0.04).build(), months(6).build())).build();

        final LegCashflows cashflows = CashflowGenerator.generate(leg);

        assertArrayEquals(new double[] {2.0, 2.0}, amounts(cashflows), TOLERANCE);
        assertEquals(List.of(JUL_2026, JAN_2027), paidOn(cashflows));
        assertEquals(JAN_2026, cashflows.couponPeriods().getFirst().accrual().getStartDate());
    }

    /// The first segment ends on Saturday 15 November 2025 and accrues to Monday the 17th, so the next coupon, at 3.6%
    /// by Actual/360 to 15 February, unadjusted, has 90 days and not 92.
    @Test
    @DisplayName("a segment accrues from where the one before it stopped")
    void segmentAfterFollowedInterest() {
        final FixedCouponTerms coupon = fixed(0.036).setBasis(ACT_360).build();
        final Leg leg = leg(MAY, FEBRUARY)
                .addCoupons(new CouponSegment(MAY, coupon, months(3).setInterestFollowsAdjustment(true).build()))
                .addCoupons(new CouponSegment(NOVEMBER, coupon, months(3).build())).build();

        assertArrayEquals(new double[] {0.92, 0.94, 0.90}, amounts(CashflowGenerator.generate(leg)), TOLERANCE);
    }

    /// 4% semiannually by Actual/Actual (ICMA) from 15 August 2025, a short first period of the regular one from 15
    /// May to Saturday 15 November, which moves to Monday the 17th. The coupon is 2 × 94/186: 16 + 30 + 31 + 17 days
    /// from 15 August, over the 184 days from 15 May to the 15th and two more. The next, from the 17th to Friday 15 May
    /// 2026, is a whole regular period of its own dates and pays 2.
    @Test
    @DisplayName("the reference period of a coupon moves with its accrual")
    void referencePeriodFollowsAdjustment() {
        final LegCashflows cashflows = CashflowGenerator.generate(leg(AUGUST, LocalDate.of(2026, 5, 15),
                fixed(0.04).setBasis(TestLegs.basis(DayCounts.ACTUAL_ACTUAL_ICMA)).build(),
                months(6).setInterestFollowsAdjustment(true).build()));

        assertArrayEquals(new double[] {2.0 * 94 / 186, 2.0}, amounts(cashflows), TOLERANCE);
    }

    /// Interest to Saturday 15 November 2025 runs to Monday the 17th, and a day or two without coupons follow the
    /// Saturday. The principal, due on Sunday the 16th, is scheduled no earlier than the last coupon, which stays on
    /// 100: 0.92 and 0.94 at 0.01 a day.
    @Test
    @DisplayName("a segment without coupons does not take back days already accrued")
    void shortTimeWithoutCoupons() {
        final FixedCouponTerms coupon = fixed(0.036).setBasis(ACT_360).build();
        final LocalDate sunday = LocalDate.of(2025, 11, 16);
        final CouponSegment followed = new CouponSegment(MAY, coupon,
                months(3).setStub(StubConvention.SHORT_FINAL).setInterestFollowsAdjustment(true)
                        .setPaymentLag(2).build());
        final CouponSegment none = new CouponSegment(NOVEMBER, new NoCoupon(), months(3).build());

        final LegCashflows toSunday = CashflowGenerator.generate(
                leg(MAY, sunday).addCoupons(followed).addCoupons(none).build());
        assertEquals(NOVEMBER_MONDAY, toSunday.redemptionDate());
        assertEquals(1.86, CashflowCalculations.totalInterestPayment(toSunday.schedule(), Scenario.empty()),
                TOLERANCE);

        final LegCashflows resumed = CashflowGenerator.generate(leg(MAY, FEBRUARY.plusDays(1)).addCoupons(followed)
                .addCoupons(none).addCoupons(new CouponSegment(sunday, coupon, months(3).build())).build());
        assertEquals(NOVEMBER_MONDAY, resumed.couponPeriods().getLast().accrual().getStartDate());

        // Half is repaid with the coupon of the 15th, on the 19th, and half at maturity on the 17th: both are
        // scheduled on the 17th.
        final Leg repaid = leg(MAY, NOVEMBER_MONDAY).addCoupons(followed).addCoupons(none)
                .setPrincipal(periods -> List.of(NOVEMBER, NOVEMBER_MONDAY).stream()
                        .<PrincipalPayment>map(date -> new PartialPrincipalPayment(periods.paymentDate(date),
                                periods.scheduledDate(date), 50.0, 50.0)).toList()).build();
        assertEquals(List.of(NOVEMBER_MONDAY, LocalDate.of(2025, 11, 19)), CashflowGenerator.generate(repaid)
                .schedule().stream().filter(Cashflow::isPrincipal).map(Cashflow::getDate).sorted().toList());
    }

    @Test
    @DisplayName("a caller's own coupon is used as the library's are")
    void callersCoupon() {
        final FixedRate rate = new FixedRate(0.04, TestLegs.THIRTY_360);
        final CouponTerms twiceTheLast = period -> new FixedCoupon(
                period.last() ? new FixedRate(0.08, TestLegs.THIRTY_360) : rate, period.accrual(),
                period.exCouponDate());

        final LegCashflows cashflows = CashflowGenerator.generate(
                leg(JAN_2025, JAN_2026, twiceTheLast, months(6).build()));

        assertArrayEquals(new double[] {2.0, 4.0}, amounts(cashflows), TOLERANCE);
        assertEquals(JUL_2025, ((InterestPayment) interest(cashflows).getLast()).getAccrualStartDate());
    }

    @Test
    @DisplayName("a price other than par is what the principal pays")
    void redemptionPrice() {
        final Leg leg = leg(JAN_2025, JAN_2026, fixed(0.04).build(), months(6).build()).toBuilder()
                .setNotional(1000.0).setPrincipal(new BulletPrincipal(102.0)).build();

        assertEquals(1020.0, principal(CashflowGenerator.generate(leg)).getCashAmount(Scenario.empty(), 1000.0),
                1e-9);
    }

    /// 17 October 2026 is a Saturday, and the coupon before the segment is paid on Monday the 19th or Friday the 16th.
    @Test
    @DisplayName("interest at maturity after a paid coupon has the start that coupon is paid on, adjusted")
    void interestAtMaturityAfterACoupon() {
        final LocalDate saturday = LocalDate.of(2026, 10, 17);
        final LocalDate sunday = LocalDate.of(2026, 10, 18);

        assertEquals(LocalDate.of(2026, 10, 19), couponThenMaturity(saturday, LocalDate.of(2027, 1, 18),
                DateAdjustments.FOLLOWING).couponPeriods().getLast().scheduled().getAdjustedStartDate());
        final LegCashflows weekend = couponThenMaturity(saturday, sunday, DateAdjustments.PRECEDING);
        final SchedulePeriod last = weekend.couponPeriods().getLast().scheduled();
        assertEquals(LocalDate.of(2026, 10, 16), last.getAdjustedStartDate());
        assertEquals(LocalDate.of(2026, 10, 16), last.getAdjustedEndDate());
        // The interest is still from the Saturday: one day at 3.6% simple by Actual/360.
        assertEquals(0.01, amounts(weekend)[1], TOLERANCE);
    }

    @Test
    @DisplayName("interest at maturity may start in a year its calendar does not cover, and may not end in one")
    void interestAtMaturityFromAnUncoveredYear() {
        // The Hong Kong calendar starts in 2007.
        final LocalDate start = LocalDate.of(2006, 6, 15);
        final LocalDate change = LocalDate.of(2006, 12, 15);
        final ScheduleTerms hongKong = TestLegs.months(6).setCalendar(Calendars.HONG_KONG).build();
        final Leg.Builder leg = TestLegs.leg(start, LocalDate.of(2008, 12, 15))
                .addCoupons(new CouponSegment(start, TestLegs.fixed(0.04).build(), TestLegs.months(6)
                        .setStub(StubConvention.SHORT_FINAL).build()))
                .addCoupons(new CouponSegment(change, new InterestAtMaturityTerms(0.036, ACT_360), hongKong));
        final LegCashflows cashflows = CashflowGenerator.generate(leg.build());

        assertEquals(change, cashflows.couponPeriods().getLast().scheduled().getAdjustedStartDate());
        // 731 days at 3.6% simple by Actual/360.
        assertArrayEquals(new double[] {2.0, 7.31}, amounts(cashflows), TOLERANCE);
        assertThrows(YearNotCoveredException.class, () -> leg.copy().setMaturityDate(LocalDate.of(2006, 12, 29))
                .build());
    }

    private static LegCashflows couponThenMaturity(final LocalDate change, final LocalDate maturity,
            final DateAdjustment adjustment) {
        final LocalDate start = change.minusMonths(6);
        final ScheduleTerms schedule = TestLegs.months(6).setStub(StubConvention.SHORT_FINAL)
                .setCouponAdjustment(adjustment).build();
        return CashflowGenerator.generate(TestLegs.leg(start, maturity)
                .addCoupons(new CouponSegment(start, TestLegs.fixed(0.04).build(), schedule))
                .addCoupons(new CouponSegment(change, new InterestAtMaturityTerms(0.036, ACT_360), schedule))
                .build());
    }

    @Test
    @DisplayName("a first period over a weekend may be paid before the day it starts, unless interest follows that")
    void firstPeriodPaidBeforeItsStart() {
        // From Saturday 30 to Sunday 31 August 2025, paid on Friday the 29th: the Monday is in the next month.
        final LocalDate start = LocalDate.of(2025, 8, 30);
        final ScheduleTerms.Builder schedule = months(6).setRoll(RollConventions.END_OF_MONTH)
                .setCouponAdjustment(DateAdjustments.MODIFIED_FOLLOWING);
        final Leg.Builder leg = leg(start, LocalDate.of(2026, 8, 31));
        final LegCashflows cashflows = CashflowGenerator.generate(leg.copy()
                .addCoupons(new CouponSegment(start, fixed(0.04).setBasis(ACT_360).build(), schedule.build()))
                .build());

        assertEquals(List.of(LocalDate.of(2025, 8, 29), LocalDate.of(2026, 2, 27), LocalDate.of(2026, 8, 31)),
                paidOn(cashflows));
        assertEquals(4.0 / 360, amounts(cashflows)[0], TOLERANCE);
        assertEquals(LocalDate.of(2025, 8, 29), cashflows.couponPeriods().getFirst().scheduled()
                .getAdjustedStartDate());
        final IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class, () -> leg.copy()
                .addCoupons(new CouponSegment(start, fixed(0.04).build(),
                        schedule.setInterestFollowsAdjustment(true).build())).build());
        assertTrue(refusal.getMessage().startsWith("interestFollowsAdjustment"), refusal.getMessage());
    }
}
