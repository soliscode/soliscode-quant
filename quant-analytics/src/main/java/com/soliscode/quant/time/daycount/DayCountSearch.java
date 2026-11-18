/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
        final int sign = yearFraction > 0 ? 1 : -1;
        final double target = Math.abs(yearFraction);

        final LocalDate bound = sign > 0 ? lastMeasurable(dayCount) : firstMeasurable(dayCount);
        final long available = Math.max(0, sign > 0
            ? ChronoUnit.DAYS.between(date, bound) : ChronoUnit.DAYS.between(bound, date));
        // Bracket: |f(lo)| < sought <= |f(hi)|, where lo and hi count days away from the date, never past the dates
        // the day count can measure (a calendar's years), or the end of LocalDate's range.
        long lo = 0;
        long hi = 1;
        // The year fraction the bisection looks for: the target, or the bound's when that is the nearest it can reach.
        double sought = target;
        while (true) {
            if (hi >= available) {
                hi = available;
                final double atBound = measure(dayCount, date, sign, hi, yearFraction);
                if (atBound < target) {
                    if (!bound.equals(sign > 0 ? LocalDate.MAX : LocalDate.MIN)) {
                        // The answer is within the bound when the target is within half a day's step of the bound's
                        // year fraction: the search goes on, and the days checked below pick the nearest, the fewest
                        // days on a tie. Otherwise the answer lies past the bound.
                        if (target - atBound <= largestDayStep(dayCount) / 2 + TIE_ULPS * Math.ulp(target)) {
                            // The nearest date is then the first to reach the bound's year fraction: holidays before
                            // the bound (1 to 30 January of a calendar's first year) measure the same from each day,
                            // and a bisection against the target, past them all, would not find the first of them.
                            sought = atBound;
                            lo = 0;
                            if (measure(dayCount, date, sign, 0, yearFraction) >= sought) {
                                hi = 0;
                            }
                            break;
                        }
                        // A day past the bound asks the day count about a date it cannot measure, so that its
                        // calendar throws YearNotCoveredException, which names the years it covers.
                        measure(dayCount, date, sign, available + 1, yearFraction);
                        throw new IllegalArgumentException("yearFraction reaches past the dates " + dayCount
                            + " can measure: " + yearFraction);
                    }
                    throw new IllegalArgumentException("yearFraction reaches past the range of LocalDate: "
                        + yearFraction);
                }
                break;
            }
            if (measure(dayCount, date, sign, hi, yearFraction) >= target) {
                break;
            }
            lo = hi;
            hi *= 2;
        }
        while (hi - lo > 1) {
            final long mid = lo + (hi - lo) / 2;
            if (measure(dayCount, date, sign, mid, yearFraction) < sought) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        // A year fraction can step back by a day's worth where its denominator changes (Actual/365L at a leap
        // year), so the days either side of the crossing are checked too: the nearest wins, the fewest days on a tie.
        final long neighbours = NEIGHBOURS + hi / DAYS_PER_EXTRA_NEIGHBOUR;
        long best = hi;
        double bestError = Math.abs(measure(dayCount, date, sign, hi, yearFraction) - target);
        final long last = Math.min(hi + neighbours, available);
        for (long days = Math.max(0, lo - neighbours); days <= last; days++) {
            final double error = Math.abs(measure(dayCount, date, sign, days, yearFraction) - target);
            final boolean tie = Math.abs(error - bestError) <= TIE_ULPS * Math.ulp(target);
            if ((error < bestError && !tie) || (tie && days < best)) {
                best = days;
                bestError = error;
            }
        }
        return requireMeasurable(dayCount, date.plusDays(sign * best), yearFraction);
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
}
