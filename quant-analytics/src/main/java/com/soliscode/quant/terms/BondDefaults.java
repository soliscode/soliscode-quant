/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.YieldBasisRule;
import com.soliscode.quant.market.ZeroCouponConvention;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

/// How a bond accrues and what its yield is measured by, where a caller has not said: the table of F-002 design section
/// 2.5, whose rules are F-006's.
final class BondDefaults {

    /// The roll day of a schedule whose regular dates are the last of the month.
    private static final int MONTH_END_ROLL_DAY = 31;

    private static final int MONTHS_IN_YEAR = 12;

    private static final String YIELD_BASIS_REQUIRED = "yieldBasis is required: ";

    private BondDefaults() {
    }

    /// The rules of a coupon paid each period in a market.
    ///
    /// @param amountRule      how the amount of a period is found.
    /// @param accrualDayCount the day count of the accrued interest, or empty for the coupon's own accrual.
    /// @param periodDayCount  the day count that measures time in coupon periods, where the market's yields do.
    record Periodic(FixedCoupon.AmountRule amountRule, Optional<DayCount> accrualDayCount,
            Optional<DayCount> periodDayCount) {

        /// The basis of the bond's yield: on coupon periods, or else the market's own.
        InterestRateBasis yieldBasis(final BondMarket market, final Frequency frequency) {
            return periodDayCount
                    .map(dayCount -> couponPeriodBasis(dayCount, market.getDefaultYieldBasis().getCompounding(),
                            frequency, market.getMarketConvention()))
                    .orElseGet(market::getDefaultYieldBasis);
        }
    }

    /// Returns the rules of a coupon paid on a schedule.
    static Periodic periodic(final BondMarket market, final PeriodicSchedule schedule, final DayCount couponDayCount,
            final boolean couponDayCountGiven) {
        final MarketConvention convention = market.getMarketConvention();
        final boolean wholeMonths = inWholeMonths(schedule.getPeriod());
        final boolean couponPeriods = wholeMonths
                && convention.getDiscountTime() == MarketConvention.DiscountTime.COUPON_PERIODS;
        final boolean periodFraction = wholeMonths
                && convention.getAccrual() == MarketConvention.Accrual.COUPON_PERIOD_FRACTION;
        final Optional<DayCount> periodDayCount = couponPeriods || periodFraction
                ? Optional.of(couponPeriodDayCount(schedule, couponDayCount, convention, couponDayCountGiven))
                : Optional.empty();
        final Optional<DayCount> accrualDayCount = couponDayCountGiven ? Optional.of(couponDayCount)
                : switch (convention.getAccrual()) {
                    case COUPON_DAY_COUNT -> couponPeriods ? Optional.of(couponDayCount) : Optional.empty();
                    case COUPON_PERIOD_FRACTION -> periodDayCount;
                    case ACCRUAL_DAY_COUNT -> convention.getAccrualDayCount();
                };
        return new Periodic(couponPeriods && !couponDayCountGiven
                ? FixedCoupon.AmountRule.COUPON_PERIODS : FixedCoupon.AmountRule.DAY_COUNT, accrualDayCount,
                periodDayCount.filter(dayCount -> couponPeriods));
    }

    /// Returns the yield basis of a leg that is given whole, or that has no periodic coupon.
    ///
    /// @throws IncompleteBuilderException naming `yieldBasis` if the leg does not say which it would be.
    static InterestRateBasis yieldBasis(final BondMarket market, final Leg leg) {
        final CouponSegment first = leg.coupons().getFirst();
        if (!agree(leg.coupons())) {
            throw new IncompleteBuilderException(YIELD_BASIS_REQUIRED + "the coupon segments that start on "
                    + leg.coupons().stream().map(CouponSegment::startDate).toList()
                    + " differ in their periods, roll conventions or day counts");
        }
        return switch (first.coupon().timing()) {
            case PERIODIC -> periodicBasis(market, leg);
            case AT_MATURITY -> atMaturityBasis(market, leg.startDate(),
                    first.coupon().rateBasis().orElseGet(market::getDefaultCouponRateBasis));
            case NONE -> zeroBasis(market, leg.startDate(), maturity(leg));
        };
    }

    /// The dates of a zero's quasi-coupon periods, from the last on or before the start to the first on or after the
    /// maturity, where the market measures a zero's time in periods.
    static List<LocalDate> quasiCouponDates(final BondMarket market, final LocalDate start,
            final LocalDate maturity) {
        return quasiPeriods(market, start, maturity)
                .map(periods -> quasiCouponDates(periods, start, maturity)).orElse(List.of());
    }

    private static boolean agree(final List<CouponSegment> segments) {
        final CouponSegment first = segments.getFirst();
        return segments.size() == 1 || segments.stream().allMatch(segment ->
                segment.coupon().timing() == CouponTiming.PERIODIC
                && sameLength(segment.schedule().period(), first.schedule().period())
                && segment.schedule().roll().equals(first.schedule().roll())
                && dayCount(segment).equals(dayCount(first)));
    }

    private static Optional<DayCount> dayCount(final CouponSegment segment) {
        return segment.coupon().rateBasis().map(InterestRateBasis::getDayCount);
    }

    private static LocalDate maturity(final Leg leg) {
        if (leg.maturity() instanceof Maturity.Dated dated) {
            return dated.date();
        }
        throw new IncompleteBuilderException(YIELD_BASIS_REQUIRED + "the market's needs a maturity, and the leg is "
                + "perpetual");
    }

    private static InterestRateBasis periodicBasis(final BondMarket market, final Leg leg) {
        final ScheduleTerms terms = leg.coupons().getFirst().schedule();
        if (market.getMarketConvention().getDiscountTime() != MarketConvention.DiscountTime.COUPON_PERIODS
                || !inWholeMonths(terms.period())) {
            return market.getDefaultYieldBasis();
        }
        final Optional<DayCount> own = dayCount(leg.coupons().getFirst());
        return periodic(market, wholeSchedule(leg),
                own.orElseGet(() -> market.getDefaultCouponRateBasis().getDayCount()),
                own.isPresent()).yieldBasis(market, frequency(terms.period()));
    }

    /// The one schedule of a leg's coupons, from the first segment's terms and the last regular date of the last.
    ///
    /// @throws IncompleteBuilderException naming `yieldBasis` if the segments' coupons are not on one grid of dates,
    ///         since their stubs or regular dates differ. Where they are, how long the last period is does not matter:
    ///         the yield's day count reads the grid alone.
    private static PeriodicSchedule wholeSchedule(final Leg leg) {
        if (leg.maturity() instanceof Maturity.Dated dated) {
            return wholeSchedule(leg.startDate(), leg.coupons(), dated.date());
        }
        final PerpetualDates dates = PerpetualDates.of(leg.startDate(), leg.coupons(), List.of());
        return wholeSchedule(leg.startDate(), dates.segments(), dates.horizon());
    }

    private static PeriodicSchedule wholeSchedule(final LocalDate startDate, final List<CouponSegment> segments,
            final LocalDate maturity) {
        final ScheduleTerms first = segments.getFirst().schedule();
        if (segments.size() == 1) {
            return first.schedule(startDate, maturity);
        }
        final PeriodicSchedule schedule;
        try {
            schedule = first.toBuilder().setLastRegularDate(segments.getLast().schedule().lastRegularDate()).build()
                    .schedule(startDate, maturity);
        } catch (final IllegalArgumentException e) {
            throw new IncompleteBuilderException(notOneGrid(segments) + ": " + e.getMessage());
        }
        if (!schedule.getDates().equals(couponDates(segments, maturity))
                && !segments.stream().allMatch(segment -> sameGrid(schedule,
                        segment.schedule().schedule(segment.startDate(), maturity)))) {
            throw new IncompleteBuilderException(notOneGrid(segments));
        }
        return schedule;
    }

    /// Whether two schedules of one period count their coupon dates on the same days of the same months.
    private static boolean sameGrid(final PeriodicSchedule first, final PeriodicSchedule second) {
        final CouponPeriodDayCount one = grid(first);
        final CouponPeriodDayCount other = grid(second);
        final long apart = one.getAnchor().getLong(ChronoField.PROLEPTIC_MONTH)
                - other.getAnchor().getLong(ChronoField.PROLEPTIC_MONTH);
        return one.getRollDay() == other.getRollDay() && apart % one.getMonths() == 0;
    }

    /// The grid of a schedule's coupon dates. The day count it is given is not read.
    private static CouponPeriodDayCount grid(final PeriodicSchedule schedule) {
        return schedule.couponPeriodDayCount(DayCounts.ACTUAL_365_FIXED, CouponPeriodDayCount.PeriodLength.COUNTED);
    }

    private static String notOneGrid(final List<CouponSegment> segments) {
        return YIELD_BASIS_REQUIRED + "the coupon segments that start on "
                + segments.stream().map(CouponSegment::startDate).toList()
                + " are not on one grid of coupon dates, by their stub conventions and regular dates";
    }

    /// The unadjusted ends of the coupon periods, each segment's from its own schedule up to the start of the next.
    private static List<LocalDate> couponDates(final List<CouponSegment> segments, final LocalDate maturity) {
        final List<LocalDate> dates = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            final LocalDate end = i + 1 < segments.size() ? segments.get(i + 1).startDate() : maturity;
            segments.get(i).schedule().schedule(segments.get(i).startDate(), maturity).getDates().stream()
                    .filter(date -> !date.isAfter(end)).forEach(dates::add);
        }
        return dates;
    }

    private static Frequency frequency(final Period period) {
        for (final Frequency frequency : Frequency.values()) {
            if (sameLength(frequency.getPeriod(), period)) {
                return frequency;
            }
        }
        throw new IncompleteBuilderException(YIELD_BASIS_REQUIRED + "no frequency has the coupons' period of "
                + period);
    }

    private static boolean sameLength(final Period first, final Period second) {
        return first.toTotalMonths() == second.toTotalMonths()
                && first.get(ChronoUnit.DAYS) == second.get(ChronoUnit.DAYS);
    }

    private static boolean inWholeMonths(final Period period) {
        final long months = period.toTotalMonths();
        return months >= 1 && months <= MONTHS_IN_YEAR && period.get(ChronoUnit.DAYS) == 0;
    }

    /// The day count that measures time in the schedule's coupon periods. On month ends the market may count days
    /// another way, unless the coupon's day count was given.
    private static CouponPeriodDayCount couponPeriodDayCount(final PeriodicSchedule schedule,
            final DayCount couponDayCount, final MarketConvention convention, final boolean couponDayCountGiven) {
        final CouponPeriodDayCount periods = schedule.couponPeriodDayCount(couponDayCount,
                convention.getPeriodLength(), convention.getShortFirstPeriod());
        if (couponDayCountGiven || periods.getRollDay() != MONTH_END_ROLL_DAY) {
            return periods;
        }
        return convention.getMonthEndDayCount()
                .map(monthEnd -> schedule.couponPeriodDayCount(monthEnd, convention.getPeriodLength(),
                        convention.getShortFirstPeriod()))
                .orElse(periods);
    }

    private static InterestRateBasis couponPeriodBasis(final DayCount dayCount, final Compounding compounding,
            final Frequency frequency, final MarketConvention convention) {
        final boolean ownFinalPeriod = convention.getFinalPeriodCompounding().isPresent()
                || convention.getFinalPeriodDayCount().isPresent();
        final @Nullable InterestRateBasis finalPeriod = ownFinalPeriod
                ? new InterestRateBasis(convention.getFinalPeriodDayCount().orElse(dayCount),
                        convention.getFinalPeriodCompounding().orElse(compounding), frequency)
                : null;
        return new InterestRateBasis(dayCount, compounding, frequency, finalPeriod);
    }

    private static InterestRateBasis atMaturityBasis(final BondMarket market, final LocalDate start,
            final InterestRateBasis accrual) {
        return market.getMarketConvention().getInterestAtMaturityBasis()
                .map(rule -> rule.basisFor(start, accrual.getDayCount(), accrual.getFrequency()))
                .orElseGet(market::getDefaultYieldBasis);
    }

    private static InterestRateBasis zeroBasis(final BondMarket market, final LocalDate start,
            final LocalDate maturity) {
        final ZeroCouponConvention zero = market.getMarketConvention().getZeroCouponConvention();
        final Frequency frequency = zero.getFrequency();
        final Optional<YieldBasisRule> shortTermBasis = zero.getShortTermLimit()
                .filter(limit -> !maturity.isAfter(start.plus(limit)))
                .flatMap(limit -> zero.getShortTermBasis());
        if (shortTermBasis.isPresent()) {
            return shortTermBasis.get().basisFor(start, zeroDayCount(market), frequency);
        }
        final Compounding compounding = zero.getCompounding()
                .orElseGet(() -> market.getDefaultYieldBasis().getCompounding());
        return quasiPeriods(market, start, maturity)
                .map(periods -> new InterestRateBasis(periods, compounding, frequency,
                        zero.getFinalPeriodCompounding()
                                .map(last -> new InterestRateBasis(periods, last, frequency)).orElse(null)))
                .orElseGet(market::getDefaultYieldBasis);
    }

    private static DayCount zeroDayCount(final BondMarket market) {
        return market.getMarketConvention().getZeroCouponConvention().getPeriodDayCount()
                .orElseGet(() -> market.getDefaultCouponRateBasis().getDayCount());
    }

    private static Optional<CouponPeriodDayCount> quasiPeriods(final BondMarket market, final LocalDate start,
            final LocalDate maturity) {
        final MarketConvention convention = market.getMarketConvention();
        final ZeroCouponConvention zero = convention.getZeroCouponConvention();
        if (zero.getDiscountTime() != MarketConvention.DiscountTime.COUPON_PERIODS) {
            return Optional.empty();
        }
        return Optional.of(PeriodicSchedule.builder().setEffectiveDate(start).setTerminationDate(maturity)
                .setPeriod(zero.getFrequency()).setRollConvention(market.getDefaultRollConvention()).build()
                .couponPeriodDayCount(zeroDayCount(market), convention.getPeriodLength()));
    }

    private static List<LocalDate> quasiCouponDates(final CouponPeriodDayCount periods, final LocalDate start,
            final LocalDate maturity) {
        long first = 0;
        while (periods.couponDate(first).isAfter(start)) {
            first--;
        }
        final List<LocalDate> dates = new ArrayList<>();
        long next = first;
        while (periods.couponDate(next).isBefore(maturity)) {
            dates.add(periods.couponDate(next));
            next++;
        }
        dates.add(periods.couponDate(next));
        return List.copyOf(dates);
    }
}
