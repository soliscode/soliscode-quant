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

@DisplayName("Tests for HelsinkiCalendar")
class HelsinkiCalendarTest {

    private final Calendar calendar = new HelsinkiCalendar();

    /// The Bank of Finland, *National holidays when banks are closed*
    /// (`https://www.suomenpankki.fi/en/money-and-payments/bank-holidays`), for 2026 to 2028, with which Nordea's and
    /// Danske Bank's lists for 2026 and 2027 agree; and for 2025 DNB's *International holidays 2025*, its Finnish days.
    @Test
    @DisplayName("has the weekday bank holidays published for 2025 to 2028")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-06", "2025-04-18", "2025-04-21", "2025-05-01",
            "2025-05-29", "2025-06-20", "2025-12-24", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-06", "2026-04-03", "2026-04-06", "2026-05-01",
            "2026-05-14", "2026-06-19", "2026-12-24", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-06", "2027-03-26", "2027-03-29", "2027-05-06",
            "2027-06-25", "2027-12-06", "2027-12-24");
        assertWeekdayHolidays(calendar, 2028, "2028-01-06", "2028-04-14", "2028-04-17", "2028-05-01", "2028-05-25",
            "2028-06-23", "2028-12-06", "2028-12-25", "2028-12-26");
    }

    /// New Year's Eve is on none of those lists.
    @ParameterizedTest
    @ValueSource(strings = {
        "2025-12-31", "2026-12-31", "2027-12-31"})
    @DisplayName("is open on New Year's Eve, on which only the exchange is shut")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2018 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2018, 2199));
    }
}
