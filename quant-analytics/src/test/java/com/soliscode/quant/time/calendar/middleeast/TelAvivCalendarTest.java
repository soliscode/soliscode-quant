/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.middleeast;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for TelAvivCalendar")
class TelAvivCalendarTest {

    private final TelAvivCalendar calendar = new TelAvivCalendar();

    /// The Tel Aviv Stock Exchange's vacation schedules for 2014 to 2023 and for 2028
    /// (`https://www.tase.co.il/en/content/knowledge_center/trading_vacation_schedule`), the days from Monday to Friday
    /// without clearing. The election days of 2019 to 2021, which those schedules leave out or misprint, are from the
    /// Supervisor of Banks' letters of 12 August 2019 and 27 January 2020, and for 9 April 2019 and 23 March 2021 from
    /// the Bank of Israel's having published no exchange rate.
    @Test
    @DisplayName("has the days without clearing of the exchange for 2014 to 2023 and 2028")
    void exchangeClearing() {
        assertWeekdayHolidays(calendar, 2014, "2014-04-15", "2014-04-21", "2014-05-06", "2014-06-04", "2014-08-05",
            "2014-09-25", "2014-09-26", "2014-10-03", "2014-10-09", "2014-10-16");
        assertWeekdayHolidays(calendar, 2015, "2015-03-05", "2015-03-17", "2015-04-10", "2015-04-23", "2015-09-14",
            "2015-09-15", "2015-09-22", "2015-09-23", "2015-09-28", "2015-10-05");
        assertWeekdayHolidays(calendar, 2016, "2016-03-24", "2016-04-29", "2016-05-12", "2016-10-03", "2016-10-04",
            "2016-10-11", "2016-10-12", "2016-10-17", "2016-10-24");
        assertWeekdayHolidays(calendar, 2017, "2017-04-11", "2017-04-17", "2017-05-02", "2017-05-31", "2017-08-01",
            "2017-09-21", "2017-09-22", "2017-09-29", "2017-10-05", "2017-10-12");
        assertWeekdayHolidays(calendar, 2018, "2018-03-01", "2018-04-06", "2018-04-19", "2018-09-10", "2018-09-11",
            "2018-09-18", "2018-09-19", "2018-09-24", "2018-10-01", "2018-10-30");
        assertWeekdayHolidays(calendar, 2019, "2019-03-21", "2019-04-09", "2019-04-26", "2019-05-09", "2019-09-17",
            "2019-09-30", "2019-10-01", "2019-10-08", "2019-10-09", "2019-10-14", "2019-10-21");
        assertWeekdayHolidays(calendar, 2020, "2020-03-02", "2020-03-10", "2020-04-09", "2020-04-15", "2020-04-29",
            "2020-05-29", "2020-07-30", "2020-09-28");
        assertWeekdayHolidays(calendar, 2021, "2021-02-26", "2021-03-23", "2021-04-15", "2021-05-17", "2021-09-07",
            "2021-09-08", "2021-09-15", "2021-09-16", "2021-09-21", "2021-09-28");
        assertWeekdayHolidays(calendar, 2022, "2022-03-17", "2022-04-22", "2022-05-05", "2022-09-26", "2022-09-27",
            "2022-10-04", "2022-10-05", "2022-10-10", "2022-10-17", "2022-11-01");
        assertWeekdayHolidays(calendar, 2023, "2023-03-07", "2023-04-06", "2023-04-12", "2023-04-26", "2023-05-26",
            "2023-07-27", "2023-09-25");
        assertWeekdayHolidays(calendar, 2028, "2028-04-11", "2028-04-17", "2028-05-02", "2028-05-31", "2028-08-01",
            "2028-09-21", "2028-09-22", "2028-09-29", "2028-10-05", "2028-10-12");
    }

    /// The Bank of Israel, *Business days of the Zahav (RTGS) system*, for 2024 to 2027, that of 2026 as revised on 15
    /// July 2026 for the election, the days from Monday to Friday; and the municipal elections of 27 February 2024,
    /// from the Supervisor of Banks' letter.
    @Test
    @DisplayName("has the days on which Zahav is closed for 2024 to 2027")
    void zahav() {
        assertWeekdayHolidays(calendar, 2024, "2024-02-27", "2024-04-23", "2024-04-29", "2024-05-14", "2024-06-12",
            "2024-08-13", "2024-10-03", "2024-10-04", "2024-10-11", "2024-10-17", "2024-10-24");
        assertWeekdayHolidays(calendar, 2025, "2025-03-14", "2025-05-01", "2025-06-02", "2025-09-23", "2025-09-24",
            "2025-10-01", "2025-10-02", "2025-10-07", "2025-10-14");
        assertWeekdayHolidays(calendar, 2026, "2026-03-03", "2026-04-02", "2026-04-08", "2026-04-22", "2026-05-22",
            "2026-07-23", "2026-09-21", "2026-10-27");
        assertWeekdayHolidays(calendar, 2027, "2027-03-23", "2027-04-22", "2027-04-28", "2027-05-12", "2027-06-11",
            "2027-08-12", "2027-10-11");
    }

    /// An ordinary Friday, and days that the Zahav lists for 2026 and 2027 give as short: the eves of Passover, of its
    /// seventh day, of Shavuot, of Rosh Hashanah and of Sukkot, and Memorial Day, the eve of Independence Day.
    @ParameterizedTest
    @ValueSource(strings = {
        "2027-01-08", "2026-04-01", "2026-04-07", "2026-04-21", "2026-05-21", "2026-09-11", "2026-09-25",
        "2027-05-11", "2027-10-15"})
    @DisplayName("is open on Fridays, the eves of the holidays and Memorial Day")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    /// Sundays on which the banks, Zahav and the clearing of securities work (the Bank of Israel's Zahav lists: "the
    /// operating days of the RTGS system are Sunday through Friday"), and a Saturday: weekend days here (F-008 D-22).
    @ParameterizedTest
    @ValueSource(strings = {"2014-01-05", "2025-12-14", "2027-01-10", "2027-01-09"})
    @DisplayName("is closed on Saturdays and Sundays")
    void weekend(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isFalse();
    }

    /// The holidays on a Sunday, which the weekend closes already, so that the calendar's answers do not show them:
    /// from the same schedules and lists, which cover Sundays. A caller who builds a calendar that is open on Sundays
    /// takes them from the table.
    @Test
    @DisplayName("its table has the holidays that fall on a Sunday")
    void sundayHolidays() {
        final Holiday table = calendar.getHolidays().stream()
            .filter(holiday -> "Bank holidays".equals(holiday.getName())).findFirst().orElseThrow();
        assertThat(IntStream.rangeClosed(2014, 2028).boxed()
            .flatMap(year -> table.observedDatesIn(year).stream())
            .filter(date -> date.getDayOfWeek() == DayOfWeek.SUNDAY)
            .map(LocalDate::toString)).containsExactlyInAnyOrder(
            "2014-03-16", "2015-05-24", "2015-07-26", "2016-06-12", "2016-08-14", "2017-03-12",
            "2018-05-20", "2018-07-22", "2019-06-09", "2019-08-11", "2020-09-20", "2020-09-27",
            "2021-03-28", "2021-07-18", "2022-06-05", "2022-08-07", "2023-09-17", "2023-09-24",
            "2024-03-24", "2025-04-13", "2025-08-03", "2026-09-13", "2026-09-20", "2027-10-03",
            "2027-10-10", "2028-03-12");
    }

    @Test
    @DisplayName("covers 2014 to 2028, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2014, 2028));
    }
}
