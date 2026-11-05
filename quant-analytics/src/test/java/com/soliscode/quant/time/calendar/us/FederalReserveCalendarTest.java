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
package com.soliscode.quant.time.calendar.us;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.time.calendar.AbstractCalendarTest;
import com.soliscode.quant.time.calendar.Calendars;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for FederalReserveCalendar")
class FederalReserveCalendarTest extends AbstractCalendarTest {

    FederalReserveCalendarTest() {
        super(Calendars.US_FEDERAL_RESERVE);
    }

    /// The Board's *Federal Reserve Holidays* page (k8, updated 8 July 2026): Reserve Banks are open on the Friday
    /// before a Saturday holiday ("July 3, 2026, June 18, 2027, December 24, 2027, December 31, 2027, and
    /// November 10, 2028"), and closed on the Monday after a Sunday holiday (July 5, 2027, November 12, 2029).
    /// Juneteenth: open on June 18, 2021 (Board press release of 17 June 2021), closed from June 20, 2022.
    /// Good Friday is not a Federal Reserve holiday.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({
        "2026-07-03, true", "2027-06-18, true", "2027-12-24, true", "2027-12-31, true", "2028-11-10, true",
        "2027-07-05, false", "2029-11-12, false",
        "2021-06-18, true", "2022-06-20, false", "2024-06-19, false",
        "2024-03-29, true", "2026-04-03, true",
        "2026-01-01, false", "2026-01-19, false", "2026-02-16, false", "2026-05-25, false", "2026-09-07, false",
        "2026-10-12, false", "2026-11-11, false", "2026-11-26, false", "2026-12-25, false"})
    void publishedDates(final LocalDate date, final boolean businessDay) {
        assertThat(getCalendar().isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    void nameAndHolidays() {
        assertThat(getCalendar().getName()).isEqualTo(FederalReserveCalendar.NAME);
        assertThat(getCalendar().getHolidays()).hasSize(11);
        assertThat(getCalendar()).isEqualTo(new FederalReserveCalendar())
            .hasSameHashCodeAs(new FederalReserveCalendar());
    }
}
