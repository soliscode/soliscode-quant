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
package com.soliscode.quant.time.calendar.asiapacific;

import java.time.LocalDate;
import java.util.Arrays;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

/// The Beijing calendar against the State Council's notices and the interbank market's.
@DisplayName("Tests for BeijingCalendar")
class BeijingCalendarTest {

    private final Calendar calendar = new BeijingCalendar();

    /// The State Council General Office's notices (`https://www.gov.cn`): 2020 as extended by 国办发明电〔2020〕1号
    /// and the interbank market's notice of 28 January 2020, so the market was closed on 31 January; 2023 to 2026,
    /// whose closing days the interbank bond market's notices (chinamoney.com.cn) give too; and 2027, 国办发明电
    /// 〔2026〕10号 of 5 November 2026.
    @Test
    @DisplayName("is closed on the weekdays of the State Council's holidays")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-24", "2020-01-27", "2020-01-28", "2020-01-29",
            "2020-01-30", "2020-01-31", "2020-04-06", "2020-05-01", "2020-05-04", "2020-05-05", "2020-06-25",
            "2020-06-26", "2020-10-01", "2020-10-02", "2020-10-05", "2020-10-06", "2020-10-07", "2020-10-08");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-23", "2023-01-24", "2023-01-25", "2023-01-26",
            "2023-01-27", "2023-04-05", "2023-05-01", "2023-05-02", "2023-05-03", "2023-06-22", "2023-06-23",
            "2023-09-29", "2023-10-02", "2023-10-03", "2023-10-04", "2023-10-05", "2023-10-06");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-02-12", "2024-02-13", "2024-02-14", "2024-02-15",
            "2024-02-16", "2024-04-04", "2024-04-05", "2024-05-01", "2024-05-02", "2024-05-03", "2024-06-10",
            "2024-09-16", "2024-09-17", "2024-10-01", "2024-10-02", "2024-10-03", "2024-10-04", "2024-10-07");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-28", "2025-01-29", "2025-01-30", "2025-01-31",
            "2025-02-03", "2025-02-04", "2025-04-04", "2025-05-01", "2025-05-02", "2025-05-05", "2025-06-02",
            "2025-10-01", "2025-10-02", "2025-10-03", "2025-10-06", "2025-10-07", "2025-10-08");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-02", "2026-02-16", "2026-02-17", "2026-02-18",
            "2026-02-19", "2026-02-20", "2026-02-23", "2026-04-06", "2026-05-01", "2026-05-04", "2026-05-05",
            "2026-06-19", "2026-09-25", "2026-10-01", "2026-10-02", "2026-10-05", "2026-10-06", "2026-10-07");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-02-05", "2027-02-08", "2027-02-09", "2027-02-10",
            "2027-02-11", "2027-02-12", "2027-04-05", "2027-05-03", "2027-05-04", "2027-05-05", "2027-06-09",
            "2027-09-15", "2027-10-01", "2027-10-04", "2027-10-05", "2027-10-06", "2027-10-07");
    }

    /// The working weekend days of 2023 to 2026, on which the interbank bond market's notices (中汇交发〔2022〕391号,
    /// 〔2023〕301号, 〔2024〕358号, 〔2025〕460号) say trading, clearing and settlement proceed as normal; an ordinary
    /// Sunday and Saturday of March 2026, and Saturday 1 February 2020, a working day until the Spring Festival
    /// closing was extended over it, are not business days.
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({
        "2023-01-28, true", "2023-01-29, true", "2023-04-23, true", "2023-05-06, true", "2023-06-25, true",
        "2023-10-07, true", "2023-10-08, true", "2024-02-04, true", "2024-02-18, true", "2024-04-07, true",
        "2024-04-28, true", "2024-05-11, true", "2024-09-14, true", "2024-09-29, true", "2024-10-12, true",
        "2025-01-26, true", "2025-02-08, true", "2025-04-27, true", "2025-09-28, true", "2025-10-11, true",
        "2026-01-04, true", "2026-02-14, true", "2026-02-28, true", "2026-05-09, true", "2026-09-20, true",
        "2026-10-10, true", "2026-03-01, false", "2020-02-01, false", "2026-03-07, false"})
    void workingWeekendDays(final LocalDate date, final boolean businessDay) {
        assertThat(calendar.isBusinessDay(date)).isEqualTo(businessDay);
    }

    /// The working weekend days in full: 2020 from the State Council's notice (国办发明电〔2019〕16号), without
    /// Saturday 1 February, which the extension of the Spring Festival closing made a holiday; 2023 to 2026 from the
    /// interbank bond market's notices, each day listed as one of normal trading and settlement.
    @Test
    @DisplayName("has the working weekend days its sources list")
    void workingWeekendDaysFromTheSources() {
        assertWorkingWeekendDays(2020, "2020-01-19", "2020-04-26", "2020-05-09", "2020-06-28", "2020-09-27",
            "2020-10-10");
        assertWorkingWeekendDays(2023, "2023-01-28", "2023-01-29", "2023-04-23", "2023-05-06", "2023-06-25",
            "2023-10-07", "2023-10-08");
        assertWorkingWeekendDays(2024, "2024-02-04", "2024-02-18", "2024-04-07", "2024-04-28", "2024-05-11",
            "2024-09-14", "2024-09-29", "2024-10-12");
        assertWorkingWeekendDays(2025, "2025-01-26", "2025-02-08", "2025-04-27", "2025-09-28", "2025-10-11");
        assertWorkingWeekendDays(2026, "2026-01-04", "2026-02-14", "2026-02-28", "2026-05-09", "2026-09-20",
            "2026-10-10");
    }

    private void assertWorkingWeekendDays(final int year, final String... isoDates) {
        assertThat(calendar.getWorkingWeekendDays().stream().filter(date -> date.getYear() == year))
            .as("the working weekend days of %d", year)
            .containsExactlyInAnyOrderElementsOf(Arrays.stream(isoDates).map(LocalDate::parse).toList());
    }

    @Test
    @DisplayName("names its working weekend days")
    void namesWorkingWeekendDays() {
        assertThat(calendar.getWorkingWeekendDays()).contains(LocalDate.of(2026, 2, 14), LocalDate.of(2018, 2, 11))
            .doesNotContain(LocalDate.of(2020, 2, 1))
            .allSatisfy(date -> assertThat(calendar.isWeekendDay(date)).isTrue());
    }

    @Test
    @DisplayName("covers 2018 to 2027, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2018, 2027));
    }
}
