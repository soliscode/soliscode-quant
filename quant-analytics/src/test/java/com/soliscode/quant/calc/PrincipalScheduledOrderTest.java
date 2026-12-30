/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Every walk over principal applies the principal payments in the order of their scheduled dates, as
/// `CashflowCalculations.remainingNotional` does (#48), with a coupon before a principal payment scheduled on its date
/// (#93) and other payments of one date in the schedule's order (#50). A schedule is in payment-date order, and a
/// business-day adjustment, a tie on the payment date or a caller's schedule can pay a principal payment after one
/// scheduled later.
///
/// Each schedule is on a notional of 100, with 5% semiannual coupons on the 30/360 day count of ISDA 2006 section
/// 4.16(f), each paying notional × 0.05 / 2 for its half year: 2.5 on 100. A coupon is on the notional outstanding
/// over its accrual period (*Standard Securities Calculation Methods*, Volume 1, Securities Industry Association,
/// 1993), so a principal payment scheduled after its period ends leaves it on the notional before that payment. A
/// partial repayment pays 50 for 50 of the notional, and a full redemption pays the notional left at par.
///
/// The present values are discounted with a factor of 1 (a zero rate), so each expected value is the sum of the cash
/// the buyer is paid, worked by hand below; the present value's own discounting is tested elsewhere. Every figure is a
/// short sum of halves and whole numbers, exact in doubles, and the tolerance, 1e-12 per 100, covers only the
/// rounding of the coupon's accrual factor.
@DisplayName("Principal payments are applied in the order of their scheduled dates")
class PrincipalScheduledOrderTest {

    private static final double TOLERANCE = 1e-12;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);

    /// No discounting: the present value is the cash paid.
    private static final BiFunction<LocalDate, LocalDate, Double> UNDISCOUNTED = (from, to) -> 1.0;

    private static final LocalDate SETTLE = LocalDate.of(2025, 7, 15);
    private static final LocalDate COUPON_END = LocalDate.of(2026, 1, 15);
    private static final LocalDate FRIDAY = LocalDate.of(2026, 1, 16);
    private static final LocalDate SATURDAY = LocalDate.of(2026, 1, 17);
    private static final LocalDate SUNDAY = LocalDate.of(2026, 1, 18);
    private static final LocalDate MONDAY = LocalDate.of(2026, 1, 19);

    /// The coupon from settlement to 15 January 2026 (Thursday), paid on it: 2.5 on 100.
    private static Cashflow coupon() {
        return new FixedCoupon(COUPON, SETTLE, COUPON_END);
    }

    /// 50 of the notional repaid, scheduled on Saturday 17 January 2026 and paid on Monday the 19th.
    private static Cashflow partialOnSaturday() {
        return new PartialPrincipalPayment(MONDAY, SATURDAY, 50.0, 50.0);
    }

    /// The rest redeemed at par, scheduled on Sunday 18 January 2026 and paid on Monday the 19th.
    private static Cashflow redemptionOnSunday() {
        return new FullPrincipalPayment(MONDAY, SUNDAY);
    }

    /// The tie: both principal payments are paid on Monday, so a schedule in payment-date order can hold them in
    /// either order.
    private static CashflowSchedule tie(final boolean redemptionFirst) {
        return CashflowSchedule.of(redemptionFirst
                ? List.of(coupon(), redemptionOnSunday(), partialOnSaturday())
                : List.of(coupon(), partialOnSaturday(), redemptionOnSunday()), 100.0);
    }

    /// The late partial: 50 repaid, scheduled on Thursday 15 January 2026 and paid on Saturday the 17th, after the
    /// redemption of the rest, scheduled and paid on Friday the 16th. In payment-date order the redemption comes first.
    private static CashflowSchedule latePartial() {
        return CashflowSchedule.of(List.of(coupon(), new FullPrincipalPayment(FRIDAY),
                new PartialPrincipalPayment(SATURDAY, COUPON_END, 50.0, 50.0)), 100.0);
    }

    /// The late partial with a coupon after the redemption, from Friday the 16th to Monday the 19th, as a caller's
    /// schedule may hold, so that `remaining` has a cash flow left after both principal payments and its notional can
    /// be seen. Nothing is outstanding over that coupon's period, so it pays nothing.
    private static CashflowSchedule latePartialWithTrailingCoupon() {
        return CashflowSchedule.of(List.of(coupon(), new FullPrincipalPayment(FRIDAY),
                new PartialPrincipalPayment(SATURDAY, COUPON_END, 50.0, 50.0),
                new FixedCoupon(COUPON, FRIDAY, MONDAY)), 100.0);
    }

    private static double presentValue(final CashflowSchedule cashflows, final LocalDate settle) {
        return CashflowPresentValueCalculations.presentValueToMaturity(cashflows, settle, settle, Scenario.empty(),
                UNDISCOUNTED).getPresentValue();
    }

    private static double remainingNotional(final CashflowSchedule cashflows, final LocalDate date) {
        return CashflowCalculations.remainingNotional(cashflows, date, true, Scenario.empty());
    }

    /// The OAS lattice walk applies the principal as the present value does (F-007 R-12): on a flat 0% curve at zero
    /// volatility the lattice does not discount, so its present value is the undiscounted present value, settled on
    /// every day from settlement to the last payment. Until #24 this checked the notional path the lattice read,
    /// which the walk no longer uses.
    private static void assertOASAgrees(final CashflowSchedule cashflows) {
        final ZeroRateCurve zero = new ZeroRateCurve.Builder()
                .setBaseDate(SETTLE)
                .setBasis(BASIS)
                .addPoint(0.25, 0.0)
                .addPoint(10.0, 0.0)
                .build();
        for (LocalDate d = SETTLE; d.isBefore(MONDAY); d = d.plusDays(1)) {
            final double oasValue = CashflowOASCalculations.presentValueFromOAS(cashflows, d, d, 0.0, zero,
                    new ConstantFactorPath<>(0.0), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty());
            assertEquals(presentValue(cashflows, d), oasValue, TOLERANCE, "settled on " + d);
        }
    }

    /// The half year to Saturday 17 January 2026, whose coupon is paid on Monday the 19th and whose redemption, due the
    /// same day, on Friday the 16th, as an Indian government security's is (Reserve Bank of India, *Government
    /// Securities Market in India: A Primer*).
    private static CashflowSchedule redemptionPaidBeforeItsCoupon() {
        final LocalDate start = LocalDate.of(2025, 7, 17);
        return CashflowSchedule.of(List.of(
                new FixedCoupon(COUPON, new SchedulePeriod(start, SATURDAY, start, MONDAY, start, SATURDAY,
                        PeriodLength.REGULAR)),
                new FullPrincipalPayment(FRIDAY, SATURDAY)), 100.0);
    }

    @Test
    @DisplayName("a coupon is on the notional before a redemption due with it, though the redemption is paid first")
    void couponBeforeRedemptionOfTheSameDate() {
        final CashflowSchedule cashflows = redemptionPaidBeforeItsCoupon();
        // 2.5 on the 100 outstanding over its period, and 100, where the payment-date order gave the coupon on 0.
        assertEquals(102.5, presentValue(cashflows, SETTLE), TOLERANCE);
        assertEquals(2.5, CashflowCalculations.totalInterestPayment(cashflows, Scenario.empty()), TOLERANCE);
        assertOASAgrees(cashflows);
    }

    @Test
    @DisplayName("tied on the payment date in either order, the present value redeems 50 and 50, not 100 and 50")
    void presentValueOfATie() {
        // 2.5 + 50 + 50: the coupon on 100, the repayment of 50, then the redemption of the 50 left.
        for (final boolean redemptionFirst : new boolean[] {false, true}) {
            assertEquals(102.5, presentValue(tie(redemptionFirst), SETTLE), TOLERANCE, "redemption first "
                    + redemptionFirst);
        }
    }

    @Test
    @DisplayName("tied on the payment date in either order, remaining and remainingNotional agree")
    void remainingOfATie() {
        for (final boolean redemptionFirst : new boolean[] {false, true}) {
            final CashflowSchedule cashflows = tie(redemptionFirst);
            // Settled on Saturday the repayment is the seller's: the redemption of the 50 left remains, worth 50.
            final CashflowSchedule remaining = cashflows.remaining(SATURDAY, Scenario.empty());
            assertEquals(50.0, remaining.getOriginalNotional(), TOLERANCE);
            assertEquals(50.0, remainingNotional(cashflows, SATURDAY), TOLERANCE);
            assertEquals(50.0, presentValue(cashflows, SATURDAY), TOLERANCE);
            assertEquals(100.0, cashflows.remaining(FRIDAY, Scenario.empty()).getOriginalNotional(), TOLERANCE);
            assertEquals(0.0, remainingNotional(cashflows, SUNDAY), TOLERANCE);
            assertEquals(0.0, remainingNotional(cashflows, MONDAY), TOLERANCE);
        }
    }

    @Test
    @DisplayName("tied on the payment date in either order, the OAS walk pays what the present value pays")
    void notionalPathOfATie() {
        assertOASAgrees(tie(false));
        assertOASAgrees(tie(true));
    }

    @Test
    @DisplayName("a repayment paid after a later-scheduled redemption: the present value redeems 50 and 50")
    void presentValueOfALatePartial() {
        // 2.5 + 50 + 50, where the payment-date order gave 2.5 + 100 + 50.
        assertEquals(102.5, presentValue(latePartial(), SETTLE), TOLERANCE);
    }

    @Test
    @DisplayName("a repayment paid after a later-scheduled redemption: remaining and remainingNotional agree")
    void remainingOfALatePartial() {
        final CashflowSchedule cashflows = latePartialWithTrailingCoupon();
        // Settled on Friday both principal payments are the seller's: 100 − 50 − 50 = 0 is left, never −50, and the
        // coupon after them pays 0 on it.
        final CashflowSchedule remaining = cashflows.remaining(FRIDAY, Scenario.empty());
        assertEquals(1, remaining.size());
        assertEquals(0.0, remaining.getOriginalNotional(), TOLERANCE);
        assertEquals(0.0, remainingNotional(cashflows, FRIDAY), TOLERANCE);
        assertEquals(0.0, presentValue(cashflows, FRIDAY), TOLERANCE);
        assertEquals(102.5, presentValue(cashflows, SETTLE), TOLERANCE);
        assertEquals(100.0, latePartial().remaining(COUPON_END.minusDays(1), Scenario.empty()).getOriginalNotional(),
                TOLERANCE);
        assertEquals(50.0, remainingNotional(latePartial(), COUPON_END), TOLERANCE);
    }

    @Test
    @DisplayName("a repayment paid after a later-scheduled redemption: the OAS walk pays what the present value pays")
    void notionalPathOfALatePartial() {
        assertOASAgrees(latePartial());
        assertOASAgrees(latePartialWithTrailingCoupon());
    }

    @Test
    @DisplayName("the total interest pays no coupon on a notional below zero")
    void totalInterestOfALatePartial() {
        // 2.5 on 100, and 0 on the 0 left after both principal payments.
        assertEquals(2.5, CashflowCalculations.totalInterestPayment(latePartialWithTrailingCoupon(),
                Scenario.empty()), TOLERANCE);
    }

    @Test
    @DisplayName("tied on the payment date in either order, remaining after both payments has a notional of 0")
    void remainingAfterBothOfATie() {
        // The tie with a coupon after it, from Sunday to Monday, so that remaining has a cash flow left after both
        // principal payments: 100 − 50 − 50 = 0, never −50, and the coupon pays 0 on it.
        for (final boolean redemptionFirst : new boolean[] {false, true}) {
            final List<Cashflow> withCoupon = new ArrayList<>(tie(redemptionFirst));
            withCoupon.add(new FixedCoupon(COUPON, SUNDAY, MONDAY));
            final CashflowSchedule cashflows = CashflowSchedule.of(withCoupon, 100.0);
            final CashflowSchedule remaining = cashflows.remaining(SUNDAY, Scenario.empty());
            assertEquals(1, remaining.size());
            assertEquals(0.0, remaining.getOriginalNotional(), TOLERANCE, "redemption first " + redemptionFirst);
            assertEquals(0.0, remainingNotional(cashflows, SUNDAY), TOLERANCE);
            assertEquals(0.0, presentValue(cashflows, SUNDAY), TOLERANCE);
            assertOASAgrees(cashflows);
        }
    }

    @Test
    @DisplayName("the final redemption is the principal payment scheduled last, whatever the list order")
    void finalRedemptionScheduledLast() {
        // A repayment of 50 at 102 (51 cash) beside the redemption of the rest at par. The final redemption is the
        // one scheduled last, at par, so the present value's redemption price is 100 and yield to worst redeems the
        // 50 left at par after the repayment: at a zero yield, 2.5 + 51 + 50 = 103.5, as the present value pays.
        final Cashflow partialAt102 = new PartialPrincipalPayment(MONDAY, SATURDAY, 51.0, 50.0);
        final List<CashflowSchedule> schedules = List.of(
                CashflowSchedule.of(List.of(coupon(), partialAt102, redemptionOnSunday()), 100.0),
                CashflowSchedule.of(List.of(coupon(), redemptionOnSunday(), partialAt102), 100.0),
                CashflowSchedule.of(List.of(coupon(), new FullPrincipalPayment(FRIDAY),
                        new PartialPrincipalPayment(SATURDAY, COUPON_END, 51.0, 50.0)), 100.0));
        final List<LocalDate> redemptionDates = List.of(MONDAY, MONDAY, FRIDAY);
        for (int s = 0; s < schedules.size(); s++) {
            final CashflowSchedule cashflows = schedules.get(s);
            final CashflowPresentValueCalculations.PVAnalysis<Double> analysis =
                    CashflowPresentValueCalculations.presentValueToMaturity(cashflows, SETTLE, SETTLE,
                            Scenario.empty(), UNDISCOUNTED);
            assertEquals(103.5, analysis.getPresentValue(), TOLERANCE, "schedule " + s);
            assertEquals(100.0, analysis.getRedemptionPrice(), TOLERANCE, "schedule " + s);
            assertEquals(redemptionDates.get(s), analysis.getRedemptionDate(), "schedule " + s);
            assertEquals(103.5, CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows, 0.0, BASIS, SETTLE,
                    SETTLE, PriceConvention.DIRTY_PRICE, List.of()), TOLERANCE, "schedule " + s);
        }
    }

    @Test
    @DisplayName("a call on a repayment's scheduled date redeems the notional before it, whatever the list order")
    void callOnALatePartialsScheduledDate() {
        // The redemption of the rest is scheduled and paid on Friday the 16th, and 50 is repaid, scheduled on
        // Thursday the 15th and paid on Saturday the 17th, so the list holds the redemption first. A call at 99 on
        // Thursday the 15th redeems the 100 outstanding before the repayment scheduled on it. The continuation from
        // Thursday pays 50 + 50 = 100 > 99, so the issuer calls (a full call exercised optimally,
        // `OptionConventions.ONLY_OPTIMAL_CALLS`) and the buyer is paid 99.
        final CashflowSchedule cashflows = CashflowSchedule.of(List.of(new FullPrincipalPayment(FRIDAY),
                new PartialPrincipalPayment(SATURDAY, COUPON_END, 50.0, 50.0)), 100.0);
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(99.0,
                new EuropeanOptionStyle(COUPON_END, 0), false));

        final CashflowPresentValueCalculations.PVAnalysis<Double> analysis =
                CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, SETTLE, SETTLE, call,
                        OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), UNDISCOUNTED, UNDISCOUNTED,
                        Cashflow::getDate, DayCounts.ACTUAL_365_FIXED);

        assertEquals(99.0, analysis.getPresentValue(), TOLERANCE);
        assertEquals(COUPON_END, analysis.getRedemptionDate());
    }

    @Test
    @DisplayName("a coupon paid after a repayment scheduled later than it is on the notional before the repayment")
    void couponPaidAfterALaterRepayment() {
        // The coupon to Thursday 15 January is paid on Monday the 19th, adjusted; 50 is repaid on Friday the 16th, and
        // the rest on Tuesday the 20th. The coupon's period ends before the repayment: 2.5 on 100, + 50 + 50.
        final LocalDate tuesday = MONDAY.plusDays(1);
        final Cashflow adjustedCoupon = new FixedCoupon(COUPON, new SchedulePeriod(SETTLE, COUPON_END, SETTLE, MONDAY,
                SETTLE, COUPON_END, PeriodLength.REGULAR));
        final CashflowSchedule cashflows = CashflowSchedule.of(List.of(new PartialPrincipalPayment(FRIDAY, 50.0, 50.0),
                adjustedCoupon, new FullPrincipalPayment(tuesday)), 100.0);

        assertEquals(102.5, presentValue(cashflows, SETTLE), TOLERANCE);
        // At a zero yield, yield to worst's dirty price, with no options, is the same sum.
        assertEquals(102.5, CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows, 0.0, BASIS, SETTLE,
                SETTLE, PriceConvention.DIRTY_PRICE, List.of()), TOLERANCE);
        assertEquals(2.5, CashflowCalculations.totalInterestPayment(cashflows, Scenario.empty()), TOLERANCE);
    }
}
