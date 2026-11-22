/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/// The search behind [DayCount#addYearFraction(LocalDate, double)].
final class DayCountSearch {

    /// Errors within this many ulps of the target are equal: rounding can split a tie between two dates by an ulp.
    private static final int TIE_ULPS = 4;

    /// The fewest days either side of the bisection's result that are checked as well.
    private static final int NEIGHBOURS = 3;

    /// Days per extra day checked: a year fraction whose denominator steps from 365 to 366 steps back by about one
    /// day's worth per year of the span.
    private static final int DAYS_PER_EXTRA_NEIGHBOUR = 365;

    private DayCountSearch() {
    }

    /// Finds the date whose year fraction from `date` is nearest to `yearFraction`, the one fewest days from `date`
    /// of those equally near. The search assumes the year fraction grows as the second date moves away from the
    /// first (or stays the same, as 1/1's does), except for steps back of at most a day's worth per year of the span,
    /// which holds for every day count in this package (the largest is Actual/365L without a reference period, whose
    /// denominator steps from 365 to 366 over a span of years). The days checked around the bisection's result widen
    /// with the span to match.
    ///
    /// @param dayCount the day count to measure with
    /// @param date the date to start from
    /// @param yearFraction the year fraction to add, negative to move backward
    /// @return the date found
    static LocalDate addYearFraction(final DayCount dayCount, final LocalDate date, final double yearFraction) {
        Objects.requireNonNull(dayCount, "dayCount");
        Objects.requireNonNull(date, "date");
        if (!Double.isFinite(yearFraction)) {
            throw new IllegalArgumentException("yearFraction must be finite: " + yearFraction);
        }
        if (yearFraction == 0.0) {
            return requireMeasurable(dayCount, date, yearFraction);
        }
        final Search search = new Search(dayCount, date, yearFraction);
        search.bracket();
        search.bisect();
        return requireMeasurable(dayCount, date.plusDays(search.sign * search.nearest()), yearFraction);
    }

    /// Returns the answer if it is a date the day count can measure from, which a calendar's years bound: from the
    /// first date it can measure, and before the first day after its years (or to the end of `LocalDate`'s range). An
    /// answer outside them, which a search from a start date outside them can give without asking the calendar
    /// (31 December 2000 back over `BRAZIL`), measures the day from it, so that its calendar throws
    /// `YearNotCoveredException` naming its year.
    private static LocalDate requireMeasurable(final DayCount dayCount, final LocalDate answer,
            final double yearFraction) {
        final LocalDate last = lastMeasurable(dayCount);
        if (answer.isBefore(firstMeasurable(dayCount)) || (!last.equals(LocalDate.MAX) && !answer.isBefore(last))) {
            // The day after the answer, or before it at the end of LocalDate's range, a day of the same year.
            measure(dayCount, answer, answer.equals(LocalDate.MAX) ? -1 : 1, 1, yearFraction);
            throw new IllegalArgumentException(answer + " is outside the dates " + dayCount + " can measure");
        }
        return answer;
    }

    private static LocalDate firstMeasurable(final DayCount dayCount) {
        return dayCount instanceof AbstractDayCount counted ? counted.firstMeasurableDate() : LocalDate.MIN;
    }

    private static LocalDate lastMeasurable(final DayCount dayCount) {
        return dayCount instanceof AbstractDayCount counted ? counted.lastMeasurableDate() : LocalDate.MAX;
    }

    private static double largestDayStep(final DayCount dayCount) {
        return dayCount instanceof AbstractDayCount counted ? counted.largestDayStep() : 0.0;
    }

    private static double measure(final DayCount dayCount, final LocalDate date, final int sign, final long days,
            final double yearFraction) {
        try {
            return Math.abs(dayCount.yearFraction(date, date.plusDays(sign * days)));
        } catch (final DateTimeException | ArithmeticException e) {
            throw new IllegalArgumentException("yearFraction reaches past the range of LocalDate: " + yearFraction,
                e);
        }
    }

    /// One search: the bracket `lo` and `hi`, counted in days away from the date, and the year fraction it looks for.
    private static final class Search {

        private final DayCount dayCount;
        private final LocalDate date;
        private final double yearFraction;
        private final int sign;
        private final double target;
        private final LocalDate bound;
        private final long available;
        // Bracket: |f(lo)| < sought <= |f(hi)|, where lo and hi count days away from the date, never past the dates
        // the day count can measure (a calendar's years), or the end of LocalDate's range.
        private long lo;
        private long hi = 1;
        // The year fraction the bisection looks for: the target, or the bound's when that is the nearest it can reach.
        private double sought;

        Search(final DayCount dayCountArg, final LocalDate dateArg, final double yearFractionArg) {
            this.dayCount = dayCountArg;
            this.date = dateArg;
            this.yearFraction = yearFractionArg;
            this.sign = yearFractionArg > 0 ? 1 : -1;
            this.target = Math.abs(yearFractionArg);
            this.bound = sign > 0 ? lastMeasurable(dayCountArg) : firstMeasurable(dayCountArg);
            this.available = Math.max(0, sign > 0
                ? ChronoUnit.DAYS.between(dateArg, bound) : ChronoUnit.DAYS.between(bound, dateArg));
            this.sought = target;
        }

        /// Doubles `hi` until it reaches the target, or the bound.
        void bracket() {
            while (true) {
                if (hi >= available) {
                    hi = available;
                    atBound();
                    return;
                }
                if (at(hi) >= target) {
                    return;
                }
                lo = hi;
                hi *= 2;
            }
        }

        /// Settles the bracket at the bound, which the target lies beyond or within half a day's step of.
        private void atBound() {
            final double atBound = at(hi);
            // Not `atBound >= target`: a NaN at the bound goes on to the bisection, as it did before the split.
            if (!(atBound < target)) {
                return;
            }
            if (bound.equals(sign > 0 ? LocalDate.MAX : LocalDate.MIN)) {
                throw new IllegalArgumentException("yearFraction reaches past the range of LocalDate: "
                    + yearFraction);
            }
            // The answer is within the bound when the target is within half a day's step of the bound's year
            // fraction: the search goes on, and the days checked below pick the nearest, the fewest days on a tie.
            // Otherwise the answer lies past the bound.
            if (target - atBound > largestDayStep(dayCount) / 2 + TIE_ULPS * Math.ulp(target)) {
                // A day past the bound asks the day count about a date it cannot measure, so that its calendar
                // throws YearNotCoveredException, which names the years it covers.
                at(available + 1);
                throw new IllegalArgumentException("yearFraction reaches past the dates " + dayCount
                    + " can measure: " + yearFraction);
            }
            // The nearest date is then the first to reach the bound's year fraction: holidays before the bound (1 to
            // 30 January of a calendar's first year) measure the same from each day, and a bisection against the
            // target, past them all, would not find the first of them.
            sought = atBound;
            lo = 0;
            if (at(0) >= sought) {
                hi = 0;
            }
        }

        /// Narrows the bracket to two adjacent days.
        void bisect() {
            while (hi - lo > 1) {
                final long mid = lo + (hi - lo) / 2;
                if (at(mid) < sought) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
        }

        /// Returns the days to the nearest date. A year fraction can step back by a day's worth where its
        /// denominator changes (Actual/365L at a leap year), so the days either side of the crossing are checked
        /// too: the nearest wins, the fewest days on a tie.
        long nearest() {
            final long neighbours = NEIGHBOURS + hi / DAYS_PER_EXTRA_NEIGHBOUR;
            long best = hi;
            double bestError = Math.abs(at(hi) - target);
            final long last = Math.min(hi + neighbours, available);
            for (long days = Math.max(0, lo - neighbours); days <= last; days++) {
                final double error = Math.abs(at(days) - target);
                final boolean tie = Math.abs(error - bestError) <= TIE_ULPS * Math.ulp(target);
                if ((error < bestError && !tie) || (tie && days < best)) {
                    best = days;
                    bestError = error;
                }
            }
            return best;
        }

        private double at(final long days) {
            return measure(dayCount, date, sign, days, yearFraction);
        }
    }
}
