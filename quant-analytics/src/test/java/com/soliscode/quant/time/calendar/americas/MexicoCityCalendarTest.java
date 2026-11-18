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

/// The Mexico City calendar against the CNBV's closing days.
@DisplayName("Tests for MexicoCityCalendar")
class MexicoCityCalendarTest {

    private final Calendar calendar = new MexicoCityCalendar();

    /// The CNBV's *Disposiciones de carácter general que señalan los días del año ... deberán cerrar sus puertas y
    /// suspender operaciones*, art. 1, in the Diario Oficial de la Federación: 18 December 2017 (2018, ABM's copy),
    /// 11 December 2018 (codigo 5546178), 20 December 2019 (5582495), 10 December 2020 (5607227), 24 December 2021
    /// (5639317), 28 November 2022 (5672531), 12 December 2023 (5711052, with 1 October 2024), 27 December 2024
    /// (5746258) and 10 December 2025 (5775684). From 2022 they name the Mondays by rule ("El primer lunes de
    /// febrero"); their dates are worked from it. The days that fall at a weekend are left out (2 November 2019,
    /// 12 December 2020, 1 December 2018).
    @Test
    @DisplayName("has the weekday closing days the CNBV publishes for 2018 to 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-02-05", "2018-03-19", "2018-03-29",
            "2018-03-30", "2018-05-01", "2018-11-02", "2018-11-19", "2018-12-12", "2018-12-25");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-02-04", "2019-03-18", "2019-04-18",
            "2019-04-19", "2019-05-01", "2019-09-16", "2019-11-18", "2019-12-12", "2019-12-25");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-02-03", "2020-03-16", "2020-04-09",
            "2020-04-10", "2020-05-01", "2020-09-16", "2020-11-02", "2020-11-16", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-02-01", "2021-03-15", "2021-04-01",
            "2021-04-02", "2021-09-16", "2021-11-02", "2021-11-15");
        assertWeekdayHolidays(calendar, 2022, "2022-02-07", "2022-03-21", "2022-04-14", "2022-04-15",
            "2022-09-16", "2022-11-02", "2022-11-21", "2022-12-12");
        assertWeekdayHolidays(calendar, 2023, "2023-02-06", "2023-03-20", "2023-04-06", "2023-04-07",
            "2023-05-01", "2023-11-02", "2023-11-20", "2023-12-12", "2023-12-25");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-02-05", "2024-03-18", "2024-03-28",
            "2024-03-29", "2024-05-01", "2024-09-16", "2024-10-01", "2024-11-18", "2024-12-12", "2024-12-25");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-02-03", "2025-03-17", "2025-04-17",
            "2025-04-18", "2025-05-01", "2025-09-16", "2025-11-17", "2025-12-12", "2025-12-25");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-02-02", "2026-03-16", "2026-04-02",
            "2026-04-03", "2026-05-01", "2026-09-16", "2026-11-02", "2026-11-16", "2026-12-25");
    }

    /// The Ley Federal del Trabajo, art. 74, fraction VII, as reformed on 30 September 2024: "El 1o. de octubre de cada
    /// seis años, cuando corresponda a la transmisión del Poder Ejecutivo Federal", so Tuesday 1 October 2030 is a
    /// holiday and 1 October 2025 is not. Nothing moves at a weekend: Monday 3 November 2025, after a Sunday
    /// 2 November, is a business day.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"2030-10-01, false", "2025-10-01, true", "2036-10-01, false", "2025-11-03, true",
        "2020-12-14, true"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 2018 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2018, 2199));
    }
}
