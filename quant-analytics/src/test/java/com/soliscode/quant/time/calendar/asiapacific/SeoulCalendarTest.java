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

/// The Seoul calendar against KASI's 월력요항 data and the Government's announcements.
@DisplayName("Tests for SeoulCalendar")
class SeoulCalendarTest {

    private final Calendar calendar = new SeoulCalendar();

    /// KASI's *월력요항* data (`https://astro.kasi.re.kr/life/post/calendarData?year=YYYY`, fetched 17 November
    /// 2026), with 1 May, the substitute of 29 May 2023 (MPM, 2 May 2023), the temporary holidays of 2 October 2023
    /// (State Council, 5 September 2023), 1 October 2024 and 27 January 2025, the presidential election of 3 June
    /// 2025, and the holidays of 1 May and 17 July 2026 (MPM, 29 April 2026).
    @Test
    @DisplayName("has the weekday bank holidays of 2021 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-02-11", "2021-02-12", "2021-03-01", "2021-05-05",
            "2021-05-19", "2021-08-16", "2021-09-20", "2021-09-21", "2021-09-22", "2021-10-04", "2021-10-11");
        assertWeekdayHolidays(calendar, 2022, "2022-01-31", "2022-02-01", "2022-02-02", "2022-03-01", "2022-03-09",
            "2022-05-05", "2022-06-01", "2022-06-06", "2022-08-15", "2022-09-09", "2022-09-12", "2022-10-03",
            "2022-10-10");
        assertWeekdayHolidays(calendar, 2023, "2023-01-23", "2023-01-24", "2023-03-01", "2023-05-01", "2023-05-05",
            "2023-05-29", "2023-06-06", "2023-08-15", "2023-09-28", "2023-09-29", "2023-10-02", "2023-10-03",
            "2023-10-09", "2023-12-25");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-02-09", "2024-02-12", "2024-03-01", "2024-04-10",
            "2024-05-01", "2024-05-06", "2024-05-15", "2024-06-06", "2024-08-15", "2024-09-16", "2024-09-17",
            "2024-09-18", "2024-10-01", "2024-10-03", "2024-10-09", "2024-12-25");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-27", "2025-01-28", "2025-01-29", "2025-01-30",
            "2025-03-03", "2025-05-01", "2025-05-05", "2025-05-06", "2025-06-03", "2025-06-06", "2025-08-15",
            "2025-10-03", "2025-10-06", "2025-10-07", "2025-10-08", "2025-10-09", "2025-12-25");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-02-16", "2026-02-17", "2026-02-18", "2026-03-02",
            "2026-05-01", "2026-05-05", "2026-05-25", "2026-06-03", "2026-07-17", "2026-08-17", "2026-09-24",
            "2026-09-25", "2026-10-05", "2026-10-09", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-02-08", "2027-02-09", "2027-03-01", "2027-05-03",
            "2027-05-05", "2027-05-13", "2027-07-19", "2027-08-16", "2027-09-14", "2027-09-15", "2027-09-16",
            "2027-10-04", "2027-10-11", "2027-12-27");
    }

    @Test
    @DisplayName("covers 2021 to 2027, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2021, 2027));
    }

    /// The banks open on 31 December, which the Korea Exchange closes.
    @Test
    @DisplayName("is open on 31 December")
    void newYearsEve() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 12, 31))).isTrue();
    }
}
