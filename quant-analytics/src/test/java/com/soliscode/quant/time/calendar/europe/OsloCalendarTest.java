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

/// The Oslo calendar against Norges Bank's settlement days.
@DisplayName("Tests for OsloCalendar")
class OsloCalendarTest {

    private final Calendar calendar = new OsloCalendar();

    /// Norges Bank, *Oppgjørsdager* (`norges-bank.no/tema/Norges-Banks-oppgjorssystem/Oppgjorsdager/`): the 2018
    /// edition (the Internet Archive's copy captured 18 July 2019), the page as captured 16 July 2019 (2019),
    /// 17 June 2020 (2020), 12 April 2021 (2021, 2022), 10 May 2023 (2023), 18 June 2024 (2024, 2025), and live
    /// (2026).
    @Test
    @DisplayName("has the weekday closing days Norges Bank publishes for 2018 to 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-03-29", "2018-03-30", "2018-04-02",
            "2018-05-01", "2018-05-10", "2018-05-17", "2018-05-21", "2018-12-24", "2018-12-25", "2018-12-26");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-04-18", "2019-04-19", "2019-04-22",
            "2019-05-01", "2019-05-17", "2019-05-30", "2019-06-10", "2019-12-24", "2019-12-25", "2019-12-26");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-09", "2020-04-10", "2020-04-13",
            "2020-05-01", "2020-05-21", "2020-06-01", "2020-12-24", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-01", "2021-04-02", "2021-04-05",
            "2021-05-13", "2021-05-17", "2021-05-24", "2021-12-24");
        assertWeekdayHolidays(calendar, 2022, "2022-04-14", "2022-04-15", "2022-04-18", "2022-05-17",
            "2022-05-26", "2022-06-06", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-04-06", "2023-04-07", "2023-04-10", "2023-05-01",
            "2023-05-17", "2023-05-18", "2023-05-29", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-28", "2024-03-29", "2024-04-01",
            "2024-05-01", "2024-05-09", "2024-05-17", "2024-05-20", "2024-12-24", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-17", "2025-04-18", "2025-04-21",
            "2025-05-01", "2025-05-29", "2025-06-09", "2025-12-24", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-02", "2026-04-03", "2026-04-06",
            "2026-05-01", "2026-05-14", "2026-05-25", "2026-12-24", "2026-12-25");
    }

    /// 31 December is on none of Norges Bank's lists, and Bits AS's *Likviditetskalender 2026* names only the
    /// central banks of Sweden and Denmark closed on 31 December 2026.
    @Test
    @DisplayName("is open on 31 December")
    void newYearsEveIsOpen() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2026, 12, 31))).isTrue();
        assertThat(calendar.isBusinessDay(LocalDate.of(2024, 12, 31))).isTrue();
    }

    @Test
    @DisplayName("covers 2018 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2018, 2199));
    }
}
