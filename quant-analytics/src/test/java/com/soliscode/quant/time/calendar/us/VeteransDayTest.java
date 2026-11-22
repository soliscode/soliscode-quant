/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.us;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link VeteransDay}.
 *
 * <p>The expected dates follow the federal rule. Veterans Day, November 11, is a legal public holiday under
 * 5 U.S.C. § 6103(a), and was the fourth Monday in October from 1971 to 1977 (Pub. L. 90-363). A holiday that falls
 * on a Saturday is observed on the Friday before (5 U.S.C. § 6103(b)(1)). One that falls on a Sunday is observed on
 * the next workday (Executive Order 11582, section 3(a)), which is the Monday for a Monday-to-Friday week. OPM's
 * federal holiday schedules list the observed date for 2023 and for 2028 as Friday, November 10. SIFMA's
 * <i>Holiday Recommendations 1996 - 2019</i> lists a full close on Monday, November 12 for the Sunday years 2001,
 * 2007, 2012 and 2018, the federal observed dates.
 *
 * @see <a href="https://www.law.cornell.edu/uscode/text/5/6103">5 U.S.C. § 6103</a>
 * @see <a href="https://www.opm.gov/policy-data-oversight/pay-leave/federal-holidays/">OPM: Federal Holidays</a>
 */
@DisplayName("Test for VeteransDay class")
public final class VeteransDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
            // year holiday observed
            // the fourth Monday in October, never on a weekend
            Arguments.of(1972, LocalDate.of(1972, 10, 23), LocalDate.of(1972, 10, 23)),
            // Sunday years: the Monday after
            Arguments.of(2012, LocalDate.of(2012, 11, 11), LocalDate.of(2012, 11, 12)),
            Arguments.of(2018, LocalDate.of(2018, 11, 11), LocalDate.of(2018, 11, 12)),
            // Saturday years: the Friday before
            Arguments.of(2017, LocalDate.of(2017, 11, 11), LocalDate.of(2017, 11, 10)),
            Arguments.of(2023, LocalDate.of(2023, 11, 11), LocalDate.of(2023, 11, 10)),
            Arguments.of(2028, LocalDate.of(2028, 11, 11), LocalDate.of(2028, 11, 10)),
            // weekday years: the day itself
            Arguments.of(2021, LocalDate.of(2021, 11, 11), LocalDate.of(2021, 11, 11)),
            Arguments.of(2022, LocalDate.of(2022, 11, 11), LocalDate.of(2022, 11, 11)),
            Arguments.of(2024, LocalDate.of(2024, 11, 11), LocalDate.of(2024, 11, 11)),
            Arguments.of(2026, LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 11))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Veteran's Day", USHolidays.VETERANS_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.VETERANS_DAY.isHoliday(holiday));
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.VETERANS_DAY.isObserved(observed));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.VETERANS_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.VETERANS_DAY.observedDateForYear(year));
    }

    @DisplayName(" test that it does not return true for dates in years before 1938")
    @Test
    void testNoHolidaysBefore1938() {
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(LocalDate.of(1937, 11, 11)));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(LocalDate.of(1937, 11, 11)));
    }

    @DisplayName(" test that it does not return holidays for years before 1938")
    @Test
    void testDateForYearBefore1938() {
        assertThrows(IllegalArgumentException.class, () -> {
            USHolidays.VETERANS_DAY.dateForYear(1937);
        });
    }

    @DisplayName(" test that it has no observed date for years before 1938")
    @Test
    void testObservedDateForYearBefore1938() {
        assertThrows(IllegalArgumentException.class, () -> USHolidays.VETERANS_DAY.observedDateForYear(1937));
    }
}
