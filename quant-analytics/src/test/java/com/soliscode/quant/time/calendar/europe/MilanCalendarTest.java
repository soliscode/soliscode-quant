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

/// The Milan calendar against the Italian civil holidays and the banks' published lists.
@DisplayName("Tests for MilanCalendar")
class MilanCalendarTest {

    private final Calendar calendar = new MilanCalendar();

    /// First Cisl Milano Metropoli's lists of the banking holidays (festività) under the CCNL ABI, for 2020, 2021
    /// and 2022; the semi-holidays (14 August, 7, 24 and 31 December) are working days and not in them.
    @Test
    @DisplayName("has the weekday holidays the banks' lists give for 2020 to 2022")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-06", "2020-04-13", "2020-05-01",
            "2020-06-02", "2020-12-08", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-06", "2021-04-05", "2021-06-02",
            "2021-11-01", "2021-12-08");
        assertWeekdayHolidays(calendar, 2022, "2022-01-06", "2022-04-18", "2022-04-25", "2022-06-02",
            "2022-08-15", "2022-11-01", "2022-12-08", "2022-12-26");
    }

    /// 4 October from 2026 (L. 151/2025, art. 3(3)), first on a weekday on Monday 4 October 2027, and not before
    /// (Friday 4 October 2024). Good Friday and the semi-holidays are business days (CCNL ABI, art. 54, as
    /// First Cisl's lists give it).
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({
        "2024-10-04, true", "2027-10-04, false",
        "2022-04-15, true", "2022-12-07, true", "2025-12-24, true", "2025-12-31, true", "2025-08-14, true"})
    void statutes(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 2020 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2020, 2199));
    }
}
