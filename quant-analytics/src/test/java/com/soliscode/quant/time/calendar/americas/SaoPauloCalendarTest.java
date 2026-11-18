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

/// The São Paulo calendar against B3's days without a session.
@DisplayName("Tests for SaoPauloCalendar")
class SaoPauloCalendarTest {

    private final Calendar calendar = new SaoPauloCalendar();

    /// B3's *Feriados* page (2022 to 2026) and its Ofícios Circulares (OC 150/2020-PRE for 2022, OC 151/2022-PRE for
    /// 2023, OC 149/2024-PRE for 2025): ANBIMA's national holidays (as in `BrazilCalendarTest`), 24 December on a
    /// weekday, and the last weekday of the year, "Expediente interno... sem sessão de negociação" (30 December 2022,
    /// 29 December 2023, 31 December 2024 to 2026).
    @Test
    @DisplayName("has the weekdays without a B3 session for 2022 to 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2022, "2022-02-28", "2022-03-01", "2022-04-15", "2022-04-21",
            "2022-06-16", "2022-09-07", "2022-10-12", "2022-11-02", "2022-11-15", "2022-12-30");
        assertWeekdayHolidays(calendar, 2023, "2023-02-20", "2023-02-21", "2023-04-07", "2023-04-21",
            "2023-05-01", "2023-06-08", "2023-09-07", "2023-10-12", "2023-11-02", "2023-11-15", "2023-12-25",
            "2023-12-29");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-02-12", "2024-02-13", "2024-03-29",
            "2024-05-01", "2024-05-30", "2024-11-15", "2024-11-20", "2024-12-24", "2024-12-25", "2024-12-31");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-03-03", "2025-03-04", "2025-04-18",
            "2025-04-21", "2025-05-01", "2025-06-19", "2025-11-20", "2025-12-24", "2025-12-25", "2025-12-31");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-02-16", "2026-02-17", "2026-04-03",
            "2026-04-21", "2026-05-01", "2026-06-04", "2026-09-07", "2026-10-12", "2026-11-02", "2026-11-20",
            "2026-12-24", "2026-12-25", "2026-12-31");
    }

    /// From 2022 B3 trades on the São Paulo city and state holidays ("Haverá negociação" on 25 January, 9 July and
    /// 20 November 2023, B3's 2024 calendar; OC 150/2020-PRE), and Ash Wednesday opens at 13h.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"2023-01-25, true", "2024-07-09, true", "2023-11-20, true", "2026-02-18, true",
        "2023-12-28, true", "2022-12-29, true"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 2022 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2022, 2199));
    }
}
