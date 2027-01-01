/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.Currency;

import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.SwapMarket;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.BulletPrincipal;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.CouponTerms;
import com.soliscode.quant.terms.FixedCouponTerms;
import com.soliscode.quant.terms.FixingTime;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.IndexedRate;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.NotionalOnly;
import com.soliscode.quant.terms.ScheduleTerms;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.SwapTerms;
import com.soliscode.quant.terms.TermRateObservation;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

/// The swaps that the tests make, on a notional of 100 with no day adjusted, and the discount factors their figures
/// are worked from.
public final class Swaps {

    /// A dollar market with every day a business day.
    public static final SwapMarket MARKET = new SwapMarket("T-0099 Swaps", Currency.getInstance("USD"), Calendars.NONE,
            0);
    /// The start of most swaps, a year and two years of 365 days before the ends of their periods.
    public static final LocalDate START = LocalDate.of(2026, 1, 1);

    private Swaps() {
    }

    /// The discount factor of [Floaters#curve(LocalDate, double, double)], worked outside the library.
    public static double factor(final LocalDate from, final double first, final double last, final LocalDate date) {
        final double years = ChronoUnit.DAYS.between(from, date) / 365.0;
        return Math.exp(-(first + (last - first) * years / 10.0) * years);
    }

    /// Returns a curve with the discount factors given after one, two... years of 365 days.
    public static ZeroRateCurve curveThrough(final LocalDate from, final double... factors) {
        final ZeroRateCurve.Builder curve = new ZeroRateCurve.Builder().setBaseDate(from).setBasis(
                new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.CONTINUOUS, Frequency.ANNUAL))
                .addPoint(0.0, -Math.log(factors[0]));
        for (int i = 0; i < factors.length; i++) {
            curve.addPoint(i + 1.0, -Math.log(factors[i]) / (i + 1.0));
        }
        return curve.addPoint(50.0, -Math.log(factors[factors.length - 1]) / factors.length).build();
    }

    /// Returns a scenario with the market's discount curve and the path of [Floaters#INDEX].
    public static Scenario scenario(final Market market, final ZeroRateCurve curve, final RatePath index) {
        return Floaters.scenario(index).overrideFactor(market.getDiscountCurveSymbol(), curve);
    }

    /// Returns a path of a term rate on Actual/360, with no fixings.
    public static ForwardRatePath path(final Symbol<RatePath> index, final ZeroRateCurve curve, final Period tenor) {
        return new ForwardRatePath(index, curve, tenor, Floaters.ACT_360, DoubleDateSeries.builder().build());
    }

    /// Returns a path of one rate.
    public static RatePath constant(final double rate) {
        return new ConstantRatePath(rate, Floaters.ACT_360, 0.25);
    }

    /// Returns a schedule with every date as it falls.
    public static ScheduleTerms.Builder every(final Period period) {
        return ScheduleTerms.builder().setPeriod(period).setRoll(RollConventions.NONE).setCalendar(Calendars.NONE)
                .setCouponAdjustment(DateAdjustments.NONE);
    }

    /// Returns a fixed coupon.
    public static FixedCouponTerms fixed(final double rate, final DayCount dayCount, final Compounding method) {
        return FixedCouponTerms.builder().setRate(rate).setBasis(new InterestRateBasis(dayCount, method,
                Frequency.ANNUAL)).build();
    }

    /// Returns a fixed coupon of simple interest on 30/360.
    public static FixedCouponTerms fixed(final double rate) {
        return fixed(rate, DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE);
    }

    /// Returns a coupon on a term rate read at the start of its period, on Actual/360.
    public static FloatingCouponTerms floating(final Symbol<RatePath> index, final double spread) {
        return floating(IndexedRate.of(index, spread));
    }

    /// Returns a coupon on a term rate read at the start of its period, on Actual/360.
    public static FloatingCouponTerms floating(final IndexedRate rate) {
        return new FloatingCouponTerms(rate, Floaters.ACT_360, new TermRateObservation(0, Calendars.NONE,
                FixingTime.IN_ADVANCE));
    }

    /// Returns a leg that does not repay its notional.
    public static Leg leg(final Side side, final LocalDate start, final LocalDate maturity, final CouponTerms coupon,
            final ScheduleTerms.Builder schedule) {
        return Leg.builder().setSide(side).setCurrency(MARKET.getCurrency()).setNotional(100.0).setStartDate(start)
                .setMaturityDate(maturity).addCoupons(new CouponSegment(start, coupon, schedule.build()))
                .setPrincipal(new NotionalOnly()).build();
    }

    /// Returns a leg paid a year after [#START].
    public static Leg oneYear(final Side side, final CouponTerms coupon) {
        return leg(side, START, START.plusYears(1), coupon, every(Period.ofYears(1)));
    }

    /// Returns a quarterly leg that pays the index and is repaid at par, and so is worth 100 at its start where one
    /// curve projects and discounts it.
    public static Leg worthPar(final Side side, final LocalDate start, final LocalDate maturity) {
        return leg(side, start, maturity, floating(Floaters.INDEX, 0.0), every(Period.ofMonths(3))).toBuilder()
                .setPrincipal(BulletPrincipal.AT_PAR).build();
    }

    /// Returns the swap of legs in [#MARKET].
    public static Swap swap(final Leg... legs) {
        return Swap.of(SwapTerms.of(MARKET, legs));
    }
}
