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

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Hong Kong bank business days (the ISDA business centre HKHK): the general holidays of the General Holidays
/// Ordinance (Cap. 149), on which "all banks ... need not open" (the Government's announcement of 17 July 2015), and
/// Saturdays, on which interbank clearing and settlement have not run since the five-day clearing week began on
/// 4 September 2006 (HKEx, as reported by news.gov.hk on 26 July 2006).
///
/// The general holidays of a fixed date or a date set from Easter are rules: 1 January, Good Friday, the day
/// following Good Friday, Easter Monday, 1 May, 1 July, 1 October and 25 December. The others are a table of the
/// dates the Government publishes each year: the Lunar New Year, Ching Ming, Buddha's Birthday, Tuen Ng, the day
/// following Mid-Autumn, Chung Yeung, the first weekday after Christmas Day, and every substitute. A general holiday
/// on a Sunday is observed on the next day that is not a general holiday, with the Ordinance's own rules for the
/// Lunar New Year and Mid-Autumn as amended in 2011, and one on a Saturday is not moved; the table holds the dates
/// those rules give. The one-off general holiday of 3 September 2015 (Special Holiday (3 September 2015) Ordinance)
/// is a record of its own. Days closed under a typhoon or black rainstorm warning are not holidays.
///
/// The table is the lists *General holidays for YYYY* the Government published for 2007 to 2027
/// (`https://www.info.gov.hk/gia/general/`, and `https://www.gov.hk/en/about/abouthk/holiday/YYYY.htm`).
///
/// It covers 2007 to 2027: the first full year of the five-day clearing week, to the last year published.
///
/// @since 0.1.1
public final class HongKongCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Hong Kong";

    private static final YearRange YEARS = new YearRange(2007, 2027);

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.easter("The day following Good Friday", -1),
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("HKSAR Establishment Day", Month.JULY, 1),
        Holidays.fixed("National Day", Month.OCTOBER, 1),
        WesternHolidays.CHRISTMAS_DAY,
        Holidays.published("General holidays", YEARS,
            "2007-02-17", "2007-02-19", "2007-02-20", "2007-04-05", "2007-05-24", "2007-06-19", "2007-07-02",
            "2007-09-26", "2007-10-19", "2007-12-26", "2008-02-07", "2008-02-08", "2008-02-09", "2008-04-04",
            "2008-05-12", "2008-06-09", "2008-09-15", "2008-10-07", "2008-12-26", "2009-01-26", "2009-01-27",
            "2009-01-28", "2009-04-04", "2009-05-02", "2009-05-28", "2009-10-03", "2009-10-26", "2009-12-26",
            "2010-02-13", "2010-02-15", "2010-02-16", "2010-04-06", "2010-05-21", "2010-06-16", "2010-09-23",
            "2010-10-16", "2010-12-27", "2011-02-03", "2011-02-04", "2011-02-05", "2011-04-05", "2011-05-02",
            "2011-05-10", "2011-06-06", "2011-09-13", "2011-10-05", "2011-12-26", "2011-12-27", "2012-01-02",
            "2012-01-23", "2012-01-24", "2012-01-25", "2012-04-04", "2012-04-28", "2012-06-23", "2012-07-02",
            "2012-10-02", "2012-10-23", "2012-12-26", "2013-02-11", "2013-02-12", "2013-02-13", "2013-04-04",
            "2013-05-17", "2013-06-12", "2013-09-20", "2013-10-14", "2013-12-26", "2014-01-31", "2014-02-01",
            "2014-02-03", "2014-04-05", "2014-05-06", "2014-06-02", "2014-09-09", "2014-10-02", "2014-12-26",
            "2015-02-19", "2015-02-20", "2015-02-21", "2015-04-07", "2015-05-25", "2015-06-20", "2015-09-28",
            "2015-10-21", "2015-12-26", "2016-02-08", "2016-02-09", "2016-02-10", "2016-04-04", "2016-05-02",
            "2016-05-14", "2016-06-09", "2016-09-16", "2016-10-10", "2016-12-26", "2016-12-27", "2017-01-02",
            "2017-01-28", "2017-01-30", "2017-01-31", "2017-04-04", "2017-05-03", "2017-05-30", "2017-10-02",
            "2017-10-05", "2017-10-28", "2017-12-26", "2018-02-16", "2018-02-17", "2018-02-19", "2018-04-05",
            "2018-05-22", "2018-06-18", "2018-07-02", "2018-09-25", "2018-10-17", "2018-12-26", "2019-02-05",
            "2019-02-06", "2019-02-07", "2019-04-05", "2019-05-13", "2019-06-07", "2019-09-14", "2019-10-07",
            "2019-12-26", "2020-01-25", "2020-01-27", "2020-01-28", "2020-04-04", "2020-04-30", "2020-06-25",
            "2020-10-02", "2020-10-26", "2020-12-26", "2021-02-12", "2021-02-13", "2021-02-15", "2021-04-06",
            "2021-05-19", "2021-06-14", "2021-09-22", "2021-10-14", "2021-12-27", "2022-02-01", "2022-02-02",
            "2022-02-03", "2022-04-05", "2022-05-02", "2022-05-09", "2022-06-03", "2022-09-12", "2022-10-04",
            "2022-12-26", "2022-12-27", "2023-01-02", "2023-01-23", "2023-01-24", "2023-01-25", "2023-04-05",
            "2023-05-26", "2023-06-22", "2023-09-30", "2023-10-02", "2023-10-23", "2023-12-26", "2024-02-10",
            "2024-02-12", "2024-02-13", "2024-04-04", "2024-05-15", "2024-06-10", "2024-09-18", "2024-10-11",
            "2024-12-26", "2025-01-29", "2025-01-30", "2025-01-31", "2025-04-04", "2025-05-05", "2025-05-31",
            "2025-10-07", "2025-10-29", "2025-12-26", "2026-02-17", "2026-02-18", "2026-02-19", "2026-04-07",
            "2026-05-25", "2026-06-19", "2026-09-26", "2026-10-19", "2026-12-26", "2027-02-06", "2027-02-08",
            "2027-02-09", "2027-04-05", "2027-05-13", "2027-06-09", "2027-09-16", "2027-10-08", "2027-12-27"),
        Holidays.oneOff("Special general holidays", "2015-09-03"));

    /// Creates the calendar.
    public HongKongCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
