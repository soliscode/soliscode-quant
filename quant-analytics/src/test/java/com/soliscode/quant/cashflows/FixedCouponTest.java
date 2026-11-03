package com.soliscode.quant.cashflows;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Test for FixedCoupon")
public class FixedCouponTest {

    @Test
    @DisplayName("that the isPending method works")
    public void testIsPending() {
        FixedCoupon cashflow = new FixedCoupon(new FixedRate(0.05, InterestRateBases.DEFAULT),
            LocalDate.of(2023, 5, 15), LocalDate.of(2023, 11, 15));

        assertTrue(cashflow.isPending(LocalDate.of(2023, 11, 14)));
        assertTrue(cashflow.isPending(LocalDate.of(2023, 11, 15)));
        assertFalse(cashflow.isPending(LocalDate.of(2023, 11, 16)));

        assertTrue(cashflow.isPending(LocalDate.of(2023, 11, 14), true));
        assertTrue(cashflow.isPending(LocalDate.of(2023, 11, 15), true));
        assertFalse(cashflow.isPending(LocalDate.of(2023, 11, 16), true));

        assertTrue(cashflow.isPending(LocalDate.of(2023, 11, 14), false));
        assertFalse(cashflow.isPending(LocalDate.of(2023, 11, 15), false));
        assertFalse(cashflow.isPending(LocalDate.of(2023, 11, 16), false));
    }

    @Test
    @DisplayName("that the hasOccurred method works")
    public void testHasOccured() {
        FixedCoupon cashflow = new FixedCoupon(new FixedRate(0.05, InterestRateBases.DEFAULT),
            LocalDate.of(2023, 5, 15), LocalDate.of(2023, 11, 15));

        assertFalse(cashflow.hasOccurred(LocalDate.of(2023, 11, 14)));
        assertFalse(cashflow.hasOccurred(LocalDate.of(2023, 11, 15)));
        assertTrue(cashflow.hasOccurred(LocalDate.of(2023, 11, 16)));

        assertFalse(cashflow.hasOccurred(LocalDate.of(2023, 11, 14), true));
        assertTrue(cashflow.hasOccurred(LocalDate.of(2023, 11, 15), true));
        assertTrue(cashflow.hasOccurred(LocalDate.of(2023, 11, 16), true));

        assertFalse(cashflow.hasOccurred(LocalDate.of(2023, 11, 14), false));
        assertFalse(cashflow.hasOccurred(LocalDate.of(2023, 11, 15), false));
        assertTrue(cashflow.hasOccurred(LocalDate.of(2023, 11, 16), false));
    }
}
