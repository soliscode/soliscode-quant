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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests for NearestBusinessDay")
public class NearestBusinessDayTest {

    public static Stream<Arguments> testDataProvider() {
        return Stream.of(
            //           Unadjusted Date    Adjusted Date
            Arguments.of(date(2023,  4, 14),  date(2023,  4, 14), "Non-Holiday Weekday"),
            Arguments.of(date(2023,  4, 15),  date(2023,  4, 14), "Saturday, normal weekend"),
            Arguments.of(date(2023,  4, 16),  date(2023,  4, 17), "Sunday, normal weekend"),
            Arguments.of(date(2023,  2, 18),  date(2023,  2, 17), "Saturday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 19),  date(2023,  2, 21), "Sunday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 20),  date(2023,  2, 21), "Monday Holiday"),
            Arguments.of(date(2023,  7,  4),  date(2023,  7,  3), "Mid-Week Holiday"),
            Arguments.of(date(2020, 12, 25),  date(2020, 12, 24), "Friday Holiday"),
            Arguments.of(date(2020, 12, 26),  date(2020, 12, 24), "Saturday, After Friday Holiday"),
            Arguments.of(date(2020, 12, 27),  date(2020, 12, 28), "Sunday, After Friday Holiday"),
            Arguments.of(date(2023,  4, 30),  date(2023,  5,  1), "Sunday, Last Day Of Month"),
            Arguments.of(date(2022,  7, 30),  date(2022,  7, 29), "Saturday, Second-To-Last Day Of Month"),
            Arguments.of(date(2023,  4,  1),  date(2023,  3, 31), "Saturday, First Day Of Month"),
            Arguments.of(date(2023,  4,  2),  date(2023,  4,  3), "Sunday, Second Day Of Month")
        );
    }

    @ParameterizedTest(name = "for {0} [{2}]")
    @MethodSource("testDataProvider")
    public void testAdjust(final LocalDate paymentDate, final LocalDate adjustedDate, final String description) {
        assertEquals(adjustedDate, DateAdjustments.NEAREST.adjust(paymentDate, Calendars.SIFMA_US));
    }

    @Test
    public void testGetName() {
        assertEquals("Nearest", DateAdjustments.NEAREST.getName());
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        assertFalse(DateAdjustments.NEAREST.equals("Nearest"));
        assertTrue(DateAdjustments.NEAREST.equals(DateAdjustments.NEAREST));
        assertFalse(DateAdjustments.NEAREST.equals(DateAdjustments.FOLLOWING));
        assertFalse(DateAdjustments.NEAREST.equals(DateAdjustments.MODIFIED_FOLLOWING));
        assertFalse(DateAdjustments.NEAREST.equals(DateAdjustments.PRECEDING));
        assertFalse(DateAdjustments.NEAREST.equals(DateAdjustments.MODIFIED_PRECEDING));
        assertFalse(DateAdjustments.NEAREST.equals(DateAdjustments.NONE));
    }

    @Test
    public void testHashCode() {
        int hashCode = DateAdjustments.NEAREST.hashCode();
        assertNotEquals(hashCode, DateAdjustments.FOLLOWING.hashCode());
        assertNotEquals(hashCode, DateAdjustments.MODIFIED_FOLLOWING.hashCode());
        assertNotEquals(hashCode, DateAdjustments.PRECEDING.hashCode());
        assertNotEquals(hashCode, DateAdjustments.MODIFIED_PRECEDING.hashCode());
        assertNotEquals(hashCode, DateAdjustments.NONE.hashCode());

        assertEquals(hashCode, DateAdjustments.NEAREST.hashCode());  // Check for stability
    }

    @Test
    public void testToString() {
        String string = DateAdjustments.NEAREST.toString();
        assertThat(string).contains(NearestBusinessDay.class.getSimpleName());
    }
}
