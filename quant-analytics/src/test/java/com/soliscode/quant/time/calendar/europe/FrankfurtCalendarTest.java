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

/// The Frankfurt calendar against Hesse's public holidays and the Bundesbank's bank holidays. No dated list of
/// Frankfurt's bank closings is published, so each year's dates are the Hessisches Feiertagsgesetz's holidays, by
/// hand from the Easter dates (Easter Sundays 16 April 2017, 4 April 2021, 17 April 2022, 20 April 2025, by
/// J. Meeus, *Astronomical Algorithms*, 2nd ed., ch. 8, and as CFONB's TARGET days give them), with 24 and
/// 31 December as the Bundesbank's year-end circulars give them for each year.
@DisplayName("Tests for FrankfurtCalendar")
class FrankfurtCalendarTest {

    private final Calendar calendar = new FrankfurtCalendar();

    @Test
    @DisplayName("has Hesse's holidays and the Bundesbank's bank holidays of 2017, 2021, 2022 and 2025")
    void sourcedYears() {
        // Reformation Day by the Hessian ordinance of 16 October 2013; 24 and 31 December Sundays (Rundschreiben
        // 73/2017).
        assertWeekdayHolidays(calendar, 2017, "2017-04-14", "2017-04-17", "2017-05-01", "2017-05-25",
            "2017-06-05", "2017-06-15", "2017-10-03", "2017-10-31", "2017-12-25", "2017-12-26");
        // 24 and 31 December closed (Rundschreiben 73/2021).
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-04-05", "2021-05-13",
            "2021-05-24", "2021-06-03", "2021-12-24", "2021-12-31");
        // 24 and 31 December Saturdays (Rundschreiben 78/2022).
        assertWeekdayHolidays(calendar, 2022, "2022-04-15", "2022-04-18", "2022-05-26", "2022-06-06",
            "2022-06-16", "2022-10-03", "2022-12-26");
        // 24 and 31 December closed (Rundschreiben 65/2025); Whit Monday 9 June is the Merkblatt's example.
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-18", "2025-04-21", "2025-05-01",
            "2025-05-29", "2025-06-09", "2025-06-19", "2025-10-03", "2025-12-24", "2025-12-25", "2025-12-26",
            "2025-12-31");
    }

    @Test
    @DisplayName("covers 2005 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2005, 2199));
    }
}
