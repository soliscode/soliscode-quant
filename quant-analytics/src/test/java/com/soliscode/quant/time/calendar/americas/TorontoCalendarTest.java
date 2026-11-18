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
package com.soliscode.quant.time.calendar.americas;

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

/// The Toronto calendar against Payments Canada's closures and Ontario's Family Day and Civic Holiday.
@DisplayName("Tests for TorontoCalendar")
class TorontoCalendarTest {

    private final Calendar calendar = new TorontoCalendar();

    /// Payments Canada, *System closure schedule* (`https://www.payments.ca/system-closure-schedule`, 2026 and 2027;
    /// the Wayback Machine's copies of 4 December 2020, 27 September 2021, 28 November 2022 and 13 January 2025 for
    /// 2020 to 2025), with Family Day and the Civic Holiday, which it does not list: the Bank of Canada's holiday
    /// schedule for 2020 (17 February, 3 August), CDS's *Holiday processing schedule* for 2026 and 2027 ("CDN
    /// Exchanges closed"), and for 2021 to 2025 their rules, the third Monday of February and the first Monday of
    /// August.
    @Test
    @DisplayName("has the weekday holidays of Payments Canada's schedules and Ontario's days for 2020 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-02-17", "2020-04-10", "2020-05-18",
            "2020-07-01", "2020-08-03", "2020-09-07", "2020-10-12", "2020-11-11", "2020-12-25", "2020-12-28");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-02-15", "2021-04-02", "2021-05-24",
            "2021-07-01", "2021-08-02", "2021-09-06", "2021-09-30", "2021-10-11", "2021-11-11", "2021-12-27",
            "2021-12-28");
        assertWeekdayHolidays(calendar, 2022, "2022-01-03", "2022-02-21", "2022-04-15", "2022-05-23",
            "2022-07-01", "2022-08-01", "2022-09-05", "2022-09-30", "2022-10-10", "2022-11-11", "2022-12-26",
            "2022-12-27");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-02-20", "2023-04-07", "2023-05-22",
            "2023-07-03", "2023-08-07", "2023-09-04", "2023-10-02", "2023-10-09", "2023-11-13", "2023-12-25",
            "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-02-19", "2024-03-29", "2024-05-20",
            "2024-07-01", "2024-08-05", "2024-09-02", "2024-09-30", "2024-10-14", "2024-11-11", "2024-12-25",
            "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-02-17", "2025-04-18", "2025-05-19",
            "2025-07-01", "2025-08-04", "2025-09-01", "2025-09-30", "2025-10-13", "2025-11-11", "2025-12-25",
            "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-02-16", "2026-04-03", "2026-05-18",
            "2026-07-01", "2026-08-03", "2026-09-07", "2026-09-30", "2026-10-12", "2026-11-11", "2026-12-25",
            "2026-12-28");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-02-15", "2027-03-26", "2027-05-24",
            "2027-07-01", "2027-08-02", "2027-09-06", "2027-09-30", "2027-10-11", "2027-11-11", "2027-12-27",
            "2027-12-28");
    }

    /// Easter Monday is not in the Bills of Exchange Act, s. 42, and Payments Canada is open on it; nor was it closed
    /// on 19 September 2022 ("our systems and operations will be operational on September 19, 2022", Payments Canada,
    /// 13 September 2022).
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"2026-04-06, true", "2022-09-19, true", "2026-01-02, true", "2026-06-24, true"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 2020 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2020, 2199));
    }
}
