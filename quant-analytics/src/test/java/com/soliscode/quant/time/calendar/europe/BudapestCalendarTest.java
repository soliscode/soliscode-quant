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

@DisplayName("Tests for BudapestCalendar")
class BudapestCalendarTest {

    private final Calendar calendar = new BudapestCalendar();

    /// KELER Group's work schedules for 2021 to 2027 (`https://english.keler.hu`), the days without market clearing and
    /// settlement, which follow the Magyar Nemzeti Bank's settlement calendar.
    @Test
    @DisplayName("has the closing days of KELER for 2021 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-03-15", "2021-04-02", "2021-04-05", "2021-05-24",
            "2021-08-20", "2021-11-01", "2021-12-24");
        assertWeekdayHolidays(calendar, 2022, "2022-03-14", "2022-03-15", "2022-04-15", "2022-04-18", "2022-06-06",
            "2022-10-31", "2022-11-01", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-03-15", "2023-04-07", "2023-04-10", "2023-05-01", "2023-05-29",
            "2023-10-23", "2023-11-01", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-15", "2024-03-29", "2024-04-01", "2024-05-01",
            "2024-05-20", "2024-08-19", "2024-08-20", "2024-10-23", "2024-11-01", "2024-12-24", "2024-12-25",
            "2024-12-26", "2024-12-27");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-18", "2025-04-21", "2025-05-01", "2025-05-02",
            "2025-06-09", "2025-08-20", "2025-10-23", "2025-10-24", "2025-12-24", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-02", "2026-04-03", "2026-04-06", "2026-05-01",
            "2026-05-25", "2026-08-20", "2026-08-21", "2026-10-23", "2026-12-24", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-15", "2027-03-26", "2027-03-29", "2027-05-17",
            "2027-08-20", "2027-11-01", "2027-12-24");
    }

    /// The weekdays of 2013 to 2020 on which the Magyar Nemzeti Bank published no exchange rates, from its service
    /// `http://www.mnb.hu/arfolyamok.asmx`. Its rates for 2021 to 2026 agree with KELER's schedules.
    @Test
    @DisplayName("is closed on the weekdays without a rate of the Magyar Nemzeti Bank")
    void centralBankRates() {
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-03-15", "2013-04-01", "2013-05-01", "2013-05-20",
            "2013-08-19", "2013-08-20", "2013-10-23", "2013-11-01", "2013-12-24", "2013-12-25", "2013-12-26",
            "2013-12-27");
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-04-21", "2014-05-01", "2014-05-02", "2014-06-09",
            "2014-08-20", "2014-10-23", "2014-10-24", "2014-12-24", "2014-12-25", "2014-12-26");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-01-02", "2015-04-06", "2015-05-01", "2015-05-25",
            "2015-08-20", "2015-08-21", "2015-10-23", "2015-12-24", "2015-12-25");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-03-14", "2016-03-15", "2016-03-28", "2016-05-16",
            "2016-10-31", "2016-11-01", "2016-12-26");
        assertWeekdayHolidays(calendar, 2017, "2017-03-15", "2017-04-14", "2017-04-17", "2017-05-01", "2017-06-05",
            "2017-10-23", "2017-11-01", "2017-12-25", "2017-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-03-15", "2018-03-16", "2018-03-30", "2018-04-02",
            "2018-04-30", "2018-05-01", "2018-05-21", "2018-08-20", "2018-10-22", "2018-10-23", "2018-11-01",
            "2018-11-02", "2018-12-24", "2018-12-25", "2018-12-26", "2018-12-31");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-03-15", "2019-04-19", "2019-04-22", "2019-05-01",
            "2019-06-10", "2019-08-19", "2019-08-20", "2019-10-23", "2019-11-01", "2019-12-24", "2019-12-25",
            "2019-12-26", "2019-12-27");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-10", "2020-04-13", "2020-05-01", "2020-06-01",
            "2020-08-20", "2020-08-21", "2020-10-23", "2020-12-24", "2020-12-25");
    }

    /// The Magyar Nemzeti Bank published rates on each.
    @ParameterizedTest
    @ValueSource(strings = {
        "2025-12-31", "2026-12-31", "2016-03-25"})
    @DisplayName("is open on New Year's Eve where no decree closes it, and on Good Friday before 2017")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    /// The working Saturdays of 2021 to 2026 on KELER's schedules. The Magyar Nemzeti Bank published no rate on any,
    /// and says that they are no business days for foreign exchange (F-008 D-23).
    @ParameterizedTest
    @ValueSource(strings = {
        "2021-12-11", "2022-03-26", "2022-10-15", "2024-08-03", "2024-12-07", "2024-12-14", "2025-05-17",
        "2025-10-18", "2025-12-13", "2026-01-10", "2026-08-08"})
    @DisplayName("is closed on the working Saturdays")
    void workingSaturdays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isFalse();
        assertThat(calendar.getWorkingWeekendDays()).isEmpty();
    }

    @Test
    @DisplayName("covers 2013 to 2027, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2013, 2027));
    }
}
