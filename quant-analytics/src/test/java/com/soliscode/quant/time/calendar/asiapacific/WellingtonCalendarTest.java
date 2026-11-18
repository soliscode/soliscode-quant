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
package com.soliscode.quant.time.calendar.asiapacific;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

/// The Wellington calendar against Employment New Zealand's lists.
@DisplayName("Tests for WellingtonCalendar")
class WellingtonCalendarTest {

    private final Calendar calendar = new WellingtonCalendar();

    /// Employment New Zealand, *Public holidays and anniversary dates* and *Previous years' public holidays and
    /// anniversary dates* (`https://www.employment.govt.nz/leave-and-holidays/public-holidays/`, fetched 17 November
    /// 2026): the national holidays, with Queen Elizabeth II Memorial Day in 2022, and Wellington Anniversary Day.
    @Test
    @DisplayName("has the weekday holidays Employment New Zealand publishes for 2021 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-04", "2021-01-25", "2021-02-08", "2021-04-02",
            "2021-04-05", "2021-04-26", "2021-06-07", "2021-10-25", "2021-12-27", "2021-12-28");
        assertWeekdayHolidays(calendar, 2022, "2022-01-03", "2022-01-04", "2022-01-24", "2022-02-07", "2022-04-15",
            "2022-04-18", "2022-04-25", "2022-06-06", "2022-06-24", "2022-09-26", "2022-10-24", "2022-12-26",
            "2022-12-27");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-03", "2023-01-23", "2023-02-06", "2023-04-07",
            "2023-04-10", "2023-04-25", "2023-06-05", "2023-07-14", "2023-10-23", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-01-02", "2024-01-22", "2024-02-06", "2024-03-29",
            "2024-04-01", "2024-04-25", "2024-06-03", "2024-06-28", "2024-10-28", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-02", "2025-01-20", "2025-02-06", "2025-04-18",
            "2025-04-21", "2025-04-25", "2025-06-02", "2025-06-20", "2025-10-27", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-02", "2026-01-19", "2026-02-06", "2026-04-03",
            "2026-04-06", "2026-04-27", "2026-06-01", "2026-07-10", "2026-10-26", "2026-12-25", "2026-12-28");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-04", "2027-01-25", "2027-02-08", "2027-03-26",
            "2027-03-29", "2027-04-26", "2027-06-07", "2027-06-25", "2027-10-25", "2027-12-27", "2027-12-28");
    }

    @Test
    @DisplayName("covers 2014 to 2052, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2014, 2052));
    }

    @Test
    @DisplayName("does not close on Auckland's anniversary day")
    void otherAnniversary() {
        // Auckland Anniversary Day 2026, Monday 26 January, is a business day in Wellington.
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 1, 26))).isTrue();
    }

    /// Matariki, the last of the Act's table: Friday 21 June 2052 (MBIE, *Matariki Dates 2022 - 2052*).
    @Test
    @DisplayName("has Matariki to 2052")
    void matariki() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2052, 6, 21))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2035, 6, 29))).isFalse();
    }
}
