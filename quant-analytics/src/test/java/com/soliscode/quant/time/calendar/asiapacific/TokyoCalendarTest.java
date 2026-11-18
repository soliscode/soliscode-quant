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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertCoveredYears;
import static com.soliscode.quant.time.calendar.CalendarTestSupport.assertWeekdayHolidays;
import static org.assertj.core.api.Assertions.assertThat;

/// The Tokyo calendar against the Bank of Japan's closing days and NAOJ's equinoxes.
@DisplayName("Tests for TokyoCalendar")
class TokyoCalendarTest {

    /// The vernal and autumnal equinox days of 2028 to 2099 in Japan Standard Time, two a year, from the National
    /// Astronomical Observatory of Japan's ephemeris calculator (二十四節気・雑節 長期版,
    /// `https://eco.mtk.nao.ac.jp/cgi-bin/koyomi/cande/phenomena_sy.cgi`, ΔT its prediction, queried 17 November 2026).
    private static final String[] NAOJ_EQUINOXES = {
        "2028-03-20", "2028-09-22", "2029-03-20", "2029-09-23", "2030-03-20", "2030-09-23", "2031-03-21",
        "2031-09-23", "2032-03-20", "2032-09-22", "2033-03-20", "2033-09-23", "2034-03-20", "2034-09-23",
        "2035-03-21", "2035-09-23", "2036-03-20", "2036-09-22", "2037-03-20", "2037-09-23", "2038-03-20",
        "2038-09-23", "2039-03-21", "2039-09-23", "2040-03-20", "2040-09-22", "2041-03-20", "2041-09-23",
        "2042-03-20", "2042-09-23", "2043-03-21", "2043-09-23", "2044-03-20", "2044-09-22", "2045-03-20",
        "2045-09-22", "2046-03-20", "2046-09-23", "2047-03-21", "2047-09-23", "2048-03-20", "2048-09-22",
        "2049-03-20", "2049-09-22", "2050-03-20", "2050-09-23", "2051-03-21", "2051-09-23", "2052-03-20",
        "2052-09-22", "2053-03-20", "2053-09-22", "2054-03-20", "2054-09-23", "2055-03-21", "2055-09-23",
        "2056-03-20", "2056-09-22", "2057-03-20", "2057-09-22", "2058-03-20", "2058-09-23", "2059-03-20",
        "2059-09-23", "2060-03-20", "2060-09-22", "2061-03-20", "2061-09-22", "2062-03-20", "2062-09-23",
        "2063-03-20", "2063-09-23", "2064-03-20", "2064-09-22", "2065-03-20", "2065-09-22", "2066-03-20",
        "2066-09-23", "2067-03-20", "2067-09-23", "2068-03-20", "2068-09-22", "2069-03-20", "2069-09-22",
        "2070-03-20", "2070-09-23", "2071-03-20", "2071-09-23", "2072-03-20", "2072-09-22", "2073-03-20",
        "2073-09-22", "2074-03-20", "2074-09-23", "2075-03-20", "2075-09-23", "2076-03-20", "2076-09-22",
        "2077-03-20", "2077-09-22", "2078-03-20", "2078-09-22", "2079-03-20", "2079-09-23", "2080-03-20",
        "2080-09-22", "2081-03-20", "2081-09-22", "2082-03-20", "2082-09-22", "2083-03-20", "2083-09-23",
        "2084-03-20", "2084-09-22", "2085-03-20", "2085-09-22", "2086-03-20", "2086-09-22", "2087-03-20",
        "2087-09-23", "2088-03-20", "2088-09-22", "2089-03-20", "2089-09-22", "2090-03-20", "2090-09-22",
        "2091-03-20", "2091-09-23", "2092-03-19", "2092-09-22", "2093-03-20", "2093-09-22", "2094-03-20",
        "2094-09-22", "2095-03-20", "2095-09-23", "2096-03-19", "2096-09-22", "2097-03-20", "2097-09-22",
        "2098-03-20", "2098-09-22", "2099-03-20", "2099-09-23"
    };

    private final Calendar calendar = new TokyoCalendar();

    /// The Bank of Japan, *Holiday Schedule of the Bank* (`https://www.boj.or.jp/en/about/outline/holi.htm`), the
    /// weekdays it was closed, as archived by the Internet Archive (2011 to 2013 and 2015 to 2025, the captures of
    /// 13 May 2011, 4 January 2013, 11 March 2015, 10 May 2017, 1 January and 7 June 2019, 23 February 2020,
    /// 20 January 2021, 21 January 2022, 30 January 2023, 18 February 2024 and 18 March 2025) and live (2026 and 2027,
    /// 17 November 2026): the accession days of 2019 and the Olympic moves of 2020 and 2021 among them.
    @Test
    @DisplayName("has the weekdays the Bank of Japan published as closed")
    void bankOfJapan() {
        assertWeekdayHolidays(calendar, 2011, "2011-01-03", "2011-01-10", "2011-02-11", "2011-03-21", "2011-04-29",
            "2011-05-03", "2011-05-04", "2011-05-05", "2011-07-18", "2011-09-19", "2011-09-23", "2011-10-10",
            "2011-11-03", "2011-11-23", "2011-12-23");
        assertWeekdayHolidays(calendar, 2012, "2012-01-02", "2012-01-03", "2012-01-09", "2012-03-20", "2012-04-30",
            "2012-05-03", "2012-05-04", "2012-07-16", "2012-09-17", "2012-10-08", "2012-11-23", "2012-12-24",
            "2012-12-31");
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-01-02", "2013-01-03", "2013-01-14", "2013-02-11",
            "2013-03-20", "2013-04-29", "2013-05-03", "2013-05-06", "2013-07-15", "2013-09-16", "2013-09-23",
            "2013-10-14", "2013-11-04", "2013-12-23", "2013-12-31");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-01-02", "2015-01-12", "2015-02-11", "2015-04-29",
            "2015-05-04", "2015-05-05", "2015-05-06", "2015-07-20", "2015-09-21", "2015-09-22", "2015-09-23",
            "2015-10-12", "2015-11-03", "2015-11-23", "2015-12-23", "2015-12-31");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-01-11", "2016-02-11", "2016-03-21", "2016-04-29",
            "2016-05-03", "2016-05-04", "2016-05-05", "2016-07-18", "2016-08-11", "2016-09-19", "2016-09-22",
            "2016-10-10", "2016-11-03", "2016-11-23", "2016-12-23");
        assertWeekdayHolidays(calendar, 2017, "2017-01-02", "2017-01-03", "2017-01-09", "2017-03-20", "2017-05-03",
            "2017-05-04", "2017-05-05", "2017-07-17", "2017-08-11", "2017-09-18", "2017-10-09", "2017-11-03",
            "2017-11-23");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-01-02", "2018-01-03", "2018-01-08", "2018-02-12",
            "2018-03-21", "2018-04-30", "2018-05-03", "2018-05-04", "2018-07-16", "2018-09-17", "2018-09-24",
            "2018-10-08", "2018-11-23", "2018-12-24", "2018-12-31");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-01-02", "2019-01-03", "2019-01-14", "2019-02-11",
            "2019-03-21", "2019-04-29", "2019-04-30", "2019-05-01", "2019-05-02", "2019-05-03", "2019-05-06",
            "2019-07-15", "2019-08-12", "2019-09-16", "2019-09-23", "2019-10-14", "2019-10-22", "2019-11-04",
            "2019-12-31");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-02", "2020-01-03", "2020-01-13", "2020-02-11",
            "2020-02-24", "2020-03-20", "2020-04-29", "2020-05-04", "2020-05-05", "2020-05-06", "2020-07-23",
            "2020-07-24", "2020-08-10", "2020-09-21", "2020-09-22", "2020-11-03", "2020-11-23", "2020-12-31");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-11", "2021-02-11", "2021-02-23", "2021-04-29",
            "2021-05-03", "2021-05-04", "2021-05-05", "2021-07-22", "2021-07-23", "2021-08-09", "2021-09-20",
            "2021-09-23", "2021-11-03", "2021-11-23", "2021-12-31");
        assertWeekdayHolidays(calendar, 2022, "2022-01-03", "2022-01-10", "2022-02-11", "2022-02-23", "2022-03-21",
            "2022-04-29", "2022-05-03", "2022-05-04", "2022-05-05", "2022-07-18", "2022-08-11", "2022-09-19",
            "2022-09-23", "2022-10-10", "2022-11-03", "2022-11-23");
        assertWeekdayHolidays(calendar, 2023, "2023-01-02", "2023-01-03", "2023-01-09", "2023-02-23", "2023-03-21",
            "2023-05-03", "2023-05-04", "2023-05-05", "2023-07-17", "2023-08-11", "2023-09-18", "2023-10-09",
            "2023-11-03", "2023-11-23");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-01-02", "2024-01-03", "2024-01-08", "2024-02-12",
            "2024-02-23", "2024-03-20", "2024-04-29", "2024-05-03", "2024-05-06", "2024-07-15", "2024-08-12",
            "2024-09-16", "2024-09-23", "2024-10-14", "2024-11-04", "2024-12-31");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-02", "2025-01-03", "2025-01-13", "2025-02-11",
            "2025-02-24", "2025-03-20", "2025-04-29", "2025-05-05", "2025-05-06", "2025-07-21", "2025-08-11",
            "2025-09-15", "2025-09-23", "2025-10-13", "2025-11-03", "2025-11-24", "2025-12-31");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-02", "2026-01-12", "2026-02-11", "2026-02-23",
            "2026-03-20", "2026-04-29", "2026-05-04", "2026-05-05", "2026-05-06", "2026-07-20", "2026-08-11",
            "2026-09-21", "2026-09-22", "2026-09-23", "2026-10-12", "2026-11-03", "2026-11-23", "2026-12-31");
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-11", "2027-02-11", "2027-02-23", "2027-03-22",
            "2027-04-29", "2027-05-03", "2027-05-04", "2027-05-05", "2027-07-19", "2027-08-11", "2027-09-20",
            "2027-09-23", "2027-10-11", "2027-11-03", "2027-11-23", "2027-12-31");
    }

    /// The Act on National Holidays, Arts. 2 and 3, worked by hand for 2032 with NAOJ's equinoxes (20 March, a
    /// Saturday, and 22 September): Respect for the Aged Day on Monday 20 September and the equinox on Wednesday
    /// 22 September make Tuesday 21 September a holiday (Art. 3(3)); with 2 January and 31 December (Enforcement
    /// Order, Art. 5(1)(ii)).
    @Test
    @DisplayName("has the Act's holidays in 2032, the day between two of them among them")
    void rulesIn2032() {
        assertWeekdayHolidays(calendar, 2032, "2032-01-01", "2032-01-02", "2032-01-12", "2032-02-11", "2032-02-23",
            "2032-04-29", "2032-05-03", "2032-05-04", "2032-05-05", "2032-07-19", "2032-08-11", "2032-09-20",
            "2032-09-21", "2032-09-22", "2032-10-11", "2032-11-03", "2032-11-23", "2032-12-31");
    }

    /// Art. 3(2): Constitution Memorial Day on Sunday 3 May 2037 is observed on Wednesday 6 May, the first later day
    /// that is not a national holiday.
    @Test
    @DisplayName("moves a Sunday holiday to the first later day not a holiday")
    void substitute() {
        assertThat(calendar.isBusinessDay(LocalDate.of(2037, 5, 4))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2037, 5, 5))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2037, 5, 6))).isFalse();
        assertThat(calendar.isBusinessDay(LocalDate.of(2037, 5, 7))).isTrue();
    }

    @Test
    @DisplayName("has NAOJ's equinox days from 2028 to 2099")
    void equinoxes() {
        for (int i = 0; i < NAOJ_EQUINOXES.length; i += 2) {
            final LocalDate vernal = LocalDate.parse(NAOJ_EQUINOXES[i]);
            final LocalDate autumnal = LocalDate.parse(NAOJ_EQUINOXES[i + 1]);
            assertThat(TokyoCalendar.VERNAL_EQUINOX_DAY.dateForYear(vernal.getYear())).isEqualTo(vernal);
            assertThat(TokyoCalendar.AUTUMNAL_EQUINOX_DAY.dateForYear(autumnal.getYear())).isEqualTo(autumnal);
            assertThat(calendar.isHoliday(vernal)).as("%s", vernal).isTrue();
            assertThat(calendar.isHoliday(autumnal)).as("%s", autumnal).isTrue();
        }
    }

    @Test
    @DisplayName("covers 1990 to 2099, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(1990, 2099));
    }
}
