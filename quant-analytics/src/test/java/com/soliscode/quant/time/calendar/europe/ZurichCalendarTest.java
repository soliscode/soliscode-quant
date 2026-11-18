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
package com.soliscode.quant.time.calendar.europe;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;

/// The Zurich calendar against SIX's schedules of SIC clearing days.
@DisplayName("Tests for ZurichCalendar")
class ZurichCalendarTest {

    private final Calendar calendar = new ZurichCalendar();

    /// SIX, *Schedule of clearing days* (SIC, CHF), the days marked "No": the editions of 2020, 2021, 2023, 2024
    /// and 2026 (the Internet Archive's copies of
    /// `six-group.com/dam/download/banking-services/interbank-clearing/en/payment_services/sic/banking-holidays.pdf`,
    /// captured 25 April 2020, 2 November 2021, 30 January 2023, 29 October 2023 and 25 January 2026), the French
    /// edition of 2025 (captured 10 September 2025) and the live edition of 2027.
    @Test
    @DisplayName("has the weekday holidays SIX publishes for 2020, 2021 and 2023 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-02", "2020-04-10", "2020-04-13",
            "2020-05-01", "2020-05-21", "2020-06-01", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-04-05", "2021-05-13",
            "2021-05-24");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-04-07", "2023-04-10", "2023-05-01",
            "2023-05-18", "2023-05-29", "2023-08-01", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-01-02", "2024-03-29", "2024-04-01",
            "2024-05-01", "2024-05-09", "2024-05-20", "2024-08-01", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-02", "2025-04-18", "2025-04-21",
            "2025-05-01", "2025-05-29", "2025-06-09", "2025-08-01", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-02", "2026-04-03", "2026-04-06",
            "2026-05-01", "2026-05-14", "2026-05-25", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-26", "2027-03-29", "2027-05-06",
            "2027-05-17");
    }

    @Test
    @DisplayName("covers 2020 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2020, 2199));
    }
}
