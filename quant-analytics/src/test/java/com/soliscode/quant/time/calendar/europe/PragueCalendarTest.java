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

@DisplayName("Tests for PragueCalendar")
class PragueCalendarTest {

    private final Calendar calendar = new PragueCalendar();

    /// The weekdays of 2001 to 2026 on which the Czech National Bank published no exchange rates, from its file for
    /// each year (`https://www.cnb.cz/.../kurzy-devizoveho-trhu/rok.txt?rok=2026`): it publishes them on every working
    /// day. No list of its closing days was found. Good Friday 2015, 3 April, has rates.
    @Test
    @DisplayName("is closed on the weekdays without a rate of the Czech National Bank")
    void publishedYears() {
        assertWeekdayHolidays(calendar, 2001, "2001-01-01", "2001-04-16", "2001-05-01", "2001-05-08", "2001-07-05",
            "2001-07-06", "2001-09-28", "2001-12-24", "2001-12-25", "2001-12-26");
        assertWeekdayHolidays(calendar, 2002, "2002-01-01", "2002-04-01", "2002-05-01", "2002-05-08", "2002-07-05",
            "2002-10-28", "2002-12-24", "2002-12-25", "2002-12-26");
        assertWeekdayHolidays(calendar, 2003, "2003-01-01", "2003-04-21", "2003-05-01", "2003-05-08", "2003-10-28",
            "2003-11-17", "2003-12-24", "2003-12-25", "2003-12-26");
        assertWeekdayHolidays(calendar, 2004, "2004-01-01", "2004-04-12", "2004-07-05", "2004-07-06", "2004-09-28",
            "2004-10-28", "2004-11-17", "2004-12-24");
        assertWeekdayHolidays(calendar, 2005, "2005-03-28", "2005-07-05", "2005-07-06", "2005-09-28", "2005-10-28",
            "2005-11-17", "2005-12-26");
        assertWeekdayHolidays(calendar, 2006, "2006-04-17", "2006-05-01", "2006-05-08", "2006-07-05", "2006-07-06",
            "2006-09-28", "2006-11-17", "2006-12-25", "2006-12-26");
        assertWeekdayHolidays(calendar, 2007, "2007-01-01", "2007-04-09", "2007-05-01", "2007-05-08", "2007-07-05",
            "2007-07-06", "2007-09-28", "2007-12-24", "2007-12-25", "2007-12-26");
        assertWeekdayHolidays(calendar, 2008, "2008-01-01", "2008-03-24", "2008-05-01", "2008-05-08", "2008-10-28",
            "2008-11-17", "2008-12-24", "2008-12-25", "2008-12-26");
        assertWeekdayHolidays(calendar, 2009, "2009-01-01", "2009-04-13", "2009-05-01", "2009-05-08", "2009-07-06",
            "2009-09-28", "2009-10-28", "2009-11-17", "2009-12-24", "2009-12-25");
        assertWeekdayHolidays(calendar, 2010, "2010-01-01", "2010-04-05", "2010-07-05", "2010-07-06", "2010-09-28",
            "2010-10-28", "2010-11-17", "2010-12-24");
        assertWeekdayHolidays(calendar, 2011, "2011-04-25", "2011-07-05", "2011-07-06", "2011-09-28", "2011-10-28",
            "2011-11-17", "2011-12-26");
        assertWeekdayHolidays(calendar, 2012, "2012-04-09", "2012-05-01", "2012-05-08", "2012-07-05", "2012-07-06",
            "2012-09-28", "2012-12-24", "2012-12-25", "2012-12-26");
        assertWeekdayHolidays(calendar, 2013, "2013-01-01", "2013-04-01", "2013-05-01", "2013-05-08", "2013-07-05",
            "2013-10-28", "2013-12-24", "2013-12-25", "2013-12-26");
        assertWeekdayHolidays(calendar, 2014, "2014-01-01", "2014-04-21", "2014-05-01", "2014-05-08", "2014-10-28",
            "2014-11-17", "2014-12-24", "2014-12-25", "2014-12-26");
        assertWeekdayHolidays(calendar, 2015, "2015-01-01", "2015-04-06", "2015-05-01", "2015-05-08", "2015-07-06",
            "2015-09-28", "2015-10-28", "2015-11-17", "2015-12-24", "2015-12-25");
        assertWeekdayHolidays(calendar, 2016, "2016-01-01", "2016-03-25", "2016-03-28", "2016-07-05", "2016-07-06",
            "2016-09-28", "2016-10-28", "2016-11-17", "2016-12-26");
        assertWeekdayHolidays(calendar, 2017, "2017-04-14", "2017-04-17", "2017-05-01", "2017-05-08", "2017-07-05",
            "2017-07-06", "2017-09-28", "2017-11-17", "2017-12-25", "2017-12-26");
        assertWeekdayHolidays(calendar, 2018, "2018-01-01", "2018-03-30", "2018-04-02", "2018-05-01", "2018-05-08",
            "2018-07-05", "2018-07-06", "2018-09-28", "2018-12-24", "2018-12-25", "2018-12-26");
        assertWeekdayHolidays(calendar, 2019, "2019-01-01", "2019-04-19", "2019-04-22", "2019-05-01", "2019-05-08",
            "2019-07-05", "2019-10-28", "2019-12-24", "2019-12-25", "2019-12-26");
        assertWeekdayHolidays(calendar, 2020, "2020-01-01", "2020-04-10", "2020-04-13", "2020-05-01", "2020-05-08",
            "2020-07-06", "2020-09-28", "2020-10-28", "2020-11-17", "2020-12-24", "2020-12-25");
        assertWeekdayHolidays(calendar, 2021, "2021-01-01", "2021-04-02", "2021-04-05", "2021-07-05", "2021-07-06",
            "2021-09-28", "2021-10-28", "2021-11-17", "2021-12-24");
        assertWeekdayHolidays(calendar, 2022, "2022-04-15", "2022-04-18", "2022-07-05", "2022-07-06", "2022-09-28",
            "2022-10-28", "2022-11-17", "2022-12-26");
        assertWeekdayHolidays(calendar, 2023, "2023-04-07", "2023-04-10", "2023-05-01", "2023-05-08", "2023-07-05",
            "2023-07-06", "2023-09-28", "2023-11-17", "2023-12-25", "2023-12-26");
        assertWeekdayHolidays(calendar, 2024, "2024-01-01", "2024-03-29", "2024-04-01", "2024-05-01", "2024-05-08",
            "2024-07-05", "2024-10-28", "2024-12-24", "2024-12-25", "2024-12-26");
        assertWeekdayHolidays(calendar, 2025, "2025-01-01", "2025-04-18", "2025-04-21", "2025-05-01", "2025-05-08",
            "2025-10-28", "2025-11-17", "2025-12-24", "2025-12-25", "2025-12-26");
        assertWeekdayHolidays(calendar, 2026, "2026-01-01", "2026-04-03", "2026-04-06", "2026-05-01", "2026-05-08",
            "2026-07-06", "2026-09-28", "2026-10-28", "2026-11-17", "2026-12-24", "2026-12-25");
    }

    /// The Prague Stock Exchange's trading calendar for 2027
    /// (`https://www.pse.cz/en/trading/trading-information/trading-calendar`), without 31 December, the exchange's own
    /// closing.
    @Test
    @DisplayName("has the holidays of the exchange for 2027")
    void exchangeList() {
        assertWeekdayHolidays(calendar, 2027, "2027-01-01", "2027-03-26", "2027-03-29", "2027-07-05", "2027-07-06",
            "2027-09-28", "2027-10-28", "2027-11-17", "2027-12-24");
    }

    /// The Czech National Bank published rates on each.
    @ParameterizedTest
    @ValueSource(strings = {
        "2015-04-03", "2001-04-13", "2015-12-31", "2026-12-31"})
    @DisplayName("is open on New Year's Eve, and on Good Friday before 2016")
    void businessDays(final LocalDate date) {
        assertThat(calendar.isBusinessDay(date)).isTrue();
    }

    @Test
    @DisplayName("covers 2001 to 2199, and throws outside them")
    void coveredYears() {
        assertCoveredYears(calendar, new YearRange(2001, 2199));
    }
}
