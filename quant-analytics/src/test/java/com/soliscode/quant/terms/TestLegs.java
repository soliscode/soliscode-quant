/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.Currency;
import java.util.List;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

/// The legs that the tests of the terms start from, on a notional of 100.
final class TestLegs {

    static final Currency USD = Currency.getInstance("USD");

    static final InterestRateBasis THIRTY_360 = basis(DayCounts.THIRTY_360_ISDA);
    static final InterestRateBasis ACT_360 = basis(DayCounts.ACTUAL_360);

    private TestLegs() {
    }

    /// Simple interest, so that a period pays the rate times its fraction of a year whatever its length.
    static InterestRateBasis basis(final DayCount dayCount) {
        return new InterestRateBasis(dayCount, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);
    }

    /// A schedule of whole months, paid on the next weekday after a weekend, with a short first period if any.
    static ScheduleTerms.Builder months(final int months) {
        return ScheduleTerms.builder().setPeriod(Period.ofMonths(months)).setRoll(RollConventions.NONE)
                .setCalendar(Calendars.WEEKENDS_ONLY).setCouponAdjustment(DateAdjustments.FOLLOWING);
    }

    static FixedCouponTerms.Builder fixed(final double rate) {
        return FixedCouponTerms.builder().setRate(rate).setBasis(THIRTY_360);
    }

    /// A leg repaid at par, with the coupons left to set.
    static Leg.Builder leg(final LocalDate start, final LocalDate maturity) {
        return Leg.builder().setSide(Side.RECEIVE).setCurrency(USD).setNotional(100.0).setStartDate(start)
                .setMaturityDate(maturity).setPrincipal(BulletPrincipal.AT_PAR);
    }

    /// A leg of one segment, repaid at par.
    static Leg leg(final LocalDate start, final LocalDate maturity, final CouponTerms coupon,
            final ScheduleTerms schedule) {
        return leg(start, maturity).addCoupons(new CouponSegment(start, coupon, schedule)).build();
    }

    static List<Cashflow> interest(final LegCashflows cashflows) {
        return cashflows.schedule().stream().filter(Cashflow::isInterest).toList();
    }

    static Cashflow principal(final LegCashflows cashflows) {
        return cashflows.schedule().stream().filter(Cashflow::isPrincipal).findFirst().orElseThrow();
    }

    /// The amounts of the interest on a notional of 100.
    static double[] amounts(final LegCashflows cashflows) {
        return interest(cashflows).stream().mapToDouble(cf -> cf.getCashAmount(Scenario.empty(), 100.0)).toArray();
    }

    static List<LocalDate> paidOn(final LegCashflows cashflows) {
        return interest(cashflows).stream().map(Cashflow::getDate).toList();
    }
}
