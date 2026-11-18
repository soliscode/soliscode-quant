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

/// The TARGET calendar against the ECB's closing days.
@DisplayName("Tests for TargetCalendar")
class TargetCalendarTest {

    private final Calendar calendar = new TargetCalendar();

    /// CFONB, *Calendrier de place en France pour l'année 2026*
    /// (`fbf.fr/uploads/2026/04/Calendrier-de-place-2026.pdf`), the T2 column (JFT2) of its tables for 2020 to
    /// 2026, and the FBF calendar of 2019 (`fbf.fr/uploads/2021/06/calendrier_2019-1.pdf`).
    @Test
    @DisplayName("has the weekday closing days CFONB publishes for 2019 to 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-04-19", "2019-04-22", "2019-05-01",
            "2019-12-25", "2019-12-26");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-10", "2020-04-13", "2020-05-01",
            "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-04-05");
        assertWeekdayHolidays(calendar, 2022, "2022-04-15", "2022-04-18", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-04-07", "2023-04-10", "2023-05-01", "2023-12-25",
            "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-29", "2024-04-01", "2024-05-01",
            "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-18", "2025-04-21", "2025-05-01",
            "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-03", "2026-04-06", "2026-05-01",
            "2026-12-25");
    }

    /// The ECB's press releases for the first years: 1999 closed on New Year's Day, Christmas Day (a Saturday) and
    /// 31 December, and was open on Good Friday and Easter Monday (31 March 1999, 15 July 1999); 2000 closed on the
    /// full set, New Year's Day on a Saturday (15 July 1999); 2001 added 31 December (25 May 2000). Good Friday
    /// and Easter Monday 1999 were 2 and 5 April, 2000 21 and 24 April, 2001 13 and 16 April (Easter Sundays
    /// 4 April 1999, 23 April 2000, 15 April 2001, by J. Meeus, *Astronomical Algorithms*, 2nd ed., ch. 8).
    @Test
    @DisplayName("has the closing days the ECB set for 1999, 2000 and 2001")
    void firstYears() {
        assertWeekdayHolidays(calendar, 1999, "1999-01-01", "1999-12-31");
        assertWeekdayHolidays(calendar, 2000, "2000-04-21", "2000-04-24", "2000-05-01", "2000-12-25",
            "2000-12-26");
        assertWeekdayHolidays(calendar, 2001, "2001-01-01", "2001-04-13", "2001-04-16", "2001-05-01",
            "2001-12-25", "2001-12-26", "2001-12-31");
        assertThat(calendar.isBusinessDay(LocalDate.of(1999, 4, 2))).isTrue();
        assertThat(calendar.isBusinessDay(LocalDate.of(2002, 12, 31))).isTrue();
    }

    /// The ECB's TARGET annual reports count the operating days: "255 in 2017" (*TARGET Annual Report 2017*), and
    /// "257 operating days in 2022 and 258 operating days in 2021" (*TARGET Annual Report 2022*).
    @Test
    @DisplayName("has the operating days the ECB's annual reports count for 2017, 2021 and 2022")
    void operatingDays() {
        assertThat(businessDays(2017)).isEqualTo(255);
        assertThat(businessDays(2021)).isEqualTo(258);
        assertThat(businessDays(2022)).isEqualTo(257);
    }

    @Test
    @DisplayName("covers 1999 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(1999, 2199));
    }

    private int businessDays(final int year) {
        int count = 0;
        for (LocalDate date = LocalDate.of(year, 1, 1); date.getYear() == year; date = date.plusDays(1)) {
            if (calendar.isBusinessDay(date)) {
                count++;
            }
        }
        return count;
    }
}
