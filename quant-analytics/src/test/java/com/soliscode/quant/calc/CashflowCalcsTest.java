/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.model.Scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for CashflowCalcs")
public class CashflowCalcsTest {

    @Nested
    class RemainingNotional {

        @Test
        @DisplayName(" that the remaining notional is correct for principal at maturity")
        public void testRemainingNotionalForFullPrincipalPaymentOnly() {
            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(LocalDate.of(2023, 4, 1))
                    .setMaturityDate(LocalDate.of(2025, 4, 1))
                    .setAnnualRate(0.05)
                    .build();

            double notionalAtFirstSettle = CashflowCalculations.remainingNotional(bond.getCashflows(),
                    LocalDate.of(2023, 4, 1), Scenario.empty());
            assertEquals(100.0, notionalAtFirstSettle);

            double notionalBeforeMaturity = CashflowCalculations.remainingNotional(bond.getCashflows(),
                    LocalDate.of(2025, 3, 31), Scenario.empty());
            assertEquals(100.0, notionalBeforeMaturity);

            double notionalAtMaturity = CashflowCalculations.remainingNotional(bond.getCashflows(),
                    LocalDate.of(2025, 4, 1), Scenario.empty());
            assertEquals(100.0, notionalAtMaturity);

            double notionalAfterMaturity = CashflowCalculations.remainingNotional(bond.getCashflows(),
                    LocalDate.of(2025, 4, 2), Scenario.empty());
            assertEquals(0.0, notionalAfterMaturity);
        }
    }
}
