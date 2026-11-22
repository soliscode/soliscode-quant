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

/**
 * Tests for {@link IndependenceDay}.
 *
 * <p>The expected dates follow the federal rule. Independence Day, July 4, is a legal public holiday under
 * 5 U.S.C. § 6103(a). A holiday that falls on a Saturday is observed on the Friday before (5 U.S.C. § 6103(b)(1)).
 * One that falls on a Sunday is observed on the next workday (Executive Order 11582, section 3(a)), which is the
 * Monday for a Monday-to-Friday week. OPM's federal holiday schedules list the observed dates for 2015 and 2020 as
 * Friday, July 3. SIFMA's U.S. holiday archive lists full closes on Friday 2020-07-03 and Monday 2021-07-05.
 *
 * @see <a href="https://www.law.cornell.edu/uscode/text/5/6103">5 U.S.C. § 6103</a>
 * @see <a href="https://www.opm.gov/policy-data-oversight/pay-leave/federal-holidays/">OPM: Federal Holidays</a>
 * @see <a href="https://www.sifma.org/resources/general/us-holiday-archive/">SIFMA: U.S. Holiday Archive</a>
 */
@DisplayName("Test for IndependenceDay class")
public final class IndependenceDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
                // year holiday observed
                Arguments.of(2015, LocalDate.of(2015, 7, 4), LocalDate.of(2015, 7, 3)),
                Arguments.of(2016, LocalDate.of(2016, 7, 4), LocalDate.of(2016, 7, 4)),
                Arguments.of(2017, LocalDate.of(2017, 7, 4), LocalDate.of(2017, 7, 4)),
                Arguments.of(2018, LocalDate.of(2018, 7, 4), LocalDate.of(2018, 7, 4)),
                Arguments.of(2019, LocalDate.of(2019, 7, 4), LocalDate.of(2019, 7, 4)),
                Arguments.of(2020, LocalDate.of(2020, 7, 4), LocalDate.of(2020, 7, 3)),
                Arguments.of(2021, LocalDate.of(2021, 7, 4), LocalDate.of(2021, 7, 5)),
                Arguments.of(2022, LocalDate.of(2022, 7, 4), LocalDate.of(2022, 7, 4)),
                Arguments.of(2023, LocalDate.of(2023, 7, 4), LocalDate.of(2023, 7, 4)));
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Independence Day", USHolidays.INDEPENDENCE_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.INDEPENDENCE_DAY.isObserved(observed));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.INDEPENDENCE_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.INDEPENDENCE_DAY.observedDateForYear(year));
    }
}
