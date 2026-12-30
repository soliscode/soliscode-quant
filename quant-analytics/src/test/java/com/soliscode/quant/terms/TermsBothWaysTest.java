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

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Terms give the cash flows that today's bond classes do, bit for bit (F-002 requirement R-56), so each comparison
/// here is exact. The bond classes' own tests hold their figures to published ones.
@DisplayName("Terms give the cash flows of today's bond classes")
class TermsBothWaysTest {

    private static void assertSame(final CashflowSchedule expected, final CashflowSchedule actual) {
        assertEquals(expected.size(), actual.size());
        assertEquals(expected.getOriginalNotional(), actual.getOriginalNotional());
        for (int i = 0; i < expected.size(); i++) {
            final Cashflow bond = expected.get(i);
            final Cashflow terms = actual.get(i);
            assertEquals(bond.getDate(), terms.getDate(), "cash flow " + i);
            assertEquals(bond.getScheduledDate(), terms.getScheduledDate(), "cash flow " + i);
            assertEquals(bond.isPrincipal(), terms.isPrincipal(), "cash flow " + i);
            assertEquals(bond.getCashAmount(Scenario.empty(), 100.0), terms.getCashAmount(Scenario.empty(), 100.0),
                    "cash flow " + i);
        }
    }

    /// From 1 January 2020 to 1 January 2050 is 30 years of 365 days and the 8 leap days of 2020 to 2048: 10,958
    /// periods.
    @Test
    @DisplayName("a 30-year bond with a coupon every day")
    void dailyBond() {
        final LocalDate issue = LocalDate.of(2020, 1, 1);
        final LocalDate maturity = LocalDate.of(2050, 1, 1);
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.PERIODIC,
                Frequency.DAILY);
        final FixedCouponBond bond = FixedCouponBond.builder().setMarket(Markets.DEFAULT_BOND_MARKET)
                .setFirstSettleDate(issue).setMaturityDate(maturity).setAnnualRate(0.05).setCouponRateBasis(basis)
                .setDateAdjustment(DateAdjustments.NONE).setRollConvention(RollConventions.NONE).build();

        final LegCashflows terms = CashflowGenerator.generate(TestLegs.leg(issue, maturity,
                FixedCouponTerms.builder().setRate(0.05).setBasis(basis).build(),
                TestLegs.months(1).setPeriod(Period.ofDays(1)).setCouponAdjustment(DateAdjustments.NONE).build()));

        assertEquals(10_958, terms.couponPeriods().size());
        assertEquals(10_959, terms.regularDates().size());
        assertSame(bond.getCashflows(), terms.schedule());
    }

    /// A short first period, month-end dates and weekends, with interest by Actual/360.
    @Test
    @DisplayName("a semiannual bond with a short first period, settled on every day of a year")
    void semiannualBond() {
        final LocalDate issue = LocalDate.of(2025, 1, 10);
        final LocalDate maturity = LocalDate.of(2030, 2, 28);
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.ACTUAL_360, CompoundingMethod.PERIODIC,
                Frequency.SEMIANNUAL);
        final FixedCouponBond bond = FixedCouponBond.builder().setMarket(Markets.DEFAULT_BOND_MARKET)
                .setHolidayCalendar(Calendars.WEEKENDS_ONLY).setFirstSettleDate(issue).setMaturityDate(maturity)
                .setAnnualRate(0.0425).setCouponRateBasis(basis).setCouponDayCount(DayCounts.ACTUAL_360)
                .setDateAdjustment(DateAdjustments.FOLLOWING)
                .setRollConvention(RollConventions.END_OF_MONTH).build();

        final LegCashflows terms = CashflowGenerator.generate(TestLegs.leg(issue, maturity,
                TestLegs.fixed(0.0425).setBasis(basis).setAccrualDayCount(DayCounts.ACTUAL_360).build(),
                TestLegs.months(6).setRoll(RollConventions.END_OF_MONTH).build()));

        assertSame(bond.getCashflows(), terms.schedule());
        for (LocalDate settle = issue; settle.isBefore(issue.plusYears(1)); settle = settle.plusDays(1)) {
            assertEquals(bond.accruedInterest(settle, Scenario.empty()),
                    terms.accruedInterest(settle, Scenario.empty()), "settled on " + settle);
        }
    }

    /// 15 November 2025 is a Saturday.
    @Test
    @DisplayName("a bond that pays its interest at maturity, simple and compounded")
    void interestAtMaturityBond() {
        final LocalDate issue = LocalDate.of(2024, 1, 15);
        final LocalDate maturity = LocalDate.of(2025, 11, 15);
        for (final InterestRateBasis basis : List.of(
                new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.SIMPLE, Frequency.ANNUAL),
                new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL))) {
            final InterestAtMaturityBond bond = InterestAtMaturityBond.newBuilder()
                    .setMarket(Markets.DEFAULT_BOND_MARKET).setHolidayCalendar(Calendars.WEEKENDS_ONLY)
                    .setFirstSettleDate(issue).setMaturityDate(maturity).setAnnualRate(0.05)
                    .setAccrualRateBasis(basis).setDateAdjustment(DateAdjustments.FOLLOWING).setOfferingYield(0.05)
                    .build();

            final LegCashflows terms = CashflowGenerator.generate(TestLegs.leg(issue, maturity,
                    new InterestAtMaturityTerms(0.05, basis), TestLegs.months(12).build()));

            assertSame(bond.getCashflows(), terms.schedule());
        }
    }
}
