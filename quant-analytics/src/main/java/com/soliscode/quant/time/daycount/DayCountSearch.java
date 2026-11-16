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
            return date;
        }
        final int sign = yearFraction > 0 ? 1 : -1;
        final double target = Math.abs(yearFraction);

        // Bracket: |f(lo)| < target <= |f(hi)|, where lo and hi count days away from the date, never past the days
        // left before the end of LocalDate's range.
        final long available = sign > 0
            ? ChronoUnit.DAYS.between(date, LocalDate.MAX) : ChronoUnit.DAYS.between(LocalDate.MIN, date);
        long lo = 0;
        long hi = 1;
        while (true) {
            if (hi >= available) {
                hi = available;
                if (measure(dayCount, date, sign, hi, yearFraction) < target) {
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
            if (measure(dayCount, date, sign, mid, yearFraction) < target) {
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
        return date.plusDays(sign * best);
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
