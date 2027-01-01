/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.rate.BenchmarkRates;
import com.soliscode.quant.rate.CompoundedRates;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

/// An index observed on each day of a period, and compounded or averaged (F-002 requirements R-10): an overnight rate,
/// or a rate that is set at auctions.
///
/// With r the rate of a day, n the calendar days it applies for, B the year of the coupon's day count and d the days
/// of the period, the compounded rate is [Π(1 + r·n/B) − 1]·B/d (ISDA, *Documenting RFR derivatives using different
/// approaches*, 27 April 2021). A period that starts on a day that is not a business day starts with the rate of the
/// business day before, for the days to the next one, as ISDA and the Osaka Exchange (*TONA Conventions*) do.
///
/// **The lockout** is the number of business days at the period's end whose own rate is not used. They take the rate
/// of the business day before them, and 0 is none. Documents count it in two ways, so convert terms by the last day
/// whose rate is used:
/// - ISDA's s counts the day whose rate is held too, so `lockout` is s − 1, and its s of 1 is no lockout;
/// - the ARRC's rate cut-off two business days before the payment is a `lockout` of 1;
/// - a Treasury floating-rate note has a `lockout` of 2: an auction whose rate takes effect in the two business days
///   before a payment or a settlement is left out of it (31 CFR 356 Appendix B, I.C.3). It is `SIMPLE`, over
///   `CALENDAR_DAYS`, with `lockoutBeforeSettlement`, and its index dates each rate by the day after the auction.
///
/// With `CALENDAR_DAYS` the lockout still counts business days, and every calendar day from the first of them on takes
/// the rate in effect on the calendar day before it. So does the day after them, on which the next period starts: the
/// Treasury's published accruals (*FRN Daily Indexes*, Fiscal Data) change on the day after the payment. The first day
/// of every period thus takes the rate held before it, the first period's included, as in the regulation's example of
/// a reopening (App. B, IV.C, table 2).
///
/// **The lookback and the shift** are separate. With `BUSINESS_DAYS`, a lookback is counted from the business day whose
/// rate a day takes: a period that starts on a Saturday starts with Friday's rate, or with Thursday's at a lookback
/// of 1. A lookback alone takes an earlier rate with the day's own weight, and a
/// shift moves the weights with the rates. What ISDA and the ARRC call a five-day lookback with an observation shift
/// is an `observationShift` of 5 and a `lookback` of 0. The two together are this library's own combination: the rates
/// are then taken `lookback` business days before the shifted days, so 5 and 5 read them ten days back.
///
/// The delay from the end of a period to its payment is the schedule's payment lag, not a part of this.
///
/// @param averaging               whether the days' rates compound.
/// @param days                    which days have a rate.
/// @param lookback                the business days before each day that its rate is taken from; the day keeps its own
///                                weight.
/// @param observationShift        the business days by which the whole period is moved back, for its rates and their
///                                weights. A lookback beside it is counted from the shifted days.
/// @param lockout                 the business days at the period's end whose own rate is not used.
/// @param lockoutBeforeSettlement whether accrued interest leaves out that many business days before settlement too.
/// @param fixingCalendar          the calendar of the days that a rate is published for.
public record OvernightObservation(Averaging averaging, AccrualDays days, int lookback, int observationShift,
        int lockout, boolean lockoutBeforeSettlement, Calendar fixingCalendar) implements RateObservation {

    /// Checks the parts.
    ///
    /// @param averaging               whether the days' rates compound.
    /// @param days                    which days have a rate.
    /// @param lookback                the business days before each day that its rate is taken from.
    /// @param observationShift        the business days by which the whole period is moved back.
    /// @param lockout                 the business days at the period's end whose own rate is not used.
    /// @param lockoutBeforeSettlement whether accrued interest leaves out that many before settlement too.
    /// @param fixingCalendar          the calendar of the days that a rate is published for.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming the number of days that is negative.
    public OvernightObservation {
        Objects.requireNonNull(averaging, "averaging");
        Objects.requireNonNull(days, "days");
        Objects.requireNonNull(fixingCalendar, "fixingCalendar");
        requireNotNegative("lookback", lookback);
        requireNotNegative("observationShift", observationShift);
        requireNotNegative("lockout", lockout);
    }

    /// Returns the observation of an overnight rate compounded in arrears over its business days, with no lookback,
    /// shift or lockout.
    ///
    /// @param fixingCalendar the calendar of the days that a rate is published for.
    /// @return the observation.
    public static OvernightObservation compounded(final Calendar fixingCalendar) {
        return new OvernightObservation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 0, 0, 0, false,
                fixingCalendar);
    }

    @Override
    public double periodRate(final BenchmarkRates index, final IndexedRate rate, final InterestRateBasis basis,
            final CouponPeriod period) {
        final LocalDate end = shifted(period.accrual().getEndDate());
        return rate.rate(observed(index, rate, basis.getDayCount(), shifted(period.accrual().getStartDate()), end,
                firstLocked(end)));
    }

    /// Returns the rate over the days before settlement, by the rule of the whole period.
    ///
    /// @param index      the index's rate on each date.
    /// @param rate       the coupon's multiplier, spread and limits.
    /// @param basis      the coupon's basis, whose day count weights the days.
    /// @param period     the period.
    /// @param settleDate the settlement date.
    /// @return the rate.
    @Override
    public double accruedRate(final BenchmarkRates index, final IndexedRate rate, final InterestRateBasis basis,
            final CouponPeriod period, final LocalDate settleDate) {
        final LocalDate to = shifted(settleDate);
        final LocalDate ofPeriod = firstLocked(shifted(period.accrual().getEndDate()));
        final LocalDate ofSettlement = lockoutBeforeSettlement ? firstLocked(to) : LocalDate.MAX;
        return rate.rate(observed(index, rate, basis.getDayCount(), shifted(period.accrual().getStartDate()), to,
                ofPeriod.isBefore(ofSettlement) ? ofPeriod : ofSettlement));
    }

    /// Returns the date whose rate applies on the settlement date: moved by the shift and the lookback, or, where
    /// there is a lockout before settlement, the date whose rate that lockout holds.
    ///
    /// @param settleDate the settlement date.
    /// @return the date.
    @Override
    public LocalDate observedFor(final LocalDate settleDate) {
        final LocalDate day = shifted(settleDate);
        return observationDate(lockoutBeforeSettlement && lockout > 0 ? heldDay(firstLocked(day)) : day);
    }

    /// Returns the settlement date, or, where there is a lockout before settlement, the date whose rate it holds, so
    /// that a rate which takes effect inside it is left out.
    ///
    /// @param settleDate the settlement date.
    /// @return the date.
    @Override
    public LocalDate lastObserved(final LocalDate settleDate) {
        return lockoutBeforeSettlement && lockout > 0 ? observedFor(settleDate) : settleDate;
    }

    /// The rate of the days from one date to another, those from the first locked one on at the rate held.
    private double observed(final BenchmarkRates index, final IndexedRate rate, final DayCount dayCount,
            final LocalDate from, final LocalDate to, final LocalDate firstLocked) {
        final double years = dayCount.yearFraction(from, to);
        if (!from.isBefore(to) || years == 0.0) {
            // A shift can move both ends of a few days without a business day to one date, and a 30/360 day count can
            // give two dates no time between them: the rate is the first day's, held where a lockout holds it.
            return rate.limited(index.getAtDate(observationDate(rateDay(from, from, firstLocked))));
        }
        final CompoundedRates projected = projected(index, rate, dayCount);
        // The calendar is asked only where a path compounds up to it: it need not cover the years of calendar days.
        final LocalDate lastBusinessDay = projected == null ? to : fixingCalendar.previousBusinessDateIfHoliday(to);
        double factor = 1.0;
        double sum = 0.0;
        double weights = 0.0;
        LocalDate day = from;
        while (day.isBefore(to)) {
            if (projected != null && !day.isBefore(projected.projectedFrom()) && day.isBefore(lastBusinessDay)
                    && fixingCalendar.isBusinessDay(day)) {
                factor *= projected.compoundFactor(day, lastBusinessDay);
                day = lastBusinessDay;
                continue;
            }
            final LocalDate next = next(day, to);
            final double daily = rate.limited(index.getAtDate(observationDate(rateDay(day, from, firstLocked))));
            final double weight = dayCount.yearFraction(day, next);
            final double interest = daily * weight;
            if (averaging == Averaging.COMPOUNDED && !(1.0 + interest > 0.0)) {
                throw new IllegalArgumentException("rate: " + daily + " for " + day + ", from the index "
                        + rate.index().getKey() + ", takes the notional to nothing or beyond in a day");
            }
            factor *= 1.0 + interest;
            sum += interest;
            weights += weight;
            day = next;
        }
        // A 30/360 day count's days need not add up to its period. An average is over the days' own weights, and so is
        // a compounded rate with daily limits, so that a rate at its limit every day is at its limit over the period.
        if (averaging == Averaging.SIMPLE) {
            return sum / weights;
        }
        return (factor - 1.0) / (limitedDaily(rate) ? weights : years);
    }

    /// The day whose rate a day takes: its own, or the one that a lockout holds, at the period's end or before its
    /// start.
    private LocalDate rateDay(final LocalDate day, final LocalDate from, final LocalDate firstLocked) {
        if (lockout > 0 && days == AccrualDays.CALENDAR_DAYS && day.equals(from)) {
            // The lockout before the start is the earlier one, so it holds even where one before settlement begins.
            return heldDay(firstLocked(from));
        }
        return day.isBefore(firstLocked) ? day : heldDay(firstLocked);
    }

    /// The path that compounds many days at once, where this observation can use one.
    private @Nullable CompoundedRates projected(final BenchmarkRates index, final IndexedRate rate,
            final DayCount dayCount) {
        final boolean ownRates = averaging == Averaging.COMPOUNDED && days == AccrualDays.BUSINESS_DAYS
                && lockout == 0 && lookback == 0 && !limitedDaily(rate);
        return ownRates && index instanceof CompoundedRates path && path.dayCount().equals(dayCount)
                && path.fixingCalendar().equals(fixingCalendar) ? path : null;
    }

    private static boolean limitedDaily(final IndexedRate rate) {
        return rate.isLimited() && rate.limitLevel().isDaily();
    }

    /// The day after one that has a rate, at most the end.
    private LocalDate next(final LocalDate day, final LocalDate end) {
        final LocalDate next = days == AccrualDays.CALENDAR_DAYS ? day.plusDays(1)
                : fixingCalendar.plusBusinessDays(day, 1);
        return next.isAfter(end) ? end : next;
    }

    /// The first of the days before an end that the lockout takes, or a date after every day where there is no lockout.
    private LocalDate firstLocked(final LocalDate end) {
        return lockout == 0 ? LocalDate.MAX : fixingCalendar.minusBusinessDays(end, lockout);
    }

    /// The day whose rate the locked days take.
    private LocalDate heldDay(final LocalDate firstLocked) {
        return days == AccrualDays.CALENDAR_DAYS ? firstLocked.minusDays(1)
                : fixingCalendar.minusBusinessDays(firstLocked, 1);
    }

    private LocalDate shifted(final LocalDate date) {
        return fixingCalendar.minusBusinessDays(date, observationShift);
    }

    /// The date of the rate that a day takes.
    private LocalDate observationDate(final LocalDate day) {
        final LocalDate own = days == AccrualDays.CALENDAR_DAYS ? day
                : fixingCalendar.previousBusinessDateIfHoliday(day);
        return lookback > 0 ? fixingCalendar.minusBusinessDays(own, lookback) : own;
    }

    private static void requireNotNegative(final String name, final int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + value);
        }
    }

    /// {@inheritDoc}
    ///
    /// @return `true`: the spread is added to what is observed of the index.
    @Override
    public boolean isLinearInSpread() {
        return true;
    }
}
