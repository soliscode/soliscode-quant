/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;

import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

/// The floating-rate notes that the tests make, on a notional of 100, and the paths they read.
public final class Floaters {

    /// The symbol of the notes' index.
    public static final Symbol<RatePath> INDEX = Symbol.of("INDEX", RatePath.class);
    /// Simple interest on Actual/360.
    public static final InterestRateBasis ACT_360 = simple(DayCounts.ACTUAL_360);
    /// Compounded over business days with no lookback, shift or lockout, on weekends alone.
    public static final OvernightObservation COMPOUNDED = OvernightObservation.compounded(Calendars.WEEKENDS_ONLY);
    /// The Treasury's floating-rate note: simple, by calendar day, with a lockout of two business days.
    public static final OvernightObservation TREASURY = new OvernightObservation(Averaging.SIMPLE,
            AccrualDays.CALENDAR_DAYS, 0, 0, 2, true, Calendars.US_FEDERAL_RESERVE);

    private Floaters() {
    }

    /// Returns simple interest on a day count.
    public static InterestRateBasis simple(final DayCount dayCount) {
        return new InterestRateBasis(dayCount, CompoundingMethod.SIMPLE, Frequency.QUARTERLY);
    }

    /// Returns the rates written as "2021-09-15 -0.033", in percent.
    public static DoubleDateSeries percents(final String rates) {
        final DoubleDateSeries.Builder series = DoubleDateSeries.builder();
        for (final String rate : rates.strip().split("\\s*,\\s*")) {
            final String[] parts = rate.split(" ");
            series.add(LocalDate.parse(parts[0]), Double.parseDouble(parts[1]) / 100.0);
        }
        return series.build();
    }

    /// Returns a curve of continuously compounded zero rates on Actual/365, straight from one at once to one in ten
    /// years.
    public static ZeroRateCurve curve(final LocalDate date, final double first, final double last) {
        return new ZeroRateCurve.Builder().setBaseDate(date).setBasis(new InterestRateBasis(
                        DayCounts.ACTUAL_365_FIXED, CompoundingMethod.CONTINUOUS, Frequency.ANNUAL))
                .addPoint(0.0, first).addPoint(10.0, last).build();
    }

    /// Returns the one coupon from a date to another, not adjusted.
    public static InterestPayment coupon(final LocalDate start, final LocalDate end, final FloatingCouponTerms terms) {
        final ScheduleTerms schedule = ScheduleTerms.builder().setPeriod(Period.ofYears(1))
                .setRoll(RollConventions.NONE).setCalendar(Calendars.WEEKENDS_ONLY)
                .setCouponAdjustment(DateAdjustments.FOLLOWING).build();
        return (InterestPayment) TestLegs.interest(CashflowGenerator.generate(TestLegs.leg(start, end, terms,
                schedule))).getFirst();
    }

    /// Returns a quarterly note's leg, its dates counted from the maturity on month ends where that is one, paid the
    /// next business day.
    public static Leg leg(final LocalDate start, final LocalDate maturity, final CouponTerms coupon,
            final Calendar calendar) {
        return TestLegs.leg(start, maturity, coupon, TestLegs.months(3).setRoll(RollConventions.END_OF_MONTH)
                .setCalendar(calendar).build());
    }

    /// Returns a quarterly leg that floats, read once in advance, and then pays a fixed rate on 30/360 from a coupon
    /// date.
    public static Leg floatingThenFixed(final LocalDate start, final LocalDate change, final LocalDate maturity,
            final double rate) {
        final FloatingCouponTerms floating = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360,
                new TermRateObservation(0, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE));
        return TestLegs.leg(start, maturity)
                .addCoupons(new CouponSegment(start, floating, TestLegs.months(3).build()))
                .addCoupons(new CouponSegment(change, TestLegs.fixed(rate).build(), TestLegs.months(3).build()))
                .build();
    }

    /// Returns a note quoted on its discount margin, in the US Treasury market.
    public static Bond note(final Leg leg) {
        return note(leg, Markets.US_TREASURY_BOND_MARKET);
    }

    /// Returns a note quoted on its discount margin.
    public static Bond note(final Leg leg, final BondMarket market) {
        return Bond.builder().setMarket(market).setLeg(leg).setQuotation(Quotations.discountMargin()).build();
    }

    /// Returns the Treasury's two-year note of the examples in 31 CFR 356 Appendix B, section IV: from 31 July 2012,
    /// floored at 0% each day on index plus spread.
    public static Bond treasuryNote(final double spread) {
        return note(leg(LocalDate.of(2012, 7, 31), LocalDate.of(2014, 7, 31), treasuryCoupon(spread),
                Calendars.US_FEDERAL_RESERVE));
    }

    /// Returns the coupon of a Treasury note.
    public static FloatingCouponTerms treasuryCoupon(final double spread) {
        return new FloatingCouponTerms(IndexedRate.of(INDEX, spread).withLimits(Optional.empty(), Optional.of(0.0),
                LimitLevel.RATE_DAILY), ACT_360, TREASURY);
    }

    /// Returns a scenario with the index's path.
    public static Scenario scenario(final RatePath path) {
        return Scenario.of(INDEX, path);
    }

    /// Returns a path that has rates on the dates of a series alone, and throws for another.
    public static RatePath fixings(final DoubleDateSeries rates) {
        return new ForwardRatePath(INDEX, curve(LocalDate.of(2100, 1, 1), 0.0, 0.0),
                Period.ofMonths(3), ACT_360, rates);
    }

    /// Returns the dates of a leg's coupons.
    public static List<LocalDate> couponDates(final Leg leg) {
        return TestLegs.paidOn(CashflowGenerator.generate(leg));
    }
}
