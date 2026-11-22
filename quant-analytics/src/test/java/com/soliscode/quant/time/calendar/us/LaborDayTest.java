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

public final class LaborDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
                // year holiday observed
                Arguments.of(2018, LocalDate.of(2018, 9, 3), LocalDate.of(2018, 9, 3)),
                Arguments.of(2019, LocalDate.of(2019, 9, 2), LocalDate.of(2019, 9, 2)),
                Arguments.of(2020, LocalDate.of(2020, 9, 7), LocalDate.of(2020, 9, 7)),
                Arguments.of(2021, LocalDate.of(2021, 9, 6), LocalDate.of(2021, 9, 6)),
                Arguments.of(2022, LocalDate.of(2022, 9, 5), LocalDate.of(2022, 9, 5)),
                Arguments.of(2023, LocalDate.of(2023, 9, 4), LocalDate.of(2023, 9, 4)),
                Arguments.of(2024, LocalDate.of(2024, 9, 2), LocalDate.of(2024, 9, 2)),
                Arguments.of(2025, LocalDate.of(2025, 9, 1), LocalDate.of(2025, 9, 1)),
                Arguments.of(2026, LocalDate.of(2026, 9, 7), LocalDate.of(2026, 9, 7)),
                Arguments.of(2027, LocalDate.of(2027, 9, 6), LocalDate.of(2027, 9, 6)),
                Arguments.of(2028, LocalDate.of(2028, 9, 4), LocalDate.of(2028, 9, 4))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Labor Day", USHolidays.LABOR_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.LABOR_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.LABOR_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.LABOR_DAY.isHoliday(holiday));
        assertFalse(USHolidays.LABOR_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.LABOR_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.LABOR_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.LABOR_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.LABOR_DAY.isObserved(observed));
        assertFalse(USHolidays.LABOR_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.LABOR_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.LABOR_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.LABOR_DAY.observedDateForYear(year));
    }

    @DisplayName(" test that it does not return true for dates in years before 1894")
    @Test
    void testNoHolidaysBefore1894() {
        assertFalse(USHolidays.LABOR_DAY.isHoliday(LocalDate.of(1893, 9, 4)));
        assertFalse(USHolidays.LABOR_DAY.isObserved(LocalDate.of(1893, 9, 4)));
    }

    @DisplayName(" test that it does not return holidays for years before 1894")
    @Test
    void testDateForYearBefore1894Fails() {
        assertThrows(IllegalArgumentException.class, () -> {
            USHolidays.LABOR_DAY.dateForYear(1893);
        });
    }
}
