/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.adjust;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.calendar.catalog.Calendars;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for PrecedingBusinessDay")
public class PrecedingBusinessDayTest {

    public static Stream<Arguments> testDataProvider() {
        return Stream.of(
            Arguments.of(date(2023,  4, 14), date(2023,   4, 14), date(2023,   4, 14),
                         "Non-Holiday Weekday"),
            Arguments.of(date(2023,  4, 15), date(2023,   4, 14), date(2023,   4, 14),
                         "Saturday, normal weekend"),
            Arguments.of(date(2023,  4, 16), date(2023,   4, 14), date(2023,   4, 14),
                         "Sunday, normal weekend"),
            Arguments.of(date(2023,  2, 18), date(2023,   2, 17), date(2023,   2, 17),
                         "Saturday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 19), date(2023,   2, 17), date(2023,   2, 17),
                         "Sunday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 20), date(2023,   2, 17), date(2023,   2, 17),
                         "Monday Holiday"),
            Arguments.of(date(2023,  7,  4), date(2023,   7,  3), date(2023,   7,  3),
                         "Mid-Week Holiday"),
            Arguments.of(date(2020, 12, 25), date(2020,  12, 24), date(2020,  12, 24),
                         "Friday Holiday"),
            Arguments.of(date(2020, 12, 26), date(2020,  12, 24), date(2020,  12, 24),
                         "Saturday, After Friday Holiday"),
            Arguments.of(date(2020, 12, 27), date(2020,  12, 24), date(2020,  12, 24),
                         "Sunday, After Friday Holiday"),
            Arguments.of(date(2023,  4, 30), date(2023,   4, 28), date(2023,   4, 28),
                         "Sunday, Last Day Of Month"),
            Arguments.of(date(2022,  7, 30), date(2022,   7, 29), date(2022,   7, 29),
                         "Saturday, Second-To-Last Day Of Month"),
            Arguments.of(date(2023,  4,  1), date(2023,   3, 31), date(2023,   4,  3),
                         "Saturday, First Day Of Month"),
            Arguments.of(date(2023,  4,  2), date(2023,   3, 31), date(2023,   4,  3),
                         "Sunday, Second Day Of Month")
        );
    }

    @ParameterizedTest(name = "for {0} [{2}]")
    @MethodSource("testDataProvider")
    public void testAdjust(final LocalDate paymentDate, final LocalDate adjustedDate, final LocalDate modAdjDate,
            final String description) {
        assertEquals(adjustedDate, DateAdjustments.PRECEDING.adjust(paymentDate, Calendars.SIFMA_US));
        assertEquals(modAdjDate, DateAdjustments.MODIFIED_PRECEDING.adjust(paymentDate, Calendars.SIFMA_US));
    }

    @Test
    public void testGetName() {
        assertEquals("Preceding", DateAdjustments.PRECEDING.getName());
        assertEquals("Modified Preceding", DateAdjustments.MODIFIED_PRECEDING.getName());
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        assertThat(DateAdjustments.PRECEDING.equals("Preceding")).isFalse();
        assertThat(DateAdjustments.PRECEDING.equals(DateAdjustments.PRECEDING)).isTrue();
        assertThat(DateAdjustments.PRECEDING.equals(new PrecedingBusinessDay(false))).isTrue();
        assertThat(DateAdjustments.MODIFIED_PRECEDING.equals(DateAdjustments.MODIFIED_PRECEDING)).isTrue();
        assertThat(DateAdjustments.MODIFIED_PRECEDING.equals(new PrecedingBusinessDay(true))).isTrue();
        assertThat(DateAdjustments.PRECEDING.equals(DateAdjustments.MODIFIED_PRECEDING)).isFalse();
        assertThat(DateAdjustments.MODIFIED_PRECEDING.equals(DateAdjustments.PRECEDING)).isFalse();
    }

    @Test
    public void testHashCode() {
        assertThat(DateAdjustments.PRECEDING.hashCode()).isNotEqualTo(DateAdjustments.MODIFIED_PRECEDING.hashCode());
        assertThat(DateAdjustments.PRECEDING.hashCode()).isNotEqualTo(DateAdjustments.FOLLOWING.hashCode());
        assertThat(DateAdjustments.PRECEDING.hashCode()).isNotEqualTo(DateAdjustments.MODIFIED_FOLLOWING.hashCode());
        assertThat(DateAdjustments.PRECEDING.hashCode()).isNotEqualTo(DateAdjustments.NEAREST.hashCode());
        assertThat(DateAdjustments.PRECEDING.hashCode()).isNotEqualTo(DateAdjustments.NONE.hashCode());
    }

    @Test
    public void testToString() {
        String string = DateAdjustments.PRECEDING.toString();
        assertThat(string).contains(PrecedingBusinessDay.class.getSimpleName());
        assertThat(string).contains(String.valueOf(false));

        String string2 = DateAdjustments.MODIFIED_PRECEDING.toString();
        assertThat(string2).contains(PrecedingBusinessDay.class.getSimpleName());
        assertThat(string2).contains(String.valueOf(true));
    }

    @Test
    @DisplayName("Modified Preceding on the first day of a calendar's years asks nothing of the year before")
    public void modifiedPrecedingAtTheFirstCoveredDay() {
        // TARGET is closed on New Year's Day (the ECB's 1999 closing days), and its years start in 1999: Friday
        // 1 January 1999 adjusts forward to Monday the 4th.
        assertThat(DateAdjustments.MODIFIED_PRECEDING.adjust(date(1999, 1, 1), Calendars.TARGET))
                .isEqualTo(date(1999, 1, 4));
    }
}
