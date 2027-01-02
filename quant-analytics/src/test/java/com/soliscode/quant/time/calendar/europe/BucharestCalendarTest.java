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

@DisplayName("Tests for BucharestCalendar")
class BucharestCalendarTest {

    private final Calendar calendar = new BucharestCalendar();

    /// The weekdays of 2009 to 2026 on which the National Bank of Romania published no exchange rates, from its file
    /// for each year (`https://www.bnr.ro/files/xml/years/nbrfxrates2026.xml`). No list of its closing days could be
    /// read.
    @Test
    @DisplayName("is closed on the weekdays without a rate of the National Bank of Romania")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2009, "2009-01-01", "2009-01-02", "2009-04-20", "2009-05-01", "2009-06-08",
            "2009-12-01", "2009-12-25");
        assertWeekdayHolidays(calendar, 2010, "2010-01-01", "2010-04-05", "2010-05-24", "2010-12-01");
        assertWeekdayHolidays(calendar, 2011, "2011-04-25", "2011-06-13", "2011-08-15", "2011-12-01", "2011-12-26");
        assertWeekdayHolidays(calendar, 2012, "2012-01-02", "2012-01-03", "2012-04-16", "2012-05-01", "2012-06-04",
            "2012-08-15", "2012-11-30", "2012-12-25", "2012-12-26");
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-01-02", "2013-05-01", "2013-05-06", "2013-06-24",
            "2013-08-15", "2013-12-25", "2013-12-26");
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-01-02", "2014-04-21", "2014-05-01", "2014-06-09",
            "2014-08-15", "2014-12-01", "2014-12-25", "2014-12-26");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-01-02", "2015-04-13", "2015-05-01", "2015-06-01",
            "2015-11-30", "2015-12-01", "2015-12-25");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-05-02", "2016-06-20", "2016-08-15", "2016-11-30",
            "2016-12-01", "2016-12-26");
        assertWeekdayHolidays(calendar, 2017, "2017-01-02", "2017-01-24", "2017-04-17", "2017-05-01", "2017-06-01",
            "2017-06-05", "2017-08-15", "2017-11-30", "2017-12-01", "2017-12-25", "2017-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-01-02", "2018-01-24", "2018-04-06", "2018-04-09",
            "2018-05-01", "2018-05-28", "2018-06-01", "2018-08-15", "2018-11-30", "2018-12-25", "2018-12-26");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-01-02", "2019-01-24", "2019-04-26", "2019-04-29",
            "2019-05-01", "2019-06-17", "2019-08-15", "2019-12-25", "2019-12-26");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-02", "2020-01-24", "2020-04-17", "2020-04-20",
            "2020-05-01", "2020-06-01", "2020-06-08", "2020-11-30", "2020-12-01", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-30", "2021-05-03", "2021-06-01", "2021-06-21",
            "2021-11-30", "2021-12-01");
        assertWeekdayHolidays(calendar, 2022, "2022-01-24", "2022-04-22", "2022-04-25", "2022-06-01", "2022-06-13",
            "2022-08-15", "2022-11-30", "2022-12-01", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-24", "2023-04-14", "2023-04-17", "2023-05-01",
            "2023-06-01", "2023-06-05", "2023-08-15", "2023-11-30", "2023-12-01", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-01-02", "2024-01-24", "2024-05-01", "2024-05-03",
            "2024-05-06", "2024-06-24", "2024-08-15", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-02", "2025-01-06", "2025-01-07", "2025-01-24",
            "2025-04-18", "2025-04-21", "2025-05-01", "2025-06-09", "2025-08-15", "2025-12-01", "2025-12-25",
            "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-02", "2026-01-06", "2026-01-07", "2026-04-10",
            "2026-04-13", "2026-05-01", "2026-06-01", "2026-11-30", "2026-12-01", "2026-12-25");
    }

    /// The European Union's list of public holidays for 2027 (OJ C/2026/6571), Romania's on a weekday.
    @Test
    @DisplayName("has the public holidays published for 2027")
    void officialJournal() {
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-06", "2027-01-07", "2027-04-30", "2027-05-03",
            "2027-06-01", "2027-06-21", "2027-11-30", "2027-12-01");
    }

    /// The government's decision for 2027 gives public employees 8 January, 31 May and 29 November, and nobody else.
    /// The National Bank of Romania published rates on 31 December 2026, and on Good Friday 2017, 14 April, before Law
    /// 64/2018.
    @ParameterizedTest
    @ValueSource(strings = {
        "2027-01-08", "2027-05-31", "2027-11-29", "2026-12-31", "2017-04-14"})
    @DisplayName("is open on the public employees' bridge days and on New Year's Eve")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2009 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2009, 2199));
    }
}
