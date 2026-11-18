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

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

/// The Stockholm calendar against the Swedish banks' published bank holidays.
@DisplayName("Tests for StockholmCalendar")
class StockholmCalendarTest {

    private final Calendar calendar = new StockholmCalendar();

    /// The Swedish Bankers' Association's *Bankfria dagar* lists for 2015, 2017 and 2022 to 2024 (the Internet
    /// Archive's copies of `swedishbankers.se`, captured 25 April 2016, 30 January 2017, 26 May 2022, 28 January
    /// 2023 and 20 April 2024), the Riksbank's *Bank Holidays in Sweden* for 2018 and 2020 (captured 30 November 2018
    /// and 16 February 2020), and Finance Sweden's *Bankfria helgdagar* for 2025 (captured 14 January 2025) and 2026.
    @Test
    @DisplayName("has the weekday bank holidays the published lists give for 2015 to 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-01-06", "2015-04-03", "2015-04-06",
            "2015-05-01", "2015-05-14", "2015-06-19", "2015-12-24", "2015-12-25", "2015-12-31");
        assertWeekdayHolidays(calendar, 2017, "2017-01-06", "2017-04-14", "2017-04-17", "2017-05-01",
            "2017-05-25", "2017-06-06", "2017-06-23", "2017-12-25", "2017-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-03-30", "2018-04-02", "2018-05-01",
            "2018-05-10", "2018-06-06", "2018-06-22", "2018-12-24", "2018-12-25", "2018-12-26", "2018-12-31");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-06", "2020-04-10", "2020-04-13",
            "2020-05-01", "2020-05-21", "2020-06-19", "2020-12-24", "2020-12-25", "2020-12-31");
        assertWeekdayHolidays(calendar, 2022, "2022-01-06", "2022-04-15", "2022-04-18", "2022-05-26",
            "2022-06-06", "2022-06-24", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-01-06", "2023-04-07", "2023-04-10", "2023-05-01",
            "2023-05-18", "2023-06-06", "2023-06-23", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-29", "2024-04-01", "2024-05-01",
            "2024-05-09", "2024-06-06", "2024-06-21", "2024-12-24", "2024-12-25", "2024-12-26", "2024-12-31");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-06", "2025-04-18", "2025-04-21",
            "2025-05-01", "2025-05-29", "2025-06-06", "2025-06-20", "2025-12-24", "2025-12-25", "2025-12-26",
            "2025-12-31");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-06", "2026-04-03", "2026-04-06",
            "2026-05-01", "2026-05-14", "2026-06-19", "2026-12-24", "2026-12-25", "2026-12-31");
    }

    /// Whit Monday is not a holiday since SFS 2004:1320 (in force 1 April 2005): 25 May 2026 is a business day, and
    /// so is Maundy Thursday, a shortened working day (the Riksbank's *Helgdagar 2025*: 17 April 2025).
    @Test
    @DisplayName("is open on Whit Monday and Maundy Thursday")
    void openDays() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 5, 25))).isTrue();
        assertThat(calendar.isBusinessDay(LocalDate.of(2025, 4, 17))).isTrue();
    }

    @Test
    @DisplayName("covers 2015 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2015, 2199));
    }
}
