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
package com.soliscode.quant.time.calendar.africa;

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

/// The Johannesburg calendar against South Africa's public holidays.
@DisplayName("Tests for JohannesburgCalendar")
class JohannesburgCalendarTest {

    private final Calendar calendar = new JohannesburgCalendar();

    /// gov.za, *Public holidays* (`https://www.gov.za/about-sa/public-holidays`, fetched 18 November 2026), 2026 and
    /// 2027, with the two days it leaves out: 4 November 2026, declared (Proclamation 346, Gazette 55352), and
    /// 27 December 2027, the Monday after a Sunday Day of Goodwill (s. 2(1)). 21 March 2026, a Saturday, is not moved;
    /// 9 August 2026, a Sunday, is moved to the 10th.
    @Test
    @DisplayName("has the weekday public holidays gov.za publishes for 2026 and 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-03", "2026-04-06", "2026-04-27",
            "2026-05-01", "2026-06-16", "2026-08-10", "2026-09-24", "2026-11-04", "2026-12-16", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-22", "2027-03-26", "2027-03-29",
            "2027-04-27", "2027-06-16", "2027-08-09", "2027-09-24", "2027-12-16", "2027-12-27");
    }

    /// 2022 worked from the Act's Schedule 1 and s. 2(1) (Freedom Day on a Wednesday; 1 May a Sunday, so Monday 2 May;
    /// Christmas a Sunday, so no extra day but Monday 26 December, the Day of Goodwill) and the declared 27 December
    /// (the Presidency, 8 December 2022).
    @Test
    @DisplayName("has the weekday holidays of 2022 worked from the Act and its declarations")
    void workedYear() {
        assertWeekdayHolidays(calendar, 2022, "2022-03-21", "2022-04-15", "2022-04-18", "2022-04-27",
            "2022-05-02", "2022-06-16", "2022-08-09", "2022-12-16", "2022-12-26", "2022-12-27");
    }

    /// The declared days (s. 2A): 1 November 1995 (Proclamation 95 of 1995); 31 December 1999 and 3 January 2000,
    /// after the declared Sunday 2 January (Proclamation R.54 of 1999; the SARB's *Quarterly Bulletin*, March 2000:
    /// "16, 25–27 and 31 December 1999 and 1–3 January 2000"); 5 December 2000; 2 May 2008; 27 December 2011 and
    /// 2016; 15 December 2023; 29 May 2024. 27 December 2033, after a Sunday Christmas, is a business day, since no
    /// day has been declared (the user's decision, #66); 2 January 2012, after a Sunday New Year's Day, is a holiday by
    /// s. 2(1); Monday 23 March 2026, after a Saturday 21 March, is a business day.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"1995-11-01, false", "1999-12-27, false", "1999-12-31, false", "2000-01-03, false",
        "2000-12-05, false", "2008-05-02, false", "2011-12-26, false", "2011-12-27, false", "2016-12-27, false",
        "2023-12-15, false", "2024-05-29, false", "2019-05-08, false", "2033-12-26, false", "2033-12-27, true",
        "2012-01-02, false", "2026-03-23, true"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 1995 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(1995, 2199));
    }
}
