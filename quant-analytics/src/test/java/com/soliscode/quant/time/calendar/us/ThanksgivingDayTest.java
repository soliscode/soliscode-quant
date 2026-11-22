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

public final class ThanksgivingDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
                //           year  holiday                    observed
                Arguments.of(2023, LocalDate.of(2023, 11, 23), LocalDate.of(2023, 11, 23)),
                Arguments.of(2024, LocalDate.of(2024, 11, 28), LocalDate.of(2024, 11, 28)),
                Arguments.of(2025, LocalDate.of(2025, 11, 27), LocalDate.of(2025, 11, 27)),
                Arguments.of(2026, LocalDate.of(2026, 11, 26), LocalDate.of(2026, 11, 26)),
                Arguments.of(2027, LocalDate.of(2027, 11, 25), LocalDate.of(2027, 11, 25)),
                Arguments.of(2028, LocalDate.of(2028, 11, 23), LocalDate.of(2028, 11, 23)),
                Arguments.of(2029, LocalDate.of(2029, 11, 22), LocalDate.of(2029, 11, 22)),
                Arguments.of(2030, LocalDate.of(2030, 11, 28), LocalDate.of(2030, 11, 28)),
                Arguments.of(2031, LocalDate.of(2031, 11, 27), LocalDate.of(2031, 11, 27)),
                Arguments.of(2032, LocalDate.of(2032, 11, 25), LocalDate.of(2032, 11, 25)),
                Arguments.of(2033, LocalDate.of(2033, 11, 24), LocalDate.of(2033, 11, 24))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Thanksgiving Day", USHolidays.THANKSGIVING_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.THANKSGIVING_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.THANKSGIVING_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.THANKSGIVING_DAY.isHoliday(holiday));
        assertFalse(USHolidays.THANKSGIVING_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.THANKSGIVING_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.THANKSGIVING_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.THANKSGIVING_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.THANKSGIVING_DAY.isObserved(observed));
        assertFalse(USHolidays.THANKSGIVING_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.THANKSGIVING_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.THANKSGIVING_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.THANKSGIVING_DAY.observedDateForYear(year));
    }

    @DisplayName(" test that it does not return true for dates in years before 1870")
    @Test
    void testNoHolidaysBefore1870() {
        assertFalse(USHolidays.THANKSGIVING_DAY.isHoliday(LocalDate.of(1869, 11, 25)));
        assertFalse(USHolidays.THANKSGIVING_DAY.isObserved(LocalDate.of(1869, 11, 25)));
    }

    @DisplayName(" test that it does not return holidays for years before 1870")
    @Test
    void testDateForYearBefore1870() {
        assertThrows(IllegalArgumentException.class, () -> {
            USHolidays.THANKSGIVING_DAY.dateForYear(1869);
        });
    }
}
