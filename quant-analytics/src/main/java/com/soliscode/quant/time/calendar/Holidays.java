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
package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;

/// Holidays made from other holidays, for calendars that keep a holiday by rules of their own: a later first year,
/// another rule for a holiday on a weekend, or years in which the market stays open.
///
/// Each holiday made here is a value: two made from equal holidays in the same way are equal, so calendars built
/// from them compare equal ([AbstractCalendar#equals(Object)]).
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Holidays {

    private Holidays() {
    }

    /// The holiday from a later first year: it exists in a year only if `holiday` does and the year is
    /// `startYear` or later. A market that first closed for a holiday after it became law uses it.
    ///
    /// @param holiday the holiday
    /// @param startYear the first year it is kept
    /// @return the holiday from `startYear`
    public static Holiday startingIn(final Holiday holiday, final int startYear) {
        return new StartingIn(Objects.requireNonNull(holiday, "holiday"), startYear);
    }

    /// The holiday observed on the following Monday when it falls on a Sunday, and on its own date otherwise. A
    /// holiday on a Saturday is not moved, so no weekday is lost for it: the rule of the Federal Reserve Banks.
    ///
    /// @param holiday the holiday, whose own date ([Holiday#dateForYear(int)]) is the one moved
    /// @return the holiday observed by that rule
    public static Holiday observedSundayToMonday(final Holiday holiday) {
        return new SundayToMonday(Objects.requireNonNull(holiday, "holiday"));
    }

    /// The holiday in every year it exists except the given ones, in which it is a business day.
    ///
    /// @param holiday the holiday
    /// @param years the years in which it is not kept
    /// @return the holiday without those years
    public static Holiday exceptIn(final Holiday holiday, final Set<Integer> years) {
        return new ExceptIn(Objects.requireNonNull(holiday, "holiday"),
            Set.copyOf(Objects.requireNonNull(years, "years")));
    }

    /// Whether `date` is the observed date of `holiday` in its own year or the year either side.
    private static boolean isObservedOn(final Holiday holiday, final LocalDate date) {
        final int first = Math.max(date.getYear() - 1, LocalDate.MIN.getYear());
        final int last = Math.min(date.getYear() + 1, LocalDate.MAX.getYear());
        for (int year = first; year <= last; year++) {
            if (holiday.existsInYear(year) && holiday.observedDateForYear(year).equals(date)) {
                return true;
            }
        }
        return false;
    }

    private static void requireExists(final Holiday holiday, final int year) {
        if (!holiday.existsInYear(year)) {
            throw new IllegalArgumentException(holiday.getName() + " is not a holiday in " + year);
        }
    }

    /// See [#startingIn(Holiday, int)].
    private record StartingIn(Holiday holiday, int startYear) implements Holiday {

        @Override
        public String getName() {
            return holiday.getName();
        }

        @Override
        public boolean existsInYear(final int year) {
            return year >= startYear && holiday.existsInYear(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && holiday.isHoliday(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            return isObservedOn(this, date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            requireExists(this, year);
            return holiday.dateForYear(year);
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            requireExists(this, year);
            return holiday.observedDateForYear(year);
        }
    }

    /// See [#observedSundayToMonday(Holiday)].
    private record SundayToMonday(Holiday holiday) implements Holiday {

        @Override
        public String getName() {
            return holiday.getName();
        }

        @Override
        public boolean existsInYear(final int year) {
            return holiday.existsInYear(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return holiday.isHoliday(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            return isObservedOn(this, date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            return holiday.dateForYear(year);
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            final LocalDate date = holiday.dateForYear(year);
            return date.getDayOfWeek() == DayOfWeek.SUNDAY ? date.plusDays(1) : date;
        }
    }

    /// See [#exceptIn(Holiday, Set)].
    private record ExceptIn(Holiday holiday, Set<Integer> years) implements Holiday {

        @Override
        public String getName() {
            return holiday.getName();
        }

        @Override
        public boolean existsInYear(final int year) {
            return !years.contains(year) && holiday.existsInYear(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && holiday.isHoliday(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            return isObservedOn(this, date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            requireExists(this, year);
            return holiday.dateForYear(year);
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            requireExists(this, year);
            return holiday.observedDateForYear(year);
        }
    }
}
