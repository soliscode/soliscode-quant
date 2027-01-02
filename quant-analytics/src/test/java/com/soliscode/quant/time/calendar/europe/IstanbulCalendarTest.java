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

@DisplayName("Tests for IstanbulCalendar")
class IstanbulCalendarTest {

    private final Calendar calendar = new IstanbulCalendar();

    /// Borsa İstanbul, *Resmi Tatil Günleri* (`https://borsaistanbul.com/resmi-tatil-gunleri`), its table for each
    /// year, the weekdays marked closed for the whole day. The central bank published no rates on any of 2012 to 2026.
    @Test
    @DisplayName("has the full holidays of Borsa İstanbul for 2012 to 2027")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2012, "2012-04-23", "2012-05-01", "2012-08-20", "2012-08-21", "2012-08-30",
            "2012-10-25", "2012-10-26", "2012-10-29");
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-04-23", "2013-05-01", "2013-08-08", "2013-08-09",
            "2013-08-30", "2013-10-15", "2013-10-16", "2013-10-17", "2013-10-18", "2013-10-29");
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-04-23", "2014-05-01", "2014-05-19", "2014-07-28",
            "2014-07-29", "2014-07-30", "2014-10-06", "2014-10-07", "2014-10-29");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-04-23", "2015-05-01", "2015-05-19", "2015-07-17",
            "2015-09-24", "2015-09-25", "2015-10-29");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-05-19", "2016-07-05", "2016-07-06", "2016-07-07",
            "2016-08-30", "2016-09-12", "2016-09-13", "2016-09-14", "2016-09-15");
        assertWeekdayHolidays(calendar, 2017, "2017-05-01", "2017-05-19", "2017-06-26", "2017-06-27", "2017-08-30",
            "2017-09-01", "2017-09-04");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-04-23", "2018-05-01", "2018-06-15", "2018-08-21",
            "2018-08-22", "2018-08-23", "2018-08-24", "2018-08-30", "2018-10-29");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-04-23", "2019-05-01", "2019-06-04", "2019-06-05",
            "2019-06-06", "2019-07-15", "2019-08-12", "2019-08-13", "2019-08-14", "2019-08-30", "2019-10-29");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-23", "2020-05-01", "2020-05-19", "2020-05-25",
            "2020-05-26", "2020-07-15", "2020-07-31", "2020-08-03", "2020-10-29");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-23", "2021-05-13", "2021-05-14", "2021-05-19",
            "2021-07-15", "2021-07-20", "2021-07-21", "2021-07-22", "2021-07-23", "2021-08-30", "2021-10-29");
        assertWeekdayHolidays(calendar, 2022, "2022-05-02", "2022-05-03", "2022-05-04", "2022-05-19", "2022-07-11",
            "2022-07-12", "2022-07-15", "2022-08-30");
        assertWeekdayHolidays(calendar, 2023, "2023-04-21", "2023-05-01", "2023-05-19", "2023-06-28", "2023-06-29",
            "2023-06-30", "2023-08-30");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-04-10", "2024-04-11", "2024-04-12", "2024-04-23",
            "2024-05-01", "2024-06-17", "2024-06-18", "2024-06-19", "2024-07-15", "2024-08-30", "2024-10-29");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-03-31", "2025-04-01", "2025-04-23", "2025-05-01",
            "2025-05-19", "2025-06-06", "2025-06-09", "2025-07-15", "2025-10-29");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-03-20", "2026-04-23", "2026-05-01", "2026-05-19",
            "2026-05-27", "2026-05-28", "2026-05-29", "2026-07-15", "2026-10-29");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-09", "2027-03-10", "2027-03-11", "2027-04-23",
            "2027-05-17", "2027-05-18", "2027-05-19", "2027-07-15", "2027-08-30", "2027-10-29");
    }

    /// The Diyanet's *Resmi Tatiller* for 2028 to 2035 (`https://vakithesaplama.diyanet.gov.tr/icerik.php?icerik=193`
    /// to `200`), the weekdays that are holidays for the whole day. 2033 has the feast of Ramazan twice.
    @Test
    @DisplayName("has the public holidays of the Diyanet for 2028 to 2035")
    void religiousAuthority() {
        assertWeekdayHolidays(calendar, 2028, "2028-02-28", "2028-05-01", "2028-05-05", "2028-05-08", "2028-05-19",
            "2028-08-30");
        assertWeekdayHolidays(calendar, 2029, "2029-01-01", "2029-02-14", "2029-02-15", "2029-02-16", "2029-04-23",
            "2029-04-24", "2029-04-25", "2029-04-26", "2029-04-27", "2029-05-01", "2029-08-30", "2029-10-29");
        assertWeekdayHolidays(calendar, 2030, "2030-01-01", "2030-02-04", "2030-02-05", "2030-02-06", "2030-04-15",
            "2030-04-16", "2030-04-23", "2030-05-01", "2030-07-15", "2030-08-30", "2030-10-29");
        assertWeekdayHolidays(calendar, 2031, "2031-01-01", "2031-01-24", "2031-04-02", "2031-04-03", "2031-04-04",
            "2031-04-23", "2031-05-01", "2031-05-19", "2031-07-15", "2031-10-29");
        assertWeekdayHolidays(calendar, 2032, "2032-01-01", "2032-01-14", "2032-01-15", "2032-01-16", "2032-03-22",
            "2032-03-23", "2032-03-24", "2032-03-25", "2032-04-23", "2032-05-19", "2032-07-15", "2032-08-30",
            "2032-10-29");
        assertWeekdayHolidays(calendar, 2033, "2033-01-03", "2033-01-04", "2033-03-11", "2033-03-14", "2033-05-19",
            "2033-07-15", "2033-08-30", "2033-12-23");
        assertWeekdayHolidays(calendar, 2034, "2034-03-01", "2034-03-02", "2034-03-03", "2034-05-01", "2034-05-19",
            "2034-08-30", "2034-12-12", "2034-12-13", "2034-12-14");
        assertWeekdayHolidays(calendar, 2035, "2035-01-01", "2035-02-19", "2035-02-20", "2035-02-21", "2035-04-23",
            "2035-05-01", "2035-08-30", "2035-10-29", "2035-12-03");
    }

    /// The weekdays that Borsa İstanbul's tables mark as half days, a holiday from 13:00 (F-008 D-21).
    @ParameterizedTest
    @ValueSource(strings = {
        "2012-10-24", "2013-08-07", "2013-10-14", "2013-10-28", "2014-10-03", "2014-10-28", "2015-07-16",
        "2015-09-23", "2015-10-28", "2016-07-04", "2016-10-28", "2017-08-31", "2018-06-14", "2018-08-20",
        "2019-06-03", "2019-10-28", "2020-07-30", "2020-10-28", "2021-05-12", "2021-07-19", "2021-10-28",
        "2022-07-08", "2022-10-28", "2023-04-20", "2023-06-27", "2024-04-09", "2024-10-28", "2025-06-05",
        "2025-10-28", "2026-03-19", "2026-05-26", "2026-10-28", "2027-03-08", "2027-10-28"})
    @DisplayName("is open on the half days")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2012 to 2035, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2012, 2035));
    }
}
