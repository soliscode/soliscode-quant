/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.orthodox;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// The holidays set from Orthodox Easter, as the Orthodox churches of Greece and Romania keep it: Easter of the Julian
/// calendar (Meeus, *Astronomical Algorithms*, second edition, chapter 8), given as its date in the Gregorian calendar.
/// Each covers, and exists in, the years of [WesternHolidays#EASTER_YEARS], 1901 to 2199, so that a calendar that uses
/// either Easter, or both, ends in the same year. The Orthodox holidays of a fixed date, such as Epiphany and Christmas
/// Day, fall on the dates of [WesternHolidays] in those countries.
public final class OrthodoxHolidays {

    /// The years in which the holidays set from Orthodox Easter are given.
    public static final YearRange EASTER_YEARS = WesternHolidays.EASTER_YEARS;

    /// Orthodox Good Friday, the Friday before Orthodox Easter Sunday.
    public static final Holiday GOOD_FRIDAY = easter("Orthodox Good Friday", -2);

    /// Orthodox Easter Monday, the Monday after Orthodox Easter Sunday.
    public static final Holiday EASTER_MONDAY = easter("Orthodox Easter Monday", 1);

    /// Orthodox Whit Monday, 50 days after Orthodox Easter Sunday.
    public static final Holiday WHIT_MONDAY = easter("Orthodox Whit Monday", 50);

    /// The fewest days from Easter Sunday a holiday may be, so that it falls in Easter's year: the earliest Easter of
    /// the years covered is 4 April, day 94 of a common year.
    private static final int MIN_DAYS_FROM_EASTER = -93;

    /// The most days from Easter Sunday a holiday may be: the latest Easter of the years covered is 9 May, day 129 of
    /// a common year of 365 days.
    private static final int MAX_DAYS_FROM_EASTER = 236;

    private OrthodoxHolidays() {
    }

    /// A holiday a number of days from Orthodox Easter Sunday: Good Friday is -2, Whit Monday 50. The days are from -93
    /// to 236, so that the holiday falls in its Easter's year in every year covered, however early or late Easter is.
    ///
    /// @param name the holiday's name
    /// @param daysFromEasterSunday the days after Orthodox Easter Sunday, negative for the days before it, from -93 to
    ///     236
    /// @return the holiday
    /// @throws IllegalArgumentException if `daysFromEasterSunday` is outside -93 to 236
    public static Holiday easter(final String name, final int daysFromEasterSunday) {
        Objects.requireNonNull(name, "name");
        if (daysFromEasterSunday < MIN_DAYS_FROM_EASTER || daysFromEasterSunday > MAX_DAYS_FROM_EASTER) {
            throw new IllegalArgumentException("daysFromEasterSunday must be from " + MIN_DAYS_FROM_EASTER + " to "
                + MAX_DAYS_FROM_EASTER + ", so that the holiday falls in its Easter's year: " + daysFromEasterSunday);
        }
        return new OrthodoxEasterOffset(name, daysFromEasterSunday);
    }

    /// Orthodox Easter Sunday in the Gregorian calendar. Meeus's method gives its month and day in the Julian calendar,
    /// which is behind the Gregorian one by 13 days until February 2100 and by 14 after it.
    private static LocalDate easterSunday(final int year) {
        final int d = (19 * (year % 19) + 15) % 30;
        final int e = (2 * (year % 4) + 4 * (year % 7) - d + 34) % 7;
        final int julian = d + e + 114;
        final int daysBehind = year / 100 - year / 400 - 2;
        return LocalDate.of(year, julian / 31, julian % 31 + 1).plusDays(daysBehind);
    }

    /// See [#easter(String, int)].
    private record OrthodoxEasterOffset(String name, int days) implements Holiday {

        @Override
        public String getName() {
            return name;
        }

        @Override
        public YearRange getCoveredYears() {
            return EASTER_YEARS;
        }

        @Override
        public boolean existsInYear(final int year) {
            return EASTER_YEARS.contains(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && dateIn(date.getYear()).equals(date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            if (!existsInYear(year)) {
                throw new IllegalArgumentException(name + " is not a holiday in " + year
                    + ": Orthodox Easter is given for " + EASTER_YEARS);
            }
            return dateIn(year);
        }

        private LocalDate dateIn(final int year) {
            return easterSunday(year).plusDays(days);
        }
    }
}
