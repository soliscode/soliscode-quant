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
package com.soliscode.quant.time.calendar.us;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

/// The NYSE calendar against the Exchange's published holidays and closures.
@DisplayName("Tests for NewYorkStockExchangeCalendar")
class NewYorkStockExchangeCalendarTest {

    private final Calendar calendar = new NewYorkStockExchangeCalendar();

    /// ICE's holiday announcements (ir.theice.com: 2019's for 2020, 2021's of 27 December 2021 for 2022 to 2024, and
    /// November 2024's for 2025, with the closure of 9 January 2025 from ICE's notice of 30 December 2024), and
    /// nyse.com's *Holidays & Trading Hours* for 2026 to 2028: 2022 and 2028 with "no New Year's Day holiday
    /// observed", 24 December 2021 and 2027 for a Saturday Christmas, 18 June 2027 for a Saturday Juneteenth.
    @Test
    @DisplayName("has the weekday holidays NYSE publishes for 2020 to 2028")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-20", "2020-02-17", "2020-04-10",
            "2020-05-25", "2020-07-03", "2020-09-07", "2020-11-26", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-18", "2021-02-15", "2021-04-02",
            "2021-05-31", "2021-07-05", "2021-09-06", "2021-11-25", "2021-12-24");
        assertWeekdayHolidays(calendar, 2022, "2022-01-17", "2022-02-21", "2022-04-15", "2022-05-30",
            "2022-06-20", "2022-07-04", "2022-09-05", "2022-11-24", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-16", "2023-02-20", "2023-04-07",
            "2023-05-29", "2023-06-19", "2023-07-04", "2023-09-04", "2023-11-23", "2023-12-25");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-01-15", "2024-02-19", "2024-03-29",
            "2024-05-27", "2024-06-19", "2024-07-04", "2024-09-02", "2024-11-28", "2024-12-25");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-09", "2025-01-20", "2025-02-17",
            "2025-04-18", "2025-05-26", "2025-06-19", "2025-07-04", "2025-09-01", "2025-11-27", "2025-12-25");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-19", "2026-02-16", "2026-04-03",
            "2026-05-25", "2026-06-19", "2026-07-03", "2026-09-07", "2026-11-26", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-18", "2027-02-15", "2027-03-26",
            "2027-05-31", "2027-06-18", "2027-07-05", "2027-09-06", "2027-11-25", "2027-12-24");
        assertWeekdayHolidays(calendar, 2028, "2028-01-17", "2028-02-21", "2028-04-14", "2028-05-29",
            "2028-06-19", "2028-07-04", "2028-09-04", "2028-11-23", "2028-12-25");
    }

    /// The unscheduled closures: 11 to 14 September 2001, the markets reopening "on Monday, September 17, 2001"
    /// (SEC release 2001-92); 11 June 2004 (SEC release 2004-77); 2 January 2007 (NYSE Group, 29 December 2006);
    /// 29 and 30 October 2012 (SEC release 2012-219); 5 December 2018 (ICE, 1 December 2018). Open: 31 December 2010
    /// and 2021, before a Saturday New Year's Day (Rule 7.2's year-end exception); 18 June 2021, Juneteenth's first
    /// year, before the Exchange closed for it; 24 and 26 December 2025, when federal offices closed (NYSE kept its
    /// hours); Columbus Day and Veterans Day.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"2001-09-11, false", "2001-09-14, false", "2001-09-17, true", "2004-06-11, false",
        "2007-01-02, false", "2012-10-29, false", "2012-10-30, false", "2012-10-31, true", "2018-12-05, false",
        "2010-12-31, true", "2021-12-31, true", "2021-06-18, true", "2025-12-24, true", "2025-12-26, true",
        "2026-10-12, true", "2026-11-11, true", "1998-01-19, false"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 1998 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(1998, 2199));
    }
}
