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

/// The Sydney calendar against the NSW Government's lists of public holidays and its Bank Holiday.
@DisplayName("Tests for SydneyCalendar")
class SydneyCalendarTest {

    private final Calendar calendar = new SydneyCalendar();

    /// The NSW Government's lists: *NSW Public Holidays 2021-2023* and *NSW Guide to Public Holidays 2024-2026*
    /// (`https://www.nsw.gov.au/sites/default/files/noindex/2024-08/`), and *NSW public holidays* for 2026 and 2027
    /// (`https://www.nsw.gov.au/about-nsw/public-holidays`, fetched 17 November 2026). The 2024-2026 guide leaves
    /// out the Bank Holiday, so its dates in 2024 and 2025, 5 and 4 August, are the first Monday in August (Retail
    /// Trading Act 2008, Part 3A). 2022 adds the Day of Mourning of 22 September, declared after the list (Public
    /// Holidays Amendment (National Day of Mourning for Queen Elizabeth II) Order 2022).
    @Test
    @DisplayName("has the weekday holidays the NSW Government publishes for 2021 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-26", "2021-04-02", "2021-04-05", "2021-06-14",
            "2021-08-02", "2021-10-04", "2021-12-27", "2021-12-28");
        assertWeekdayHolidays(calendar, 2022, "2022-01-03", "2022-01-26", "2022-04-15", "2022-04-18", "2022-04-25",
            "2022-06-13", "2022-08-01", "2022-09-22", "2022-10-03", "2022-12-26", "2022-12-27");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-26", "2023-04-07", "2023-04-10", "2023-04-25",
            "2023-06-12", "2023-08-07", "2023-10-02", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-01-26", "2024-03-29", "2024-04-01", "2024-04-25",
            "2024-06-10", "2024-08-05", "2024-10-07", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-27", "2025-04-18", "2025-04-21", "2025-04-25",
            "2025-06-09", "2025-08-04", "2025-10-06", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-26", "2026-04-03", "2026-04-06", "2026-04-27",
            "2026-06-08", "2026-08-03", "2026-10-05", "2026-12-25", "2026-12-28");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-26", "2027-03-26", "2027-03-29", "2027-04-26",
            "2027-06-14", "2027-08-02", "2027-10-04", "2027-12-27", "2027-12-28");
    }

    @Test
    @DisplayName("covers 2012 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2012, 2199));
    }

    /// The Act's rules for weekends: Anzac Day on Sunday 25 April 2021 has no substitute, Australia Day on Sunday
    /// 26 January 2025 is moved to Monday 27 January (s 4(b)), and 25 April 2026, a Saturday, gives the declared
    /// Monday 27 April (DCJ, 15 February 2026).
    @Test
    @DisplayName("moves Australia Day, and not Anzac Day")
    void weekendRules() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2021, 4, 26))).isTrue();
        assertThat(calendar.isBusinessDay(LocalDate.of(2025, 1, 27))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 4, 27))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2028, 4, 25))).isFalse();
    }
}
