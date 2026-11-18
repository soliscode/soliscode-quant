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
package com.soliscode.quant.time.calendar;

import java.util.Arrays;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

/// The checks of [CalendarTestSupport] fail when a calendar differs from its source.
@DisplayName("Tests for CalendarTestSupport")
class CalendarTestSupportTest {

    /// The Federal Reserve's 2024 holidays, all on weekdays (Federal Reserve Financial Services, *Holiday
    /// Schedules*): New Year's Day, King's and Washington's Birthdays, Memorial Day, Juneteenth, Independence Day,
    /// Labor Day, Columbus Day, Veterans Day, Thanksgiving and Christmas.
    private static final String[] FED_2024 = {"2024-01-01", "2024-01-15", "2024-02-19", "2024-05-27", "2024-06-19",
        "2024-07-04", "2024-09-02", "2024-10-14", "2024-11-11", "2024-11-28", "2024-12-25"};

    @Test
    @DisplayName("passes for a calendar's exact weekday holidays, and fails for one missing or one added")
    void weekdayHolidays() {
        final Calendar fed = Calendars.US_FEDERAL_RESERVE;
        assertThatNoException().isThrownBy(() -> assertWeekdayHolidays(fed, 2024, FED_2024));
        final String[] missing = Arrays.copyOf(FED_2024, FED_2024.length - 1);
        assertThatExceptionOfType(AssertionError.class).isThrownBy(() -> assertWeekdayHolidays(fed, 2024, missing));
        final String[] added = Arrays.copyOf(FED_2024, FED_2024.length + 1);
        added[FED_2024.length] = "2024-12-24";
        assertThatExceptionOfType(AssertionError.class).isThrownBy(() -> assertWeekdayHolidays(fed, 2024, added));
        assertThatExceptionOfType(AssertionError.class)
            .isThrownBy(() -> assertWeekdayHolidays(fed, 2024, "2024-01-06"));
    }

    @Test
    @DisplayName("fails for years a calendar does not cover")
    void coveredYears() {
        assertThatNoException().isThrownBy(() -> assertCoveredYears(Calendars.SIFMA_US, new YearRange(1901, 2199)));
        assertThatExceptionOfType(AssertionError.class)
            .isThrownBy(() -> assertCoveredYears(Calendars.SIFMA_US, new YearRange(1902, 2199)));
    }
}
