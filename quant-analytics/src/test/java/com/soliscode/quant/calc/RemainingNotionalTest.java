/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The remaining notional judges principal by its scheduled date, and accrued interest is on the notional after the
/// principal scheduled on or before the coupon's accrual start (#48).
///
/// The bond is #47's (`YieldToWorstNotionalTest`): 5% semiannual coupons on 100, paid 15 January and 15 July from
/// 15 January 2025 to maturity on 15 January 2027, on the 30/360 day count of ISDA 2006 section 4.16(f). Half the
/// principal (50) is repaid at par, scheduled on the coupon date 15 January 2026, and the rest at maturity. Accrued
/// interest is the coupon's notional times its rate times the day count's fraction from the accrual start to
/// settlement (*Standard Securities Calculation Methods*, Volume 1, Securities Industry Association, 1993), and the
/// coupon of the period from 15 January 2026 is on the 50 left after the repayment, as its cash amount is. Settled on
/// 15 March 2026, 60 days (30/360) into that period, the accrued interest is 50 × 0.05 × 60/360 = 0.41666…; on the
/// notional before the repayment it would be 100 × 0.05 × 60/360 = 0.83333…, the fault #48 fixes. Each expected
/// figure is worked outside the code in Python's `decimal` to 40 digits. The tolerance, 1e-10 per 100, covers the
/// rounding of a few powers and sums of doubles.
@DisplayName("Remaining notional and the accrued interest on it")
class RemainingNotionalTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);

    private static final LocalDate C0 = LocalDate.of(2025, 1, 15);
    private static final LocalDate C1 = LocalDate.of(2025, 7, 15);
    private static final LocalDate C2 = LocalDate.of(2026, 1, 15);
    private static final LocalDate C3 = LocalDate.of(2026, 7, 15);
    private static final LocalDate C4 = LocalDate.of(2027, 1, 15);
    /// The repayment scheduled on 15 January 2026 paid the day after, as a Following adjustment of a holiday would.
    private static final LocalDate PAID_LATE = LocalDate.of(2026, 1, 16);
    /// A settlement 60 days (30/360) into the period that starts on the repayment's scheduled date.
    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 15);

    /// 50 × 0.05 × 60/360.
    private static final double ACCRUED_ON_50 = 0.4166666666666666666666666666666666666667;
    /// 1.25 × 1.03^(-2/3) + 51.25 × 1.03^(-5/3) − 50 × 0.05 × 60/360: to maturity at 6%, clean.
    private static final double CLEAN_MATURITY_AT_6 = 49.59531099277326644558398760240953174069;
    /// 51.75 × 1.01^(-2/3) − 50 × 0.05 × 60/360: to the call at 2%, clean.
    private static final double CLEAN_CALL_AT_2 = 50.99118300987107200845008577855614959352;

    /// The bond with its repayment of 50 paid on the given date and scheduled on 15 January 2026.
    private static CashflowSchedule amortizing(final LocalDate repaymentPaid) {
        return CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(repaymentPaid, C2, 50.0, 50.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static List<EmbeddedOption> callAt101() {
        return List.of(new EmbeddedFullCallOption(101.0, new EuropeanOptionStyle(C3, 0), false));
    }

    @Test
    @DisplayName("a repayment is judged by its scheduled date, not its payment date")
    void remainingNotionalByScheduledDate() {
        final CashflowSchedule cashflows = amortizing(PAID_LATE);

        // On 15 January 2026 the repayment is scheduled on the date itself: the inclusive form counts it, the
        // exclusive form does not. On its payment date, the day after, both count it.
        assertEquals(100.0, CashflowCalculations.remainingNotional(cashflows, C2, Scenario.empty()), TOLERANCE);
        assertEquals(100.0, CashflowCalculations.remainingNotional(cashflows, C2, false, Scenario.empty()), TOLERANCE);
        assertEquals(50.0, CashflowCalculations.remainingNotional(cashflows, C2, true, Scenario.empty()), TOLERANCE);
        assertEquals(50.0, CashflowCalculations.remainingNotional(cashflows, PAID_LATE, Scenario.empty()), TOLERANCE);
        assertEquals(50.0, CashflowCalculations.remainingNotional(cashflows, PAID_LATE, true, Scenario.empty()),
                TOLERANCE);
    }

    @Test
    @DisplayName("repayments paid out of their scheduled order are applied in the order they are scheduled")
    void remainingNotionalInScheduledOrder() {
        // The repayment of 50 scheduled on 15 January 2026 is paid on the 17th, after the redemption of the rest,
        // scheduled and paid on the 16th, so the schedule, in payment-date order, holds the redemption first. In
        // scheduled order, 50 is repaid of the 100, then the 50 left is redeemed: 100 − 50 − 50 = 0, never below.
        final LocalDate redeemed = LocalDate.of(2026, 1, 16);
        final LocalDate repaid = LocalDate.of(2026, 1, 17);
        final CashflowSchedule cashflows = CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1),
                new FixedCoupon(COUPON, C1, C2), new FullPrincipalPayment(redeemed),
                new PartialPrincipalPayment(repaid, C2, 50.0, 50.0)), 100.0);

        assertEquals(50.0, CashflowCalculations.remainingNotional(cashflows, redeemed, Scenario.empty()), TOLERANCE);
        assertEquals(0.0, CashflowCalculations.remainingNotional(cashflows, redeemed, true, Scenario.empty()),
                TOLERANCE);
        assertEquals(0.0, CashflowCalculations.remainingNotional(cashflows, repaid, Scenario.empty()), TOLERANCE);
        assertEquals(0.0, CashflowCalculations.remainingNotional(cashflows, LocalDate.of(2026, 1, 18),
                Scenario.empty()), TOLERANCE);
    }

    @Test
    @DisplayName("a repayment scheduled on a coupon date and paid after it leaves the next period's accrued on 50")
    void accruedAfterARepaymentPaidLate() {
        final CashflowSchedule cashflows = amortizing(PAID_LATE);

        assertEquals(ACCRUED_ON_50, CashflowCalculations.accruedFixedInterest(cashflows, SETTLE), TOLERANCE);
        assertEquals(ACCRUED_ON_50, CashflowCalculations.accruedInterest(cashflows, SETTLE, Scenario.empty()),
                TOLERANCE);
    }

    @Test
    @DisplayName("a repayment on the accrual start date counts toward the notional the accrued interest is on")
    void accruedAfterARepaymentOnTheAccrualStart() {
        final CashflowSchedule cashflows = amortizing(C2);

        assertEquals(ACCRUED_ON_50, CashflowCalculations.accruedFixedInterest(cashflows, SETTLE), TOLERANCE);
        assertEquals(ACCRUED_ON_50, CashflowCalculations.accruedInterest(cashflows, SETTLE, Scenario.empty()),
                TOLERANCE);
    }

    @Test
    @DisplayName("the clean price from the present value is on the notional after the repayment")
    void cleanPriceFromThePresentValue() {
        final CashflowSchedule cashflows = amortizing(C2);

        assertEquals(CLEAN_MATURITY_AT_6, CashflowYieldCalculations.priceFromYield(cashflows, SETTLE, SETTLE, 0.06,
                BASIS, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, PriceConvention.CLEAN_PRICE,
                Scenario.empty()), TOLERANCE);
        assertEquals(CLEAN_CALL_AT_2, CashflowYieldCalculations.priceFromYield(cashflows, SETTLE, SETTLE, 0.02, BASIS,
                callAt101(), OptionConventions.ONLY_OPTIMAL_CALLS, PriceConvention.CLEAN_PRICE, Scenario.empty()),
                TOLERANCE);
    }

    @Test
    @DisplayName("the clean price from yield to worst is on the notional after the repayment")
    void cleanPriceFromYieldToWorst() {
        final CashflowSchedule cashflows = amortizing(C2);

        // At 6% maturity is the worst, at 2% the call (YieldToWorstNotionalTest).
        assertEquals(CLEAN_MATURITY_AT_6, CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows, 0.06,
                BASIS, SETTLE, SETTLE, PriceConvention.CLEAN_PRICE, callAt101()), TOLERANCE);
        assertEquals(CLEAN_CALL_AT_2, CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows, 0.02,
                BASIS, SETTLE, SETTLE, PriceConvention.CLEAN_PRICE, callAt101()), TOLERANCE);
    }
}
