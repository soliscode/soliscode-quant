/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.western;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;

/**
 * Holidays commonly included in western calendars: those set from Easter, the fixed Christian and civil
 * holidays, and Midsummer Eve.
 * Easter follows the Gregorian computus; the table of Easter Monday dates covers 1901 to 2199, and each holiday set
 * from Easter covers, and exists in, only those years ({@link Holiday#getCoveredYears()}). The fixed holidays are not
 * moved at a weekend: a calendar that moves one wraps it ({@link Holidays#observedWeekendToMonday(Holiday)},
 * {@link Holidays#substituted(String, java.util.Set, java.util.Set)}).
 */
public final class WesternHolidays {

    /** The years of the Easter table. */
    public static final YearRange EASTER_YEARS = new YearRange(1901, 2199);

    /** Carnival Monday, 48 days before Easter Sunday. */
    public static final Holiday CARNIVAL_MONDAY = easter("Carnival Monday", -48);

    /** Carnival Tuesday (Shrove Tuesday), 47 days before Easter Sunday. */
    public static final Holiday CARNIVAL_TUESDAY = easter("Carnival Tuesday", -47);

    /** Maundy Thursday, the Thursday before Easter Sunday. */
    public static final Holiday MAUNDY_THURSDAY = easter("Maundy Thursday", -3);

    /** Good Friday, the Friday before Easter Sunday. */
    public static final Holiday GOOD_FRIDAY = easter("Good Friday", -2);

    /** Easter Monday, the Monday after Easter Sunday. */
    public static final Holiday EASTER_MONDAY = easter("Easter Monday", 1);

    /** Ascension Day, 39 days after Easter Sunday. */
    public static final Holiday ASCENSION_DAY = easter("Ascension Day", 39);

    /** Whit Monday, 50 days after Easter Sunday. */
    public static final Holiday WHIT_MONDAY = easter("Whit Monday", 50);

    /** Corpus Christi, 60 days after Easter Sunday. */
    public static final Holiday CORPUS_CHRISTI = easter("Corpus Christi", 60);

    /** New Year's Day, 1 January. */
    public static final Holiday NEW_YEARS_DAY = Holidays.fixed("New Year's Day", Month.JANUARY, 1);

    /** Epiphany, 6 January. */
    public static final Holiday EPIPHANY = Holidays.fixed("Epiphany", Month.JANUARY, 6);

    /** Labour Day, 1 May. */
    public static final Holiday LABOUR_DAY = Holidays.fixed("Labour Day", Month.MAY, 1);

    /** Assumption Day, 15 August. */
    public static final Holiday ASSUMPTION_DAY = Holidays.fixed("Assumption Day", Month.AUGUST, 15);

    /** All Saints' Day, 1 November. */
    public static final Holiday ALL_SAINTS_DAY = Holidays.fixed("All Saints' Day", Month.NOVEMBER, 1);

    /** All Souls' Day, 2 November. */
    public static final Holiday ALL_SOULS_DAY = Holidays.fixed("All Souls' Day", Month.NOVEMBER, 2);

    /** The Immaculate Conception, 8 December. */
    public static final Holiday IMMACULATE_CONCEPTION = Holidays.fixed("Immaculate Conception", Month.DECEMBER, 8);

    /** Christmas Eve, 24 December. */
    public static final Holiday CHRISTMAS_EVE = Holidays.fixed("Christmas Eve", Month.DECEMBER, 24);

    /** Christmas Day, 25 December. */
    public static final Holiday CHRISTMAS_DAY = Holidays.fixed("Christmas Day", Month.DECEMBER, 25);

    /** Boxing Day, or St Stephen's Day, 26 December. */
    public static final Holiday BOXING_DAY = Holidays.fixed("Boxing Day", Month.DECEMBER, 26);

    /** New Year's Eve, 31 December. */
    public static final Holiday NEW_YEARS_EVE = Holidays.fixed("New Year's Eve", Month.DECEMBER, 31);

    /** Midsummer Eve, the Friday from 19 to 25 June, as Sweden and Finland keep it. */
    public static final Holiday MIDSUMMER_EVE =
        Holidays.dayOfWeekOnOrAfter("Midsummer Eve", Month.JUNE, 19, DayOfWeek.FRIDAY);

    /** The days from Easter Sunday to Easter Monday. */
    private static final int SUNDAY_TO_MONDAY = 1;

    private static final int START_YEAR = 1901;

    /**
     * The fewest days from Easter Sunday a holiday may be, so that it falls in Easter's year in every year of the
     * table: the earliest Easter of 1901 to 2199 is 23 March (1913, 2008 and 2160), day 82 of 1913.
     */
    private static final int MIN_DAYS_FROM_EASTER = -81;

    /**
     * The most days from Easter Sunday a holiday may be: the latest Easter of the table is 25 April (1943, 2038 and
     * 2190), day 115 of a common year of 365 days.
     */
    private static final int MAX_DAYS_FROM_EASTER = 250;

    private static final int[] EASTER_MONDAY_DAY_OF_YEAR_DATA = {
            98, 90, 103, 95, 114, 106, 91, 111, 102,     // 1901-1909
            87, 107, 99, 83, 103, 95, 115, 99, 91, 111,  // 1910-1919
            96, 87, 107, 92, 112, 103, 95, 108, 100, 91, // 1920-1929
            111, 96, 88, 107, 92, 112, 104, 88, 108, 100, // 1930-1939
            85, 104, 96, 116, 101, 92, 112, 97, 89, 108, // 1940-1949
            100, 85, 105, 96, 109, 101, 93, 112, 97, 89, // 1950-1959
            109, 93, 113, 105, 90, 109, 101, 86, 106, 97, // 1960-1969
            89, 102, 94, 113, 105, 90, 110, 101, 86, 106, // 1970-1979
            98, 110, 102, 94, 114, 98, 90, 110, 95, 86, // 1980-1989
            106, 91, 111, 102, 94, 107, 99, 90, 103, 95, // 1990-1999
            115, 106, 91, 111, 103, 87, 107, 99, 84, 103, // 2000-2009
            95, 115, 100, 91, 111, 96, 88, 107, 92, 112, // 2010-2019
            104, 95, 108, 100, 92, 111, 96, 88, 108, 92, // 2020-2029
            112, 104, 89, 108, 100, 85, 105, 96, 116, 101, // 2030-2039
            93, 112, 97, 89, 109, 100, 85, 105, 97, 109, // 2040-2049
            101, 93, 113, 97, 89, 109, 94, 113, 105, 90, // 2050-2059
            110, 101, 86, 106, 98, 89, 102, 94, 114, 105, // 2060-2069
            90, 110, 102, 86, 106, 98, 111, 102, 94, 114, // 2070-2079
            99, 90, 110, 95, 87, 106, 91, 111, 103, 94, // 2080-2089
            107, 99, 91, 103, 95, 115, 107, 91, 111, 103, // 2090-2099
            88, 108, 100, 85, 105, 96, 109, 101, 93, 112, // 2100-2109
            97, 89, 109, 93, 113, 105, 90, 109, 101, 86, // 2110-2119
            106, 97, 89, 102, 94, 113, 105, 90, 110, 101, // 2120-2129
            86, 106, 98, 110, 102, 94, 114, 98, 90, 110, // 2130-2139
            95, 86, 106, 91, 111, 102, 94, 107, 99, 90, // 2140-2149
            103, 95, 115, 106, 91, 111, 103, 87, 107, 99, // 2150-2159
            84, 103, 95, 115, 100, 91, 111, 96, 88, 107, // 2160-2169
            92, 112, 104, 95, 108, 100, 92, 111, 96, 88, // 2170-2179
            108, 92, 112, 104, 89, 108, 100, 85, 105, 96, // 2180-2189
            116, 101, 93, 112, 97, 89, 109, 100, 85, 105 // 2190-2199
    };

    private WesternHolidays() {
    }

    /**
     * A holiday a number of days from Easter Sunday: Good Friday is -2, Whit Monday 50. It covers, and exists in, the
     * years of the Easter table ({@link #EASTER_YEARS}). The days are from -81 to 250, so that the holiday falls in
     * its Easter's year in every year of the table, however early or late Easter is.
     *
     * @param name the holiday's name
     * @param daysFromEasterSunday the days after Easter Sunday, negative for the days before it, from -81 to 250
     * @return the holiday
     * @throws IllegalArgumentException if {@code daysFromEasterSunday} is outside -81 to 250
     */
    public static Holiday easter(final String name, final int daysFromEasterSunday) {
        Objects.requireNonNull(name, "name");
        if (daysFromEasterSunday < MIN_DAYS_FROM_EASTER || daysFromEasterSunday > MAX_DAYS_FROM_EASTER) {
            throw new IllegalArgumentException("daysFromEasterSunday must be from " + MIN_DAYS_FROM_EASTER + " to "
                + MAX_DAYS_FROM_EASTER + ", so that the holiday falls in its Easter's year: " + daysFromEasterSunday);
        }
        return new EasterOffset(name, daysFromEasterSunday);
    }

    private static boolean inTable(final int year) {
        return EASTER_YEARS.contains(year);
    }

    private static LocalDate easterSunday(final int year) {
        if (!inTable(year)) {
            throw new IllegalArgumentException("year " + year + " is outside the Easter table, " + EASTER_YEARS);
        }
        return LocalDate.ofYearDay(year, EASTER_MONDAY_DAY_OF_YEAR_DATA[year - START_YEAR] - SUNDAY_TO_MONDAY);
    }

    /** See {@link #easter(String, int)}. */
    private record EasterOffset(String name, int days) implements Holiday {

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
            return inTable(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && dateIn(date.getYear()).equals(date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            if (!existsInYear(year)) {
                throw new IllegalArgumentException(name + " is not a holiday in " + year
                    + ": the Easter table covers " + EASTER_YEARS);
            }
            return dateIn(year);
        }

        private LocalDate dateIn(final int year) {
            return easterSunday(year).plusDays(days);
        }
    }
}
