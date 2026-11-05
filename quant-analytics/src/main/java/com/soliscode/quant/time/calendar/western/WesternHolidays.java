package com.soliscode.quant.time.calendar.western;

import java.time.LocalDate;

import com.soliscode.quant.time.calendar.Holiday;

/**
 * Holidays commonly included in western calendars. Easter follows the Gregorian computus; the table of Easter Monday
 * dates covers 1901 to 2199, and each holiday here exists only in those years.
 */
public final class WesternHolidays {

    /**
     * Good Friday holiday before Easter Monday.
     */
    public static final Holiday GOOD_FRIDAY = new Holiday() {

        private static final int FRIDAY_TO_MONDAY_OFFSET = 3;

        @Override
        public String getName() {
            return "Good Friday";
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear())
                && date.getDayOfYear() == (easterMondayDayOfYear(date.getYear()) - FRIDAY_TO_MONDAY_OFFSET);
        }

        @Override
        public boolean existsInYear(final int year) {
            return inTable(year);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            return LocalDate.ofYearDay(year, easterMondayDayOfYear(year) - FRIDAY_TO_MONDAY_OFFSET);
        }
    };

    /**
     * Monday after Easter Sunday holiday.
     */
    public static final Holiday EASTER_MONDAY = new Holiday() {

        @Override
        public String getName() {
            return "Easter Monday";
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && date.getDayOfYear() == easterMondayDayOfYear(date.getYear());
        }

        @Override
        public boolean existsInYear(final int year) {
            return inTable(year);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            return LocalDate.ofYearDay(year, easterMondayDayOfYear(year));
        }
    };

    private static final int START_YEAR = 1901;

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

    private static boolean inTable(final int year) {
        return year >= START_YEAR && year - START_YEAR < EASTER_MONDAY_DAY_OF_YEAR_DATA.length;
    }

    private static int easterMondayDayOfYear(final int year) {
        if (!inTable(year)) {
            throw new IllegalArgumentException("year " + year + " is outside the Easter table, " + START_YEAR
                + " to " + (START_YEAR + EASTER_MONDAY_DAY_OF_YEAR_DATA.length - 1));
        }
        return EASTER_MONDAY_DAY_OF_YEAR_DATA[year - START_YEAR];
    }
}
