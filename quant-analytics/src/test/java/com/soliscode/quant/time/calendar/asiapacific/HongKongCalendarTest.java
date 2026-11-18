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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;

/// The Hong Kong calendar against the Government's lists of general holidays.
@DisplayName("Tests for HongKongCalendar")
class HongKongCalendarTest {

    private final Calendar calendar = new HongKongCalendar();

    /// The Government's *General holidays for YYYY* lists, weekdays only: 2012 (info.gov.hk, P201105050099), 2015
    /// (P201404250258, with 3 September from P201507170387), 2016 (P201505080394), and 2022, 2026 and 2027
    /// (`https://www.gov.hk/en/about/abouthk/holiday/YYYY.htm`, fetched 17 November 2026): the Ching Ming and Easter
    /// Monday chain of 2015 and 2026, Christmas on a Sunday in 2016 and 2022, the Mid-Autumn rule of 2022.
    @Test
    @DisplayName("has the weekday general holidays the Government publishes")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2012, "2012-01-02", "2012-01-23", "2012-01-24", "2012-01-25", "2012-04-04",
            "2012-04-06", "2012-04-09", "2012-05-01", "2012-07-02", "2012-10-01", "2012-10-02", "2012-10-23",
            "2012-12-25", "2012-12-26");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-02-19", "2015-02-20", "2015-04-03", "2015-04-06",
            "2015-04-07", "2015-05-01", "2015-05-25", "2015-07-01", "2015-09-03", "2015-09-28", "2015-10-01",
            "2015-10-21", "2015-12-25");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-02-08", "2016-02-09", "2016-02-10", "2016-03-25",
            "2016-03-28", "2016-04-04", "2016-05-02", "2016-06-09", "2016-07-01", "2016-09-16", "2016-10-10",
            "2016-12-26", "2016-12-27");
        assertWeekdayHolidays(calendar, 2022, "2022-02-01", "2022-02-02", "2022-02-03", "2022-04-05", "2022-04-15",
            "2022-04-18", "2022-05-02", "2022-05-09", "2022-06-03", "2022-07-01", "2022-09-12", "2022-10-04",
            "2022-12-26", "2022-12-27");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-02-17", "2026-02-18", "2026-02-19", "2026-04-03",
            "2026-04-06", "2026-04-07", "2026-05-01", "2026-05-25", "2026-06-19", "2026-07-01", "2026-10-01",
            "2026-10-19", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-02-08", "2027-02-09", "2027-03-26", "2027-03-29",
            "2027-04-05", "2027-05-13", "2027-06-09", "2027-07-01", "2027-09-16", "2027-10-01", "2027-10-08",
            "2027-12-27");
    }

    @Test
    @DisplayName("covers 2007 to 2027, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2007, 2027));
    }
}
