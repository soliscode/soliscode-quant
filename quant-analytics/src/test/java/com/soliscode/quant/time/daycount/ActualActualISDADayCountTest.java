/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// Actual/Actual (ISDA), 2006 ISDA Definitions Section 4.16(b). The expected figures are the "ISDA" column of
/// ISDA, *EMU and Market Conventions: Recent Developments* (1998), the Actual/Actual examples.
@DisplayName("Test for ActualActualISDADayCount")
class ActualActualISDADayCountTest {

    /** Tolerance used for year fraction comparisons. */
    private static final double TOLERANCE = 0.000001;

    /** The singleton day counter instance to use for the tests. */
    private DayCount counter = DayCounts.ACTUAL_ACTUAL_ISDA;

    public static Stream<Arguments> testDataProvider() {
        return Stream.of(
            Arguments.of(date(2003, 11, 1), date(2004, 5, 1),  182,  0.497724),
            Arguments.of(date(1999, 2, 1),  date(1999, 7, 1),  150,  0.410958),
            Arguments.of(date(1999, 7, 1),  date(2000, 7, 1),  366,  1.001377),
            Arguments.of(date(2002, 8, 15), date(2003, 7, 15), 334,  0.915068),
            Arguments.of(date(2003, 7, 15), date(2004, 1, 15), 184,  0.504004),
            Arguments.of(date(1999, 7, 30), date(2000, 1, 30), 184,  0.503892),
            Arguments.of(date(2000, 1, 30), date(2000, 6, 30), 152,  0.415300)
        );
    }

    @Test
    @DisplayName("Test hash code generation")
    public void testHashCode() {
        assertThat(counter.hashCode()).isEqualTo(counter.hashCode());
        assertThat(counter.hashCode()).isNotEqualTo(DayCounts.THIRTY_360_ISDA.hashCode());
        assertThat(counter.hashCode()).isNotEqualTo(DayCounts.THIRTY_360_PSA.hashCode());
    }

    @ParameterizedTest(name = "for {0} to {1}")
    @MethodSource("testDataProvider")
    public void testYearFraction(final LocalDate startDate, final LocalDate endDate, final int days,
            final double yearFraction) {
        assertEquals(yearFraction, counter.yearFraction(startDate, endDate), TOLERANCE);
        assertEquals(-yearFraction, counter.yearFraction(endDate, startDate), TOLERANCE);
        assertEquals(yearFraction, counter.yearFraction(startDate, endDate, startDate, endDate), TOLERANCE);
        assertEquals(-yearFraction, counter.yearFraction(endDate, startDate, endDate, startDate), TOLERANCE);
    }

    @ParameterizedTest(name = "for {0} to {1}")
    @MethodSource("testDataProvider")
    public void testDaysBetween(final LocalDate startDate, final LocalDate endDate, final int days,
            final double yearFraction) {
        assertEquals(days, counter.daysBetween(startDate, endDate));
        assertEquals(-days, counter.daysBetween(endDate, startDate));
    }

    @ParameterizedTest(name = "{index}: {0} + {3} = {1}")
    @MethodSource("testDataProvider")
    public void testAddYearFraction(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertThat(counter.addYearFraction(firstDate, yearFraction)).isEqualTo(secondDate);
        assertThat(counter.addYearFraction(secondDate, -yearFraction)).isEqualTo(firstDate);
    }

    @Test
    public void testName() {
        assertThat(counter.name()).isEqualTo("Actual/Actual (ISDA)");
        assertThat(counter).isEqualTo(new ActualActualISDADayCount()).isNotEqualTo(DayCounts.ACTUAL_ACTUAL_ICMA);
    }
}
