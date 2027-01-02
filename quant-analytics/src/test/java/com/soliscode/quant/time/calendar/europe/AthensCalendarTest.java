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

@DisplayName("Tests for AthensCalendar")
class AthensCalendarTest {

    private final Calendar calendar = new AthensCalendar();

    /// The Athens Exchange's *Market Holiday* list (`https://athens.euronext.com/en/trade/trading-model/calendar`) for
    /// 2013 to 2027, without 24 and 31 December, on which the banks are open. The Bank of China's Athens branch's lists
    /// for 2023 and 2026 have the same days, without the Western Good Friday and Easter Monday of Law 3336/2005.
    @Test
    @DisplayName("has the market holidays of the Athens Exchange, without the exchange's own")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-03-18", "2013-03-25", "2013-03-29", "2013-04-01",
            "2013-05-01", "2013-05-03", "2013-05-06", "2013-05-07", "2013-06-24", "2013-08-15", "2013-10-28",
            "2013-12-25", "2013-12-26");
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-01-06", "2014-03-03", "2014-03-25", "2014-04-18",
            "2014-04-21", "2014-05-01", "2014-06-09", "2014-08-15", "2014-10-28", "2014-12-25", "2014-12-26");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-01-06", "2016-03-14", "2016-03-25", "2016-03-28",
            "2016-04-29", "2016-05-02", "2016-05-03", "2016-06-20", "2016-08-15", "2016-10-28", "2016-12-26");
        assertWeekdayHolidays(calendar, 2017, "2017-01-06", "2017-02-27", "2017-04-14", "2017-04-17", "2017-05-01",
            "2017-06-05", "2017-08-15", "2017-12-25", "2017-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-02-19", "2018-03-30", "2018-04-02", "2018-04-06",
            "2018-04-09", "2018-05-01", "2018-05-28", "2018-08-15", "2018-12-25", "2018-12-26");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-03-11", "2019-03-25", "2019-04-19", "2019-04-22",
            "2019-04-26", "2019-04-29", "2019-05-01", "2019-06-17", "2019-08-15", "2019-10-28", "2019-12-25",
            "2019-12-26");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-06", "2020-03-02", "2020-03-25", "2020-04-10",
            "2020-04-13", "2020-04-17", "2020-04-20", "2020-05-01", "2020-06-08", "2020-10-28", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-06", "2021-03-15", "2021-03-25", "2021-04-02",
            "2021-04-05", "2021-04-30", "2021-05-03", "2021-05-04", "2021-06-21", "2021-10-28");
        assertWeekdayHolidays(calendar, 2022, "2022-01-06", "2022-03-07", "2022-03-25", "2022-04-15", "2022-04-18",
            "2022-04-22", "2022-04-25", "2022-05-02", "2022-06-13", "2022-08-15", "2022-10-28", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-01-06", "2023-02-27", "2023-04-07", "2023-04-10", "2023-04-14",
            "2023-04-17", "2023-05-01", "2023-06-05", "2023-08-15", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-18", "2024-03-25", "2024-03-29", "2024-04-01",
            "2024-05-01", "2024-05-03", "2024-05-06", "2024-05-07", "2024-06-24", "2024-08-15", "2024-10-28",
            "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-06", "2025-03-03", "2025-03-25", "2025-04-18",
            "2025-04-21", "2025-05-01", "2025-06-09", "2025-08-15", "2025-10-28", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-06", "2026-02-23", "2026-03-25", "2026-04-03",
            "2026-04-06", "2026-04-10", "2026-04-13", "2026-05-01", "2026-06-01", "2026-10-28", "2026-12-25");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-06", "2027-03-15", "2027-03-25", "2027-03-26",
            "2027-03-29", "2027-04-30", "2027-05-03", "2027-06-21", "2027-10-28");
    }

    /// The exchange's list for 2015, without 24 December, and the bank holiday from Sunday 28 June 2015 (the decree of
    /// that day, ΦΕΚ Α 65) to Sunday 19 July (its last extension). The exchange stayed shut until the end of July, and
    /// the banks did not.
    @Test
    @DisplayName("was closed for the bank holiday of 2015")
    void bankHolidayOf2015() {
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-01-06", "2015-02-23", "2015-03-25", "2015-04-03",
            "2015-04-06", "2015-04-10", "2015-04-13", "2015-05-01", "2015-06-01", "2015-06-29", "2015-06-30",
            "2015-07-01", "2015-07-02", "2015-07-03", "2015-07-06", "2015-07-07", "2015-07-08", "2015-07-09",
            "2015-07-10", "2015-07-13", "2015-07-14", "2015-07-15", "2015-07-16", "2015-07-17", "2015-10-28",
            "2015-12-25");
    }

    /// Friday 26 June and Monday 20 July 2015; 24 and 31 December; and Tuesday 4 May 2027, to which no decision had
    /// moved the holiday of 1 May by 1 January 2027.
    @ParameterizedTest
    @ValueSource(strings = {
        "2015-06-26", "2015-07-20", "2025-12-24", "2026-12-31", "2027-05-04"})
    @DisplayName("is open on either side of the bank holiday of 2015, and on the exchange's own closings")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2013 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2013, 2199));
    }
}
