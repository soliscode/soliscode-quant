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

public final class WashingtonsBirthdayTest {

    public static Stream<Arguments> presidentsDayData() {
        return Stream.of(
            //           year  holiday                    observed
            Arguments.of(2015, LocalDate.of(2015, 2, 16), LocalDate.of(2015, 2, 16)),
            Arguments.of(2016, LocalDate.of(2016, 2, 15), LocalDate.of(2016, 2, 15)),
            Arguments.of(2017, LocalDate.of(2017, 2, 20), LocalDate.of(2017, 2, 20)),
            Arguments.of(2018, LocalDate.of(2018, 2, 19), LocalDate.of(2018, 2, 19)),
            Arguments.of(2019, LocalDate.of(2019, 2, 18), LocalDate.of(2019, 2, 18)),
            Arguments.of(2020, LocalDate.of(2020, 2, 17), LocalDate.of(2020, 2, 17)),
            Arguments.of(2021, LocalDate.of(2021, 2, 15), LocalDate.of(2021, 2, 15)),
            Arguments.of(2022, LocalDate.of(2022, 2, 21), LocalDate.of(2022, 2, 21)),
            Arguments.of(2023, LocalDate.of(2023, 2, 20), LocalDate.of(2023, 2, 20))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("President's Day", USHolidays.WASHINGTONS_BIRTHDAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("presidentsDayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.WASHINGTONS_BIRTHDAY.isHoliday(holiday));
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("presidentsDayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.WASHINGTONS_BIRTHDAY.isObserved(observed));
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.WASHINGTONS_BIRTHDAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("presidentsDayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.WASHINGTONS_BIRTHDAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("presidentsDayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.WASHINGTONS_BIRTHDAY.observedDateForYear(year));
    }
}
