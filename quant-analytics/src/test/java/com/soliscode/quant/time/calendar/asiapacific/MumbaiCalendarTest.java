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

/// The Mumbai calendar against the Reserve Bank of India's holidays for Mumbai.
@DisplayName("Tests for MumbaiCalendar")
class MumbaiCalendarTest {

    private final Calendar calendar = new MumbaiCalendar();

    /// The RBI's *Holiday Matrix*, Regional Office Mumbai, All Months
    /// (`https://www.rbi.org.in/Scripts/HolidayMatrixDisplay.aspx`, fetched 17 November 2026), weekdays only: the
    /// annual closing moved to 2 April 2018, the election days of 2017, 2019 and 2024, and the day of mourning of
    /// 7 February 2022.
    @Test
    @DisplayName("has the weekday holidays the RBI lists for Mumbai")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2017, "2017-01-26", "2017-02-21", "2017-02-24", "2017-03-13", "2017-03-28",
            "2017-04-04", "2017-04-14", "2017-05-01", "2017-05-10", "2017-06-26", "2017-08-15", "2017-08-17",
            "2017-08-25", "2017-10-02", "2017-10-19", "2017-10-20", "2017-12-01", "2017-12-25");
        assertWeekdayHolidays(calendar, 2018, "2018-01-26", "2018-02-13", "2018-02-19", "2018-03-02", "2018-03-29",
            "2018-03-30", "2018-04-02", "2018-04-30", "2018-05-01", "2018-07-02", "2018-08-15", "2018-08-17",
            "2018-08-22", "2018-09-13", "2018-09-20", "2018-10-02", "2018-10-18", "2018-11-07", "2018-11-08",
            "2018-11-21", "2018-11-23", "2018-12-25");
        assertWeekdayHolidays(calendar, 2019, "2019-02-19", "2019-03-04", "2019-03-21", "2019-04-01", "2019-04-17",
            "2019-04-19", "2019-04-29", "2019-05-01", "2019-06-05", "2019-08-12", "2019-08-15", "2019-09-02",
            "2019-09-10", "2019-10-02", "2019-10-08", "2019-10-21", "2019-10-28", "2019-11-12", "2019-12-25");
        assertWeekdayHolidays(calendar, 2022, "2022-01-26", "2022-02-07", "2022-03-01", "2022-03-18", "2022-04-01",
            "2022-04-14", "2022-04-15", "2022-05-03", "2022-05-16", "2022-08-09", "2022-08-15", "2022-08-16",
            "2022-08-31", "2022-10-05", "2022-10-24", "2022-10-26", "2022-11-08");
        assertWeekdayHolidays(calendar, 2024, "2024-01-26", "2024-02-19", "2024-03-08", "2024-03-25", "2024-03-29",
            "2024-04-01", "2024-04-09", "2024-04-11", "2024-04-17", "2024-05-01", "2024-05-20", "2024-05-23",
            "2024-06-17", "2024-07-17", "2024-08-15", "2024-09-18", "2024-10-02", "2024-11-01", "2024-11-15",
            "2024-11-20", "2024-12-25");
        assertWeekdayHolidays(calendar, 2026, "2026-01-15", "2026-01-26", "2026-02-19", "2026-03-03", "2026-03-19",
            "2026-03-26", "2026-03-31", "2026-04-01", "2026-04-03", "2026-04-14", "2026-05-01", "2026-05-28",
            "2026-06-26", "2026-08-26", "2026-09-14", "2026-10-02", "2026-10-20", "2026-11-10", "2026-11-24",
            "2026-12-25");
    }

    @Test
    @DisplayName("covers 2017 to 2026, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2017, 2026));
    }

    /// Every Saturday is a weekend day, though banks open on the first, third and fifth (S.O. 2285(E), 2015).
    @Test
    @DisplayName("closes on every Saturday")
    void saturdays() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 11, 7))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 11, 14))).isFalse();
    }
}
