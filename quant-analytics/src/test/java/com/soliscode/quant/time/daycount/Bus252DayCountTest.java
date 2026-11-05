/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.time.daycount;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendars;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// Business/252: business days from the start date, included, to the end date, excluded, over 252 (ANBIMA). The
/// expected figures are hand counts of the business days, shown in each test.
@DisplayName("Test for Bus252DayCount")
class Bus252DayCountTest {

    private static final double TOLERANCE = 1e-15;

    @Test
    @DisplayName("counts weekdays on a calendar of weekends only")
    void weekendsOnly() {
        // Monday 2024-01-01 to Monday 2024-01-15: two full weeks, 10 weekdays.
        assertThat(DayCounts.BUS_252.daysBetween(date(2024, 1, 1), date(2024, 1, 15))).isEqualTo(10);
        assertThat(DayCounts.BUS_252.yearFraction(date(2024, 1, 1), date(2024, 1, 15)))
            .isCloseTo(10 / 252.0, within(TOLERANCE));
        // Saturday to Monday: no business day; Friday to Saturday: one (the Friday, included).
        assertThat(DayCounts.BUS_252.daysBetween(date(2024, 1, 6), date(2024, 1, 8))).isZero();
        assertThat(DayCounts.BUS_252.daysBetween(date(2024, 1, 5), date(2024, 1, 6))).isEqualTo(1);
        assertThat(DayCounts.BUS_252.daysBetween(date(2024, 1, 15), date(2024, 1, 1))).isEqualTo(-10);
    }

    @Test
    @DisplayName("leaves out the calendar's holidays")
    void withHolidays() {
        final Bus252DayCount sifma = DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US);
        // 2024-01-01 is New Year's Day and 2024-01-15 Martin Luther King Jr. Day (SIFMA 2024 schedule):
        // the 10 weekdays from 2024-01-01 to 2024-01-15 less New Year's Day = 9; MLK Day is the end date, excluded.
        assertThat(sifma.daysBetween(date(2024, 1, 1), date(2024, 1, 15))).isEqualTo(9);
        assertThat(sifma.daysBetween(date(2024, 1, 1), date(2024, 1, 16))).isEqualTo(9);
        assertThat(sifma.yearFraction(date(2024, 1, 1), date(2024, 1, 16), date(2024, 1, 1), date(2024, 7, 1)))
            .isCloseTo(9 / 252.0, within(TOLERANCE));
    }

    @Test
    void addYearFractionCountsBusinessDays() {
        // 10 business days after Monday 2024-01-01 on weekends only is Monday 2024-01-15.
        assertThat(DayCounts.BUS_252.addYearFraction(date(2024, 1, 1), 10 / 252.0)).isEqualTo(date(2024, 1, 15));
    }

    @Test
    void equalityFollowsTheCalendar() {
        assertThat(DayCounts.BUS_252).isEqualTo(new Bus252DayCount(Calendars.WEEKENDS_ONLY))
            .hasSameHashCodeAs(new Bus252DayCount(Calendars.WEEKENDS_ONLY))
            .isNotEqualTo(DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US));
        assertThat(DayCounts.BUS_252.getCalendar()).isEqualTo(Calendars.WEEKENDS_ONLY);
        assertThat(DayCounts.BUS_252.name()).isEqualTo("Bus/252");
    }
}
