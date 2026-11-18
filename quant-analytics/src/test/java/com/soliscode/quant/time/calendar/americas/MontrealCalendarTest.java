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

/// The Montreal calendar against Payments Canada's closures and Quebec's Fête nationale.
@DisplayName("Tests for MontrealCalendar")
class MontrealCalendarTest {

    private final Calendar calendar = new MontrealCalendar();

    /// Payments Canada, *System closure schedule* (as in `TorontoCalendarTest`), with 24 June, which it does not list:
    /// CDS's *Holiday processing schedule* for 2026 and 2027 ("CDS Montreal closed"), the Bank of Canada's Quebec
    /// office for 2020, and for 2021 to 2025 the National Holiday Act, s. 1 (24 June 2023, a Saturday, not moved).
    @Test
    @DisplayName("has the weekday holidays of Payments Canada's schedules and the Fête nationale for 2020 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-10", "2020-05-18", "2020-06-24",
            "2020-07-01", "2020-09-07", "2020-10-12", "2020-11-11", "2020-12-25", "2020-12-28");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-05-24", "2021-06-24",
            "2021-07-01", "2021-09-06", "2021-09-30", "2021-10-11", "2021-11-11", "2021-12-27", "2021-12-28");
        assertWeekdayHolidays(calendar, 2022, "2022-01-03", "2022-04-15", "2022-05-23", "2022-06-24",
            "2022-07-01", "2022-09-05", "2022-09-30", "2022-10-10", "2022-11-11", "2022-12-26", "2022-12-27");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-04-07", "2023-05-22", "2023-07-03",
            "2023-09-04", "2023-10-02", "2023-10-09", "2023-11-13", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-29", "2024-05-20", "2024-06-24",
            "2024-07-01", "2024-09-02", "2024-09-30", "2024-10-14", "2024-11-11", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-18", "2025-05-19", "2025-06-24",
            "2025-07-01", "2025-09-01", "2025-09-30", "2025-10-13", "2025-11-11", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-03", "2026-05-18", "2026-06-24",
            "2026-07-01", "2026-09-07", "2026-09-30", "2026-10-12", "2026-11-11", "2026-12-25", "2026-12-28");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-26", "2027-05-24", "2027-06-24",
            "2027-07-01", "2027-09-06", "2027-09-30", "2027-10-11", "2027-11-11", "2027-12-27", "2027-12-28");
    }

    /// The National Holiday Act, s. 2: 24 June 2029 is a Sunday, so Monday 25 June is the holiday; 24 June 2023, a
    /// Saturday, is not moved, so Monday 26 June 2023 is a business day. Family Day, the Civic Holiday, Easter Monday
    /// and 2 January are business days (the user's decision, #66).
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({"2029-06-25, false", "2029-06-26, true", "2023-06-26, true", "2026-02-16, true",
        "2026-08-03, true", "2026-04-06, true", "2026-01-02, true"})
    void businessDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("covers 2020 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2020, 2199));
    }
}
