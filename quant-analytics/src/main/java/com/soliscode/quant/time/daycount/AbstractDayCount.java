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

import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/// The shared part of the day counts in this package: the name, `equals` by name, and the actual day count.
/// Each convention has its own name, so day counts without state are equal when they are the same convention.
/// A day count with state of its own overrides `equals` and `hashCode`.
abstract class AbstractDayCount implements DayCount {

    /// The days in a year under the 30/360 conventions.
    static final int THIRTY_360_DAYS_IN_YEAR = 360;

    /// The days in a month under the 30/360 conventions.
    static final int THIRTY_360_DAYS_IN_MONTH = 30;

    /// Days past whole months from which a period rounds up to the next month.
    private static final int HALF_MONTH_DAYS = 15;

    private final String name;

    /// Creates a day count with a name.
    ///
    /// @param nameArg the name of the convention
    AbstractDayCount(final String nameArg) {
        this.name = Objects.requireNonNull(nameArg, "name");
    }

    @Override
    public final String name() {
        return name;
    }

    /// A day count without state is equal to another day count of the same name, which is the same convention.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is the same convention
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof AbstractDayCount other && name.equals(other.name);
    }

    /// The hash code of the name.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return name.hashCode();
    }

    /// The name of the convention.
    ///
    /// @return the name
    @Override
    public String toString() {
        return name;
    }

    /// The first date the day count can measure from or to, which [DayCountSearch] keeps its search within.
    ///
    /// @return the first date; the first of `LocalDate`'s range unless the day count says otherwise
    LocalDate firstMeasurableDate() {
        return LocalDate.MIN;
    }

    /// The last date the day count can measure from or to, which [DayCountSearch] keeps its search within.
    ///
    /// @return the last date; the last of `LocalDate`'s range unless the day count says otherwise
    LocalDate lastMeasurableDate() {
        return LocalDate.MAX;
    }

    /// The largest step the year fraction takes for one day, where the day count bounds its dates
    /// ([#firstMeasurableDate()], [#lastMeasurableDate()]): [DayCountSearch] answers the bound when the target lies
    /// within half a step past it, the nearest date within the bound.
    ///
    /// @return the largest step for one day; 0 unless the day count says otherwise
    double largestDayStep() {
        return 0.0;
    }

    /// The actual number of days from the first date to the second, negative if the second is earlier.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @return the number of days
    static int actualDays(final LocalDate firstDate, final LocalDate secondDate) {
        return Math.toIntExact(ChronoUnit.DAYS.between(firstDate, secondDate));
    }

    /// The length of a period in whole months, rounded to the nearest month: a remainder of 15 days or more rounds
    /// up. A coupon period's length gives its coupon frequency.
    ///
    /// @param start the start of the period
    /// @param end the end of the period, after the start
    /// @return the number of months
    static long roundedMonths(final LocalDate start, final LocalDate end) {
        final long months = ChronoUnit.MONTHS.between(start, end);
        final long remainder = ChronoUnit.DAYS.between(start.plusMonths(months), end);
        return months + (remainder >= HALF_MONTH_DAYS ? 1 : 0);
    }

    /// The number of 29 Februaries after `start` and on or before `end`, the leap days a period from `start` to `end`
    /// passes over in the sense of Actual/365L, Actual/365A and NL/365.
    ///
    /// @param start the start of the period
    /// @param end the end of the period, not before the start
    /// @return the number of leap days
    static int leapDays(final LocalDate start, final LocalDate end) {
        int count = 0;
        for (int year = start.getYear(); year <= end.getYear(); year++) {
            if (Year.isLeap(year)) {
                final LocalDate leapDay = LocalDate.of(year, Month.FEBRUARY, 29);
                if (leapDay.isAfter(start) && !leapDay.isAfter(end)) {
                    count++;
                }
            }
        }
        return count;
    }

    /// The day count of the 30/360 formula shared by ISDA 2006 Section 4.16(f) to (h) and the PSA rule:
    /// \[360 &times; (Y2 &minus; Y1)\] + \[30 &times; (M2 &minus; M1)\] + (D2 &minus; D1), once each convention has
    /// adjusted D1 and D2.
    ///
    /// @param firstDate the first date, which gives Y1 and M1
    /// @param day1 D1, adjusted
    /// @param secondDate the second date, which gives Y2 and M2
    /// @param day2 D2, adjusted
    /// @return the number of days
    static int thirty360Days(final LocalDate firstDate, final int day1, final LocalDate secondDate, final int day2) {
        return THIRTY_360_DAYS_IN_YEAR * (secondDate.getYear() - firstDate.getYear())
            + THIRTY_360_DAYS_IN_MONTH * (secondDate.getMonthValue() - firstDate.getMonthValue())
            + (day2 - day1);
    }
}
