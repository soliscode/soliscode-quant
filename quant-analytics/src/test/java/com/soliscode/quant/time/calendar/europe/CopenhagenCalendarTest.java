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

/// The Copenhagen calendar against Danmarks Nationalbank's bank holidays.
@DisplayName("Tests for CopenhagenCalendar")
class CopenhagenCalendarTest {

    private final Calendar calendar = new CopenhagenCalendar();

    /// Danmarks Nationalbank, *Opening hours and bank holidays* (the Internet Archive's copies of
    /// `nationalbanken.dk/en/contact_info/Opening_hours/Pages/default.aspx`, captured 14 August 2014 for 2014 and
    /// 2015, 20 March 2015 for 2016, 7 January 2018 for 2018 and 2019), and *Bank holidays* (copies captured
    /// 2 October 2023 for 2023 and 2024, 5 November 2024 and 5 December 2025 for 2025, and live for 2026 and 2027).
    /// Great Prayer Day is on the lists to 2023 and not on 26 April 2024. The lists name some weekend days too
    /// (31 December 2016, a Saturday), which are left out here.
    @Test
    @DisplayName("has the weekday bank holidays Nationalbanken publishes for 2014 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-04-17", "2014-04-18", "2014-04-21",
            "2014-05-16", "2014-05-29", "2014-05-30", "2014-06-05", "2014-06-09", "2014-12-24", "2014-12-25",
            "2014-12-26", "2014-12-31");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-04-02", "2015-04-03", "2015-04-06",
            "2015-05-01", "2015-05-14", "2015-05-15", "2015-05-25", "2015-06-05", "2015-12-24", "2015-12-25",
            "2015-12-31");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-03-24", "2016-03-25", "2016-03-28",
            "2016-04-22", "2016-05-05", "2016-05-06", "2016-05-16", "2016-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-03-29", "2018-03-30", "2018-04-02",
            "2018-04-27", "2018-05-10", "2018-05-11", "2018-05-21", "2018-06-05", "2018-12-24", "2018-12-25",
            "2018-12-26", "2018-12-31");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-04-18", "2019-04-19", "2019-04-22",
            "2019-05-17", "2019-05-30", "2019-05-31", "2019-06-05", "2019-06-10", "2019-12-24", "2019-12-25",
            "2019-12-26", "2019-12-31");
        assertWeekdayHolidays(calendar, 2023, "2023-04-06", "2023-04-07", "2023-04-10", "2023-05-05",
            "2023-05-18", "2023-05-19", "2023-05-29", "2023-06-05", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-28", "2024-03-29", "2024-04-01",
            "2024-05-09", "2024-05-10", "2024-05-20", "2024-06-05", "2024-12-24", "2024-12-25", "2024-12-26",
            "2024-12-31");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-17", "2025-04-18", "2025-04-21",
            "2025-05-29", "2025-05-30", "2025-06-05", "2025-06-09", "2025-12-24", "2025-12-25", "2025-12-26",
            "2025-12-31");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-02", "2026-04-03", "2026-04-06",
            "2026-05-14", "2026-05-15", "2026-05-25", "2026-06-05", "2026-12-24", "2026-12-25", "2026-12-31");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-25", "2027-03-26", "2027-03-29",
            "2027-05-06", "2027-05-07", "2027-05-17", "2027-12-24", "2027-12-31");
    }

    @Test
    @DisplayName("covers 2014 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2014, 2199));
    }
}
