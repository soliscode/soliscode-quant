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

@DisplayName("Test for NewYearsDay class")
public final class NewYearsDayTest {

    public static Stream<Arguments> newYearsDayData() {
        return Stream.of(
                //           year  holiday                   observed
                Arguments.of(2015, LocalDate.of(2015, 1, 1), LocalDate.of(2015, 1, 1)),
                Arguments.of(2016, LocalDate.of(2016, 1, 1), LocalDate.of(2016, 1, 1)),
                Arguments.of(2017, LocalDate.of(2017, 1, 1), LocalDate.of(2017, 1, 2)),
                Arguments.of(2018, LocalDate.of(2018, 1, 1), LocalDate.of(2018, 1, 1)),
                Arguments.of(2019, LocalDate.of(2019, 1, 1), LocalDate.of(2019, 1, 1)),
                Arguments.of(2020, LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 1)),
                Arguments.of(2021, LocalDate.of(2021, 1, 1), LocalDate.of(2021, 1, 1)),
                Arguments.of(2022, LocalDate.of(2022, 1, 1), LocalDate.of(2022, 1, 1)),
                Arguments.of(2023, LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 2)));
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("New Year's Day", USHolidays.NEW_YEARS_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("newYearsDayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.NEW_YEARS_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.NEW_YEARS_DAY.isHoliday(holiday));
        assertFalse(USHolidays.NEW_YEARS_DAY.isHoliday(holiday.plusDays(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("newYearsDayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.NEW_YEARS_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.NEW_YEARS_DAY.isObserved(observed));
        assertFalse(USHolidays.NEW_YEARS_DAY.isObserved(observed.plusDays(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("newYearsDayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.NEW_YEARS_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("newYearsDayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.NEW_YEARS_DAY.observedDateForYear(year));
    }
}
