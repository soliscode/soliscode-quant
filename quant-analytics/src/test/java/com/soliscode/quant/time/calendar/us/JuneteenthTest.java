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

public final class JuneteenthTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
            // year holiday observed
            Arguments.of(2021, LocalDate.of(2021, 6, 19), LocalDate.of(2021, 6, 18)),
            Arguments.of(2022, LocalDate.of(2022, 6, 19), LocalDate.of(2022, 6, 20)),
            Arguments.of(2023, LocalDate.of(2023, 6, 19), LocalDate.of(2023, 6, 19)),
            Arguments.of(2024, LocalDate.of(2024, 6, 19), LocalDate.of(2024, 6, 19)),
            Arguments.of(2025, LocalDate.of(2025, 6, 19), LocalDate.of(2025, 6, 19)),
            Arguments.of(2026, LocalDate.of(2026, 6, 19), LocalDate.of(2026, 6, 19)),
            Arguments.of(2027, LocalDate.of(2027, 6, 19), LocalDate.of(2027, 6, 18))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Juneteenth", USHolidays.JUNETEENTH.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.JUNETEENTH.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.JUNETEENTH.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.JUNETEENTH.isHoliday(holiday));
        assertFalse(USHolidays.JUNETEENTH.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.JUNETEENTH.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.JUNETEENTH.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.JUNETEENTH.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.JUNETEENTH.isObserved(observed));
        assertFalse(USHolidays.JUNETEENTH.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.JUNETEENTH.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.JUNETEENTH.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.JUNETEENTH.observedDateForYear(year));
    }

    @DisplayName(" test that it does not return true for dates in years before 2021")
    @Test
    void testNoHolidaysBefore2021() {
        assertFalse(USHolidays.JUNETEENTH.isHoliday(LocalDate.of(2020, 6, 19)));
        assertFalse(USHolidays.JUNETEENTH.isObserved(LocalDate.of(2020, 6, 20)));
    }

    @DisplayName(" test that it does not return holidays for years before 2021")
    @Test
    void testDateForYear() {
        assertThrows(IllegalArgumentException.class, () -> {
            USHolidays.JUNETEENTH.dateForYear(2020);
        });
    }
}
