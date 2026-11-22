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

@DisplayName("Test for FollowingBusinessDay class")
public final class FollowingBusinessDayTest {

    public static Stream<Arguments> testDataProvider() {
        return Stream.of(
            Arguments.of(date(2023,  4, 14), date(2023,   4, 14), date(2023,   4, 14),
                         "Non-Holiday Weekday"),
            Arguments.of(date(2023,  4, 15), date(2023,   4, 17), date(2023,   4, 17),
                         "Saturday, normal weekend"),
            Arguments.of(date(2023,  4, 16), date(2023,   4, 17), date(2023,   4, 17),
                         "Sunday, normal weekend"),
            Arguments.of(date(2023,  4,  7), date(2023,   4, 10), date(2023,   4, 10),
                         "Good Friday, an early close that SIFMA says is not a settlement day"),
            Arguments.of(date(2023,  2, 18), date(2023,   2, 21), date(2023,   2, 21),
                         "Saturday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 19), date(2023,   2, 21), date(2023,   2, 21),
                         "Sunday, Before Monday Holiday"),
            Arguments.of(date(2023,  2, 20), date(2023,   2, 21), date(2023,   2, 21),
                         "Monday Holiday"),
            Arguments.of(date(2023,  7,  4), date(2023,   7,  5), date(2023,   7,  5),
                         "Mid-Week Holiday"),
            Arguments.of(date(2020, 12, 25), date(2020,  12, 28), date(2020,  12, 28),
                         "Friday Holiday"),
            Arguments.of(date(2020, 12, 26), date(2020,  12, 28), date(2020,  12, 28),
                         "Saturday, After Friday Holiday"),
            Arguments.of(date(2020, 12, 27), date(2020,  12, 28), date(2020,  12, 28),
                         "Sunday, After Friday Holiday"),
            Arguments.of(date(2023,  4, 30), date(2023,   5,  1), date(2023,   4, 28),
                         "Sunday, Last Day Of Month"),
            Arguments.of(date(2022,  7, 30), date(2022,   8,  1), date(2022,   7, 29),
                         "Saturday, Second-To-Last Day Of Month"),
            Arguments.of(date(2023,  4,  1), date(2023,   4,  3), date(2023,   4,  3),
                         "Saturday, First Day Of Month"),
            Arguments.of(date(2023,  4,  2), date(2023,   4,  3), date(2023,   4,  3),
                         "Sunday, Second Day Of Month")
        );
    }

    @ParameterizedTest(name = "for {0} [{2}]")
    @MethodSource("testDataProvider")
    public void testAdjust(final LocalDate paymentDate, final LocalDate adjustedDate, final LocalDate modAdjDate,
            final String description) {
        assertThat(DateAdjustments.FOLLOWING.adjust(paymentDate, Calendars.SIFMA_US)).isEqualTo(adjustedDate);
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.adjust(paymentDate, Calendars.SIFMA_US))
                .isEqualTo(modAdjDate);
    }

    @Test
    public void testGetName() {
        assertThat(DateAdjustments.FOLLOWING.getName()).isEqualTo("Following");
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.getName()).isEqualTo("Modified Following");
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        assertThat(DateAdjustments.FOLLOWING.equals("Following")).isFalse();
        assertThat(DateAdjustments.FOLLOWING.equals(DateAdjustments.FOLLOWING)).isTrue();
        assertThat(DateAdjustments.FOLLOWING.equals(new FollowingBusinessDay(false))).isTrue();
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.equals(DateAdjustments.MODIFIED_FOLLOWING)).isTrue();
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.equals(new FollowingBusinessDay(true))).isTrue();
        assertThat(DateAdjustments.FOLLOWING.equals(DateAdjustments.MODIFIED_FOLLOWING)).isFalse();
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.equals(DateAdjustments.FOLLOWING)).isFalse();
    }

    @Test
    public void testHashCode() {
        assertThat(DateAdjustments.FOLLOWING.hashCode()).isNotEqualTo(DateAdjustments.MODIFIED_FOLLOWING.hashCode());
        assertThat(DateAdjustments.FOLLOWING.hashCode()).isNotEqualTo(DateAdjustments.PRECEDING.hashCode());
        assertThat(DateAdjustments.FOLLOWING.hashCode()).isNotEqualTo(DateAdjustments.MODIFIED_PRECEDING.hashCode());
        assertThat(DateAdjustments.FOLLOWING.hashCode()).isNotEqualTo(DateAdjustments.NEAREST.hashCode());
        assertThat(DateAdjustments.FOLLOWING.hashCode()).isNotEqualTo(DateAdjustments.NONE.hashCode());
    }

    @Test
    public void testToString() {
        String string = DateAdjustments.FOLLOWING.toString();
        assertThat(string).contains(FollowingBusinessDay.class.getSimpleName());
        assertThat(string).contains(String.valueOf(false));

        String string2 = DateAdjustments.MODIFIED_FOLLOWING.toString();
        assertThat(string2).contains(FollowingBusinessDay.class.getSimpleName());
        assertThat(string2).contains(String.valueOf(true));
    }

    @Test
    @DisplayName("Modified Following on the last day of a calendar's years asks nothing of the year after")
    public void modifiedFollowingAtTheLastCoveredDay() {
        // 31 December is a closing day of Japan's banks (Banking Act Enforcement Order, Art. 5(1)(ii)), and Tokyo's
        // years end in 2099: Thursday 31 December 2099 adjusts back to Wednesday the 30th.
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.adjust(date(2099, 12, 31), Calendars.TOKYO))
                .isEqualTo(date(2099, 12, 30));
        assertThat(DateAdjustments.MODIFIED_FOLLOWING.adjust(date(2099, 12, 30), Calendars.TOKYO))
                .isEqualTo(date(2099, 12, 30));
    }
}
