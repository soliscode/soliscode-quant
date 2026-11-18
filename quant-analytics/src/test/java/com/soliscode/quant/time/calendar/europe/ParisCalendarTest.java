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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;

/// The Paris calendar against CFONB's calendar of French public holidays and T2 closing days.
@DisplayName("Tests for ParisCalendar")
class ParisCalendarTest {

    private final Calendar calendar = new ParisCalendar();

    /// CFONB, *Calendrier de place en France pour l'année 2026*
    /// (`fbf.fr/uploads/2026/04/Calendrier-de-place-2026.pdf`): the days marked in its T2 column (JFT2) or its
    /// French public holiday column (JFF), in its tables for 2021, 2022, 2025 and 2026.
    @Test
    @DisplayName("has the weekday holidays and T2 closing days CFONB publishes for 2021, 2022, 2025 and 2026")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-04-05", "2021-05-13",
            "2021-05-24", "2021-07-14", "2021-11-01", "2021-11-11");
        assertWeekdayHolidays(calendar, 2022, "2022-04-15", "2022-04-18", "2022-05-26", "2022-06-06",
            "2022-07-14", "2022-08-15", "2022-11-01", "2022-11-11", "2022-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-18", "2025-04-21", "2025-05-01",
            "2025-05-08", "2025-05-29", "2025-06-09", "2025-07-14", "2025-08-15", "2025-11-11", "2025-12-25",
            "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-03", "2026-04-06", "2026-05-01",
            "2026-05-08", "2026-05-14", "2026-05-25", "2026-07-14", "2026-11-11", "2026-12-25");
    }

    @Test
    @DisplayName("covers 2008 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2008, 2199));
    }
}
