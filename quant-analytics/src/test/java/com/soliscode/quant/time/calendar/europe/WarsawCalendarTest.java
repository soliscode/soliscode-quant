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

@DisplayName("Tests for WarsawCalendar")
class WarsawCalendarTest {

    private final Calendar calendar = new WarsawCalendar();

    /// The weekdays of 2006 to 2026 on which the Narodowy Bank Polski published no table A, from its data service
    /// (`https://api.nbp.pl/api/exchangerates/rates/a/eur/2026-01-01/2026-12-31/`). The days of 2020 are those of its
    /// SORBNET2 schedule too.
    @Test
    @DisplayName("is closed on the weekdays without a rate of the Narodowy Bank Polski")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2006, "2006-04-17", "2006-05-01", "2006-05-03", "2006-06-15", "2006-08-15",
            "2006-11-01", "2006-12-25", "2006-12-26");
        assertWeekdayHolidays(calendar, 2007, "2007-01-01", "2007-04-09", "2007-05-01", "2007-05-03", "2007-06-07",
            "2007-08-15", "2007-11-01", "2007-12-25", "2007-12-26");
        assertWeekdayHolidays(calendar, 2008, "2008-01-01", "2008-03-24", "2008-05-01", "2008-05-22", "2008-08-15",
            "2008-11-11", "2008-12-25", "2008-12-26");
        assertWeekdayHolidays(calendar, 2009, "2009-01-01", "2009-04-13", "2009-05-01", "2009-06-11", "2009-11-11",
            "2009-12-25");
        assertWeekdayHolidays(calendar, 2010, "2010-01-01", "2010-04-05", "2010-05-03", "2010-06-03", "2010-11-01",
            "2010-11-11");
        assertWeekdayHolidays(calendar, 2011, "2011-01-06", "2011-04-25", "2011-05-03", "2011-06-23", "2011-08-15",
            "2011-11-01", "2011-11-11", "2011-12-26");
        assertWeekdayHolidays(calendar, 2012, "2012-01-06", "2012-04-09", "2012-05-01", "2012-05-03", "2012-06-07",
            "2012-08-15", "2012-11-01", "2012-12-25", "2012-12-26");
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-04-01", "2013-05-01", "2013-05-03", "2013-05-30",
            "2013-08-15", "2013-11-01", "2013-11-11", "2013-12-25", "2013-12-26");
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-01-06", "2014-04-21", "2014-05-01", "2014-06-19",
            "2014-08-15", "2014-11-11", "2014-12-25", "2014-12-26");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-01-06", "2015-04-06", "2015-05-01", "2015-06-04",
            "2015-11-11", "2015-12-25");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-01-06", "2016-03-28", "2016-05-03", "2016-05-26",
            "2016-08-15", "2016-11-01", "2016-11-11", "2016-12-26");
        assertWeekdayHolidays(calendar, 2017, "2017-01-06", "2017-04-17", "2017-05-01", "2017-05-03", "2017-06-15",
            "2017-08-15", "2017-11-01", "2017-12-25", "2017-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-04-02", "2018-05-01", "2018-05-03", "2018-05-31",
            "2018-08-15", "2018-11-01", "2018-12-25", "2018-12-26");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-04-22", "2019-05-01", "2019-05-03", "2019-06-20",
            "2019-08-15", "2019-11-01", "2019-11-11", "2019-12-25", "2019-12-26");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-01-06", "2020-04-13", "2020-05-01", "2020-06-11",
            "2020-11-11", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-01-06", "2021-04-05", "2021-05-03", "2021-06-03",
            "2021-11-01", "2021-11-11");
        assertWeekdayHolidays(calendar, 2022, "2022-01-06", "2022-04-18", "2022-05-03", "2022-06-16", "2022-08-15",
            "2022-11-01", "2022-11-11", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-01-06", "2023-04-10", "2023-05-01", "2023-05-03", "2023-06-08",
            "2023-08-15", "2023-11-01", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-04-01", "2024-05-01", "2024-05-03", "2024-05-30",
            "2024-08-15", "2024-11-01", "2024-11-11", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-01-06", "2025-04-21", "2025-05-01", "2025-06-19",
            "2025-08-15", "2025-11-11", "2025-12-24", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-01-06", "2026-04-06", "2026-05-01", "2026-06-04",
            "2026-11-11", "2026-12-24", "2026-12-25");
    }

    /// Danske Bank, *Bank holidays 2027*, its Polish days; its edition of 2026 agrees with the Narodowy Bank Polski's
    /// rates.
    @Test
    @DisplayName("has the bank holidays published for 2027")
    void bankList() {
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-01-06", "2027-03-29", "2027-05-03", "2027-05-27",
            "2027-11-01", "2027-11-11", "2027-12-24");
    }

    /// Table 219/A/NBP/2018 is of 12 November 2018, a day off work by statute. The Narodowy Bank Polski published rates
    /// on the others too: Epiphany before 2011, 24 December before 2025, Good Friday, 2 May and New Year's Eve.
    @ParameterizedTest
    @ValueSource(strings = {
        "2018-11-12", "2010-01-06", "2024-12-24", "2026-04-03", "2025-05-02", "2026-12-31"})
    @DisplayName("is open on the days that are easily taken for holidays")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2006 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2006, 2199));
    }
}
