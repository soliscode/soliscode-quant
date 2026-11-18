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

/// The London calendar against the bank holidays of England and Wales.
@DisplayName("Tests for LondonCalendar")
class LondonCalendarTest {

    private final Calendar calendar = new LondonCalendar();

    /// gov.uk, *UK bank holidays* (`https://www.gov.uk/bank-holidays.json`, England and Wales, fetched
    /// 17 November 2026): 2020's VE Day move, 2021's Saturday Christmas, 2022's jubilee and state funeral, 2023's
    /// coronation.
    @Test
    @DisplayName("has the weekday bank holidays gov.uk publishes for 2020 to 2023, 2026 and 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-10", "2020-04-13", "2020-05-08",
            "2020-05-25", "2020-08-31", "2020-12-25", "2020-12-28");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-04-05", "2021-05-03",
            "2021-05-31", "2021-08-30", "2021-12-27", "2021-12-28");
        assertWeekdayHolidays(calendar, 2022, "2022-01-03", "2022-04-15", "2022-04-18", "2022-05-02",
            "2022-06-02", "2022-06-03", "2022-08-29", "2022-09-19", "2022-12-26", "2022-12-27");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-04-07", "2023-04-10", "2023-05-01",
            "2023-05-08", "2023-05-29", "2023-08-28", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-03", "2026-04-06", "2026-05-04",
            "2026-05-25", "2026-08-31", "2026-12-25", "2026-12-28");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-26", "2027-03-29", "2027-05-03",
            "2027-05-31", "2027-08-30", "2027-12-27", "2027-12-28");
    }

    /// The London Gazette's proclamations: 28 December 1998 in place of Saturday 26 December (L-55364-1SI); 28 and
    /// 31 December 1999 and 3 January 2000 (L-55541-3); 3 and 4 June 2002 with 27 May not a bank holiday
    /// (L-56043-1001); 29 April 2011 (L-59637-1268656); 4 and 5 June 2012 with 28 May not a bank holiday
    /// (L-59806-1377705); 4 May 2020 not a bank holiday (3326938); 30 May 2022 not a bank holiday (3673202). The
    /// conditional 24 July 2026 (5175348) did not take effect.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({
        "1998-12-28, false", "1999-12-27, false", "1999-12-28, false", "1999-12-31, false", "2000-01-03, false",
        "2002-05-27, true", "2002-06-03, false", "2002-06-04, false", "2011-04-29, false",
        "2012-05-28, true", "2012-06-04, false", "2012-06-05, false", "2020-05-04, true", "2022-05-30, true",
        "2026-07-24, true", "2022-09-20, true"})
    void proclamations(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 1998 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(1998, 2199));
    }
}
