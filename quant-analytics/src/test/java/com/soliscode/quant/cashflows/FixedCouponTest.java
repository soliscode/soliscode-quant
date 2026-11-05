package com.soliscode.quant.cashflows;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    @DisplayName("a Treasury coupon accrues by days over the days of its period")
    public void testTreasuryAccrual() {
        // 31 CFR Part 356, Appendix B, Section I.D.2: the semiannual coupon times the days accrued over the days in
        // the full half-year. 2003-11-01 to 2004-02-01 is 92 of the 182 days to 2004-05-01.
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(0.05, InterestRateBases.US_TREASURY_BOND),
            new SchedulePeriod(LocalDate.of(2003, 11, 1), LocalDate.of(2004, 5, 1), LocalDate.of(2003, 11, 1),
                LocalDate.of(2004, 5, 1), PeriodLength.REGULAR));
        assertEquals(2.5, coupon.getCashAmount(100.0), 1e-12);
        assertEquals(2.5 * 92 / 182, coupon.accruedInterest(LocalDate.of(2004, 2, 1), 100.0), 1e-12);
        assertEquals(0.0, coupon.accruedInterest(LocalDate.of(2003, 11, 1), 100.0), 1e-12);
    }

    @Test
    @DisplayName("an Actual/365L coupon accrues to settlement on its coupon date's denominator")
    public void testActual365LAccrual() {
        // ICMA Rule 251.1(i): the days in the calendar year of the coupon payment. The coupon is paid 2024-04-15, so
        // accrual to 2023-12-15 is 61 / 366 of a year and 61 of the coupon's 183 days.
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.ACTUAL_365_L, CompoundingMethod.PERIODIC,
            Frequency.SEMIANNUAL);
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(0.05, basis),
            new SchedulePeriod(LocalDate.of(2023, 10, 15), LocalDate.of(2024, 4, 15), LocalDate.of(2023, 10, 15),
                LocalDate.of(2024, 4, 15), PeriodLength.REGULAR));
        final double share = coupon.accruedInterest(LocalDate.of(2023, 12, 15), 100.0) / coupon.getCashAmount(100.0);
        assertEquals(61.0 / 183, share, 1e-12);
        // A long final stub paid 2024-03-15 against the regular period to 2023-12-15: 274 / 366, the payment year.
        final FixedCoupon stub = new FixedCoupon(new FixedRate(0.05, basis),
            new SchedulePeriod(LocalDate.of(2023, 6, 15), LocalDate.of(2024, 3, 15), LocalDate.of(2023, 6, 15),
                LocalDate.of(2023, 12, 15), PeriodLength.LONG));
        assertEquals(100.0 * 0.05 * 274 / 366, stub.getCashAmount(100.0), 1e-12);
    }

    @Test
    @DisplayName("a long first coupon accrues across its two quasi-coupon periods, ICMA Rule 251.3")
    public void testLongFirstCouponAccrual() {
        // ISDA, EMU and Market Conventions (1998), the long first period: 2002-08-15 to 2003-07-15, semiannual,
        // regular period 2003-01-15 to 2003-07-15. The period's year fraction is 153 / (184 * 2) + 181 / (181 * 2);
        // by 2002-10-15, 61 of the 184 days of the first quasi-period have accrued: 61 / (184 * 2).
        final FixedCoupon coupon = new FixedCoupon(new FixedRate(0.05, InterestRateBases.US_TREASURY_BOND),
            new SchedulePeriod(LocalDate.of(2002, 8, 15), LocalDate.of(2003, 7, 15), LocalDate.of(2003, 1, 15),
                LocalDate.of(2003, 7, 15), PeriodLength.LONG));
        final double period = 153.0 / (184 * 2) + 181.0 / (181 * 2);
        final double share = coupon.accruedInterest(LocalDate.of(2002, 10, 15), 100.0) / coupon.getCashAmount(100.0);
        assertEquals(61.0 / (184 * 2) / period, share, 1e-12);
        // In the second quasi-period, 2003-04-15 is 90 of its 181 days on from 2003-01-15.
        final double later = coupon.accruedInterest(LocalDate.of(2003, 4, 15), 100.0) / coupon.getCashAmount(100.0);
        assertEquals((153.0 / (184 * 2) + 90.0 / (181 * 2)) / period, later, 1e-12);
        // ICMA Rule 251.1: the coupon is the annual rate times the fraction, with no compounding inside the period.
        assertEquals(100.0 * 0.05 * period, coupon.getCashAmount(100.0), 1e-12);
        assertEquals(100.0 * 0.05 * 61.0 / (184 * 2), coupon.accruedInterest(LocalDate.of(2002, 10, 15), 100.0),
            1e-12);
    }
}
