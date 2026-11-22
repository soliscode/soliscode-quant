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

@DisplayName("Test for MartinLutherKingsBirthday class")
public final class MartinLutherKingsBirthdayTest {

    public static Stream<Arguments> martinLutherKingsBirthdayDayData() {
        return Stream.of(
            //           year  holiday                    observed
            Arguments.of(2015, LocalDate.of(2015, 1, 19), LocalDate.of(2015, 1, 19)),
            Arguments.of(2016, LocalDate.of(2016, 1, 18), LocalDate.of(2016, 1, 18)),
            Arguments.of(2017, LocalDate.of(2017, 1, 16), LocalDate.of(2017, 1, 16)),
            Arguments.of(2018, LocalDate.of(2018, 1, 15), LocalDate.of(2018, 1, 15)),
            Arguments.of(2019, LocalDate.of(2019, 1, 21), LocalDate.of(2019, 1, 21)),
            Arguments.of(2020, LocalDate.of(2020, 1, 20), LocalDate.of(2020, 1, 20)),
            Arguments.of(2021, LocalDate.of(2021, 1, 18), LocalDate.of(2021, 1, 18)),
            Arguments.of(2022, LocalDate.of(2022, 1, 17), LocalDate.of(2022, 1, 17)),
            Arguments.of(2023, LocalDate.of(2023, 1, 16), LocalDate.of(2023, 1, 16))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Martin Luther King's Birthday", USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("martinLutherKingsBirthdayDayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isHoliday(holiday));
        assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("martinLutherKingsBirthdayDayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isObserved(observed));
        assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isObserved(observed.plusDays(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("martinLutherKingsBirthdayDayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("martinLutherKingsBirthdayDayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.observedDateForYear(year));
    }

    @DisplayName(" works for years before 1983")
    @Test
    void testNoHolidayBefore1983() {
        for (int i = 1; i < 10; i++) {
            assertFalse(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY.isHoliday(LocalDate.of(1982 - i, 1, 15)));
        }
    }
}
