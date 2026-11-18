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

/// The Singapore calendar against the Ministry of Manpower's lists of public holidays.
@DisplayName("Tests for SingaporeCalendar")
class SingaporeCalendarTest {

    private final Calendar calendar = new SingaporeCalendar();

    /// The Ministry of Manpower's *Public holidays* lists, weekdays only: 2011 and 2015 (mom.gov.sg as archived),
    /// 2020 (press release of 8 April 2019, and of 24 June 2020 for polling day), 2022 (the revised dates, press
    /// release of 21 October 2021), 2023 (press release of 29 September 2022, and of 22 August 2023 for polling day),
    /// and 2027 (`https://www.mom.gov.sg/employment-practices/public-holidays`, fetched 17 November 2026).
    @Test
    @DisplayName("has the weekday public holidays the Ministry of Manpower publishes")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2011, "2011-02-03", "2011-02-04", "2011-04-22", "2011-05-02", "2011-05-17",
            "2011-08-09", "2011-08-30", "2011-10-26", "2011-11-07", "2011-12-26");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-02-19", "2015-02-20", "2015-04-03", "2015-05-01",
            "2015-06-01", "2015-07-17", "2015-08-07", "2015-08-10", "2015-09-11", "2015-09-24", "2015-11-10",
            "2015-12-25");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-27", "2020-04-10", "2020-05-01", "2020-05-07",
            "2020-05-25", "2020-07-10", "2020-07-31", "2020-08-10", "2020-12-25");
        assertWeekdayHolidays(calendar, 2022, "2022-02-01", "2022-02-02", "2022-04-15", "2022-05-02", "2022-05-03",
            "2022-05-16", "2022-07-11", "2022-08-09", "2022-10-24", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-23", "2023-01-24", "2023-04-07", "2023-05-01",
            "2023-06-02", "2023-06-29", "2023-08-09", "2023-09-01", "2023-11-13", "2023-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-02-08", "2027-03-10", "2027-03-26", "2027-05-17",
            "2027-05-20", "2027-08-09", "2027-10-28");
    }

    @Test
    @DisplayName("covers 2010 to 2027, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2010, 2027));
    }

    /// 31 December is a business day, when most branches close at 11.30 am (ABS, *Consumer banking*).
    @Test
    @DisplayName("is open on 31 December")
    void newYearsEve() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 12, 31))).isTrue();
    }
}
