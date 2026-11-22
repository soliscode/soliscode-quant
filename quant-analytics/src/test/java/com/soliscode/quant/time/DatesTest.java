/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for Dates")
public class DatesTest {

    public static Stream<Arguments> testCaseProvider() {
        return Stream.of(
            //           Date1,                     Date2,
            //           Min                        Max
            Arguments.of(LocalDate.of(2023, 3, 1),  LocalDate.of(2023, 3, 15),
                         LocalDate.of(2023, 3, 1),  LocalDate.of(2023, 3, 15)),
            Arguments.of(LocalDate.of(2023, 3, 7),  LocalDate.of(2023, 2, 27),
                         LocalDate.of(2023, 2, 27), LocalDate.of(2023, 3, 7))
        );
    }

    @ParameterizedTest(name = "{index} => min {0}, {1} = {2}")
    @MethodSource("testCaseProvider")
    public void testMin(final LocalDate date1, final LocalDate date2, final LocalDate minDate,
            final LocalDate maxDate) {
        assertEquals(minDate, Dates.min(date1, date2));
    }

    @ParameterizedTest(name = "{index} => max {0}, {1} = {3}")
    @MethodSource("testCaseProvider")
    public void testMax(final LocalDate date1, final LocalDate date2, final LocalDate minDate,
            final LocalDate maxDate) {
        assertEquals(maxDate, Dates.max(date1, date2));
    }

    @ParameterizedTest(name = "{index} => min {0}, {1} = {2}")
    @MethodSource("testCaseProvider")
    public void testMinFromArray(final LocalDate date1, final LocalDate date2, final LocalDate minDate,
            final LocalDate maxDate) {
        LocalDate[] dates = {date1, date2};
        assertEquals(minDate, Dates.min(dates));
    }

    @Test
    public void testMinFromEmptyArray() {
        assertThrows(IllegalArgumentException.class, () ->
            Dates.min(new LocalDate[]{})
        );
    }

    @ParameterizedTest(name = "{index} => min {0}, {1} = {2}")
    @MethodSource("testCaseProvider")
    public void testMaxFromArray(final LocalDate date1, final LocalDate date2, final LocalDate minDate,
            final LocalDate maxDate) {
        LocalDate[] dates = {date1, date2};
        assertEquals(maxDate, Dates.max(dates));
    }

    @Test
    public void testMaxFromEmptyArray() {
        assertThrows(IllegalArgumentException.class, () ->
            Dates.max(new LocalDate[]{})
        );
    }
}
