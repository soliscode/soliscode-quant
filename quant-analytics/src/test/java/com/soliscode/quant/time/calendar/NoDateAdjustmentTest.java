/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Test for NoDateAdjustment class")
public final class NoDateAdjustmentTest {

    public static Stream<Arguments> testDataProvider() {
        return Stream.of(
            //           Unadjusted Date    Adjusted Date
            Arguments.of(date(2023,  4,  7),  date(2023,  4,  7), "Non-Holiday Weekday"),
            Arguments.of(date(2023,  4,  8),  date(2023,  4,  8), "Saturday, normal weekend"),
            Arguments.of(date(2023,  4,  9),  date(2023,  4,  9), "Sunday, normal weekend"),
            Arguments.of(date(2023,  2, 18),  date(2023,  2, 18), "Saturday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 19),  date(2023,  2, 19), "Sunday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 20),  date(2023,  2, 20), "Monday Holiday"),
            Arguments.of(date(2023,  7,  4),  date(2023,  7,  4), "Mid-Week Holiday"),
            Arguments.of(date(2020, 12, 25),  date(2020, 12, 25), "Friday Holiday"),
            Arguments.of(date(2020, 12, 26),  date(2020, 12, 26), "Saturday, After Friday Holiday"),
            Arguments.of(date(2020, 12, 27),  date(2020, 12, 27), "Sunday, After Friday Holiday"),
            Arguments.of(date(2023,  4, 30),  date(2023,  4, 30), "Sunday, Last Day Of Month"),
            Arguments.of(date(2022,  7, 30),  date(2022,  7, 30), "Saturday, Second-To-Last Day Of Month"),
            Arguments.of(date(2023,  4,  1),  date(2023,  4,  1), "Saturday, First Day Of Month"),
            Arguments.of(date(2023,  4,  2),  date(2023,  4,  2), "Sunday, Second Day Of Month")
        );
    }

    @ParameterizedTest(name = "for {0} [{2}]")
    @MethodSource("testDataProvider")
    public void testAdjust(final LocalDate paymentDate, final LocalDate adjustedDate, final String description) {
        assertThat(DateAdjustments.NONE.adjust(paymentDate, Calendars.SIFMA_US)).isEqualTo(adjustedDate);
    }

    @Test
    public void testGetName() {
        assertThat(DateAdjustments.NONE.getName()).isEqualTo("None");
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        assertThat(DateAdjustments.NONE.equals("Nearest")).isFalse();
        assertThat(DateAdjustments.NONE.equals(DateAdjustments.NONE)).isTrue();
        assertThat(DateAdjustments.NONE.equals(DateAdjustments.FOLLOWING)).isFalse();
        assertThat(DateAdjustments.NONE.equals(DateAdjustments.MODIFIED_FOLLOWING)).isFalse();
        assertThat(DateAdjustments.NONE.equals(DateAdjustments.PRECEDING)).isFalse();
        assertThat(DateAdjustments.NONE.equals(DateAdjustments.MODIFIED_PRECEDING)).isFalse();
        assertThat(DateAdjustments.NONE.equals(DateAdjustments.NEAREST)).isFalse();
    }

    @Test
    public void testHashCode() {
        int hashCode = DateAdjustments.NONE.hashCode();
        assertThat(DateAdjustments.FOLLOWING.hashCode()).isNotEqualTo(hashCode);
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.hashCode()).isNotEqualTo(hashCode);
        assertThat(DateAdjustments.PRECEDING.hashCode()).isNotEqualTo(hashCode);
        assertThat(DateAdjustments.MODIFIED_PRECEDING.hashCode()).isNotEqualTo(hashCode);
        assertThat(DateAdjustments.NEAREST.hashCode()).isNotEqualTo(hashCode);
        assertThat(DateAdjustments.NONE.hashCode()).isEqualTo(hashCode);  // Check for stability
    }

    @Test
    @DisplayName("DateAdjustments.NONE is the one instance")
    public void noneIsTheInstance() {
        assertThat(DateAdjustments.NONE).isSameAs(NoDateAdjustment.INSTANCE);
    }

    @Test
    @DisplayName("moving by a period alone passes DateAdjustments.NONE itself to an override of the adjusting move")
    public void moveForwardPassesNone() {
        final List<DateAdjustment> received = new ArrayList<>();
        final Calendar overriding = new AbstractCalendar("overriding") {
            @Override
            public List<Holiday> getHolidays() {
                return List.of();
            }

            @Override
            public LocalDate moveForward(final LocalDate date, final Period period, final DateAdjustment adjuster) {
                received.add(adjuster);
                return adjuster == DateAdjustments.NONE ? date.plus(period) : date;
            }
        };
        // Saturday 2023-04-01 plus one week is Saturday 2023-04-08, left as it is.
        assertThat(overriding.moveForward(date(2023, 4, 1), Period.ofWeeks(1))).isEqualTo(date(2023, 4, 8));
        assertThat(received).hasSize(1);
        assertThat(received.get(0)).isSameAs(DateAdjustments.NONE);
    }

    @Test
    public void testToString() {
        String string = DateAdjustments.NONE.toString();
        assertThat(string).contains(NoDateAdjustment.class.getSimpleName());
    }
}
