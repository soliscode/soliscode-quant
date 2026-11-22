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

@DisplayName("Test for MemorialDay class")
public final class MemorialDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
                // year holiday observed
                Arguments.of(2015, LocalDate.of(2015, 5, 25), LocalDate.of(2015, 5, 25)),
                Arguments.of(2016, LocalDate.of(2016, 5, 30), LocalDate.of(2016, 5, 30)),
                Arguments.of(2017, LocalDate.of(2017, 5, 29), LocalDate.of(2017, 5, 29)),
                Arguments.of(2018, LocalDate.of(2018, 5, 28), LocalDate.of(2018, 5, 28)),
                Arguments.of(2019, LocalDate.of(2019, 5, 27), LocalDate.of(2019, 5, 27)),
                Arguments.of(2020, LocalDate.of(2020, 5, 25), LocalDate.of(2020, 5, 25)),
                Arguments.of(2021, LocalDate.of(2021, 5, 31), LocalDate.of(2021, 5, 31)),
                Arguments.of(2022, LocalDate.of(2022, 5, 30), LocalDate.of(2022, 5, 30)),
                Arguments.of(2023, LocalDate.of(2023, 5, 29), LocalDate.of(2023, 5, 29)));
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Memorial Day", USHolidays.MEMORIAL_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.MEMORIAL_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.MEMORIAL_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.MEMORIAL_DAY.isHoliday(holiday));
        assertFalse(USHolidays.MEMORIAL_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.MEMORIAL_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.MEMORIAL_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.MEMORIAL_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.MEMORIAL_DAY.isObserved(observed));
        assertFalse(USHolidays.MEMORIAL_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.MEMORIAL_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.MEMORIAL_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.MEMORIAL_DAY.observedDateForYear(year));
    }
}
