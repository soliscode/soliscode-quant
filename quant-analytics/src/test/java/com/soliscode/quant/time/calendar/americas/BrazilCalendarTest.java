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

/// The Brazil national calendar against ANBIMA's national holidays.
@DisplayName("Tests for BrazilCalendar")
class BrazilCalendarTest {

    private final Calendar calendar = new BrazilCalendar();

    /// ANBIMA, *Feriados nacionais* (`https://www.anbima.com.br/feriados/fer_nacionais/<year>.asp`, fetched
    /// 18 November 2026), the weekday dates of 2019 to 2026: 20 November from 2024 (Lei 14.759/2023), and the
    /// holidays at a weekend not moved (7 September and 12 October 2019, 1 January 2022).
    @Test
    @DisplayName("has the weekday national holidays ANBIMA publishes for 2019 to 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-03-04", "2019-03-05", "2019-04-19",
            "2019-05-01", "2019-06-20", "2019-11-15", "2019-12-25");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-02-24", "2020-02-25", "2020-04-10",
            "2020-04-21", "2020-05-01", "2020-06-11", "2020-09-07", "2020-10-12", "2020-11-02", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-02-15", "2021-02-16", "2021-04-02",
            "2021-04-21", "2021-06-03", "2021-09-07", "2021-10-12", "2021-11-02", "2021-11-15");
        assertWeekdayHolidays(calendar, 2022, "2022-02-28", "2022-03-01", "2022-04-15", "2022-04-21",
            "2022-06-16", "2022-09-07", "2022-10-12", "2022-11-02", "2022-11-15");
        assertWeekdayHolidays(calendar, 2023, "2023-02-20", "2023-02-21", "2023-04-07", "2023-04-21",
            "2023-05-01", "2023-06-08", "2023-09-07", "2023-10-12", "2023-11-02", "2023-11-15", "2023-12-25");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-02-12", "2024-02-13", "2024-03-29",
            "2024-05-01", "2024-05-30", "2024-11-15", "2024-11-20", "2024-12-25");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-03-03", "2025-03-04", "2025-04-18",
            "2025-04-21", "2025-05-01", "2025-06-19", "2025-11-20", "2025-12-25");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-02-16", "2026-02-17", "2026-04-03",
            "2026-04-21", "2026-05-01", "2026-06-04", "2026-09-07", "2026-10-12", "2026-11-02", "2026-11-20",
            "2026-12-25");
    }

    /// ANBIMA's list has neither Ash Wednesday, 24 December nor the last business day of the year; 20 November 2023
    /// was a business day, the law making it a holiday from 2024. The São Paulo city holiday, 25 January, is a
    /// business day (it is not national).
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"2026-02-18, true", "2026-12-24, true", "2026-12-31, true", "2023-11-20, true",
        "2024-01-25, true"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 2001 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2001, 2199));
    }
}
