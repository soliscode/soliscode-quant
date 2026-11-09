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
import java.util.Map;
import java.util.function.BiFunction;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Present value to maturity (#20).
///
/// The expected figures are worked by hand. Each coupon is 5% a year on a notional of 100, paid semiannually on the
/// 30/360 day count of ISDA 2006 section 4.16(f): a full half-year is 180/360 of a year, so each coupon is
/// 100 × 0.05 × 180/360 = 2.5. The discount factors are given, not computed: 0.98 to 15 July 2025 and 0.96 to
/// 15 January 2026, so the coupons are worth 2.5 × 0.98 + 2.5 × 0.96 = 4.85 at settlement.
@DisplayName("Test for CashflowPresentValueCalculations")
class CashflowPresentValueCalcsTest {

    /// Rounding in the sums of a few doubles: well under a millionth of a unit of notional.
    private static final double TOLERANCE = 1e-12;

    private static final double NOTIONAL = 100.0;
    private static final LocalDate TRADE = LocalDate.of(2025, 2, 26);
    private static final LocalDate SETTLE = LocalDate.of(2025, 3, 1);
    private static final LocalDate FIRST_PAY = LocalDate.of(2025, 7, 15);
    private static final LocalDate LAST_PAY = LocalDate.of(2026, 1, 15);

    private static final Map<LocalDate, Double> DISCOUNT_FACTORS = Map.of(FIRST_PAY, 0.98, LAST_PAY, 0.96);
    private static final BiFunction<LocalDate, LocalDate, Double> DISCOUNT = (from, to) -> {
        assertEquals(SETTLE, from, "cash flows are discounted to the settle date");
        return DISCOUNT_FACTORS.get(to);
    };

    private static FixedRate coupon() {
        return new FixedRate(0.05, InterestRateBases.US_CORPORATE_BOND);
    }

    @Test
    @DisplayName("with no principal payment, the remaining principal is redeemed on the schedule's last day")
    void redemptionWithoutPrincipalIsTheLastDay() {
        final CashflowSchedule cashflows = CashflowSchedule.of(List.of(
            new FixedCoupon(coupon(), LocalDate.of(2025, 1, 15), FIRST_PAY),
            new FixedCoupon(coupon(), FIRST_PAY, LAST_PAY)), NOTIONAL);

        final PVAnalysis<Double> pva = CashflowPresentValueCalculations.presentValueToMaturity(cashflows, TRADE,
            SETTLE, Scenario.empty(), DISCOUNT);

        assertEquals(LAST_PAY, pva.getRedemptionDate());
        assertEquals(4.85, pva.getPresentValue(), TOLERANCE);
    }

    @Test
    @DisplayName("with a final redemption, the principal is redeemed on its date")
    void redemptionIsTheFinalRedemption() {
        final CashflowSchedule cashflows = CashflowSchedule.of(List.of(
            new FixedCoupon(coupon(), LocalDate.of(2025, 1, 15), FIRST_PAY),
            new FixedCoupon(coupon(), FIRST_PAY, LAST_PAY),
            new FullPrincipalPayment(LAST_PAY)), NOTIONAL);

        final PVAnalysis<Double> pva = CashflowPresentValueCalculations.presentValueToMaturity(cashflows, TRADE,
            SETTLE, Scenario.empty(), DISCOUNT);

        assertEquals(LAST_PAY, pva.getRedemptionDate());
        // The coupons' 4.85 and the principal, 100 × 0.96 = 96.
        assertEquals(100.85, pva.getPresentValue(), TOLERANCE);
    }

    @Test
    @DisplayName("an empty schedule is worth nothing, and is redeemed on the settle date")
    void emptyScheduleIsRedeemedAtSettlement() {
        final PVAnalysis<Double> pva = CashflowPresentValueCalculations.presentValueToMaturity(
            CashflowSchedule.empty(), TRADE, SETTLE, Scenario.empty(), DISCOUNT);

        assertEquals(SETTLE, pva.getRedemptionDate());
        assertEquals(0.0, pva.getPresentValue(), TOLERANCE);
    }
}
