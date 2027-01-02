/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.europe;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for ViennaCalendar")
class ViennaCalendarTest {

    private final Calendar calendar = new ViennaCalendar();

    /// Raiffeisen Bank International, *Bank holidays in Austria*, the editions of 2024 and 2025, both of its
    /// categories, closed and restricted: Good Friday is in the first.
    @Test
    @DisplayName("has the weekday bank holidays published for 2024 and 2025")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-29", "2024-04-01", "2024-05-01", "2024-05-09",
            "2024-05-20", "2024-05-30", "2024-08-15", "2024-11-01", "2024-12-24", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-06", "2025-04-18", "2025-04-21", "2025-05-01",
            "2025-05-29", "2025-06-09", "2025-06-19", "2025-08-15", "2025-12-08", "2025-12-24", "2025-12-25",
            "2025-12-26");
    }

    /// 2018, worked by hand from the Arbeitsruhegesetz, section 7(2), with 24 December of the collective agreement and
    /// Good Friday. Easter Sunday was 1 April. 26 October was a Friday and 8 December a Saturday.
    @Test
    @DisplayName("has the statutory holidays of a year before those lists")
    void statutoryYear() {
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-03-30", "2018-04-02", "2018-05-01", "2018-05-10",
            "2018-05-21", "2018-05-31", "2018-08-15", "2018-10-26", "2018-11-01", "2018-12-24", "2018-12-25",
            "2018-12-26");
    }

    /// Raiffeisen's lists call 31 December "a normal business day for EUR", and the collective agreement, paragraph
    /// (5a), makes the day of the province's patron saint, 15 November, a working day.
    @ParameterizedTest
    @ValueSource(strings = {
        "2024-12-31", "2025-12-31", "2024-11-15"})
    @DisplayName("is open on New Year's Eve and on St Leopold's day")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2018 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2018, 2199));
    }
}
