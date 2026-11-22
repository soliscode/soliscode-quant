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
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ChristmasDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
                //           year  holiday                    observed
                Arguments.of(2023, LocalDate.of(2023, 12, 25), LocalDate.of(2023, 12, 25)),
                Arguments.of(2024, LocalDate.of(2024, 12, 25), LocalDate.of(2024, 12, 25)),
                Arguments.of(2025, LocalDate.of(2025, 12, 25), LocalDate.of(2025, 12, 25)),
                Arguments.of(2026, LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 25)),
                Arguments.of(2027, LocalDate.of(2027, 12, 25), LocalDate.of(2027, 12, 24)),
                Arguments.of(2028, LocalDate.of(2028, 12, 25), LocalDate.of(2028, 12, 25)),
                Arguments.of(2029, LocalDate.of(2029, 12, 25), LocalDate.of(2029, 12, 25)),
                Arguments.of(2030, LocalDate.of(2030, 12, 25), LocalDate.of(2030, 12, 25)),
                Arguments.of(2031, LocalDate.of(2031, 12, 25), LocalDate.of(2031, 12, 25)),
                Arguments.of(2032, LocalDate.of(2032, 12, 25), LocalDate.of(2032, 12, 24)),
                Arguments.of(2033, LocalDate.of(2033, 12, 25), LocalDate.of(2033, 12, 26))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Christmas Day", USHolidays.CHRISTMAS_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.CHRISTMAS_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.CHRISTMAS_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.CHRISTMAS_DAY.isHoliday(holiday));
        assertFalse(USHolidays.CHRISTMAS_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.CHRISTMAS_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.CHRISTMAS_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.CHRISTMAS_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.CHRISTMAS_DAY.isObserved(observed));
        assertFalse(USHolidays.CHRISTMAS_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.CHRISTMAS_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.CHRISTMAS_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.CHRISTMAS_DAY.observedDateForYear(year));
    }
}
