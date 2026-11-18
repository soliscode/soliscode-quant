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

/// Singapore bank business days (the ISDA business centre SGSI): the public holidays of the Holidays Act 1998, and
/// Saturdays, on which there has been "no crediting or debiting of customer accounts with cheques, GIRO or Interbank
/// funds transfers" since the five-day clearing week began on 15 May 2006 (The Association of Banks in Singapore,
/// *Consumer banking*). 31 December, when most branches close at 11.30 am, is a business day.
///
/// The public holidays of a fixed date or a date set from Easter are rules: New Year's Day, Good Friday, Labour
/// Day, National Day (9 August) and Christmas Day. The others are a table of the dates the Ministry of Manpower
/// publishes each year: Chinese New Year (two days), Hari Raya Puasa, Hari Raya Haji, Vesak Day, Deepavali, and
/// every substitute: "if any day specified in the Schedule falls on a Sunday, the day next following not being itself
/// a public holiday is declared a public holiday" (s 4(2)), so Chinese New Year on a Sunday and a Monday gives the
/// Tuesday (24 January 2023). A holiday on a Saturday is not moved. The table takes the revised dates: Hari Raya
/// Puasa on 3 May and Hari Raya Haji on 10 July 2022, and Vesak Day on 2 June 2023. The days declared under s 5 or
/// by the elections Acts are a record of their own: the polling days of 7 May and 27 August 2011, 11 September 2015,
/// 10 July 2020, 1 September 2023 and 3 May 2025, and the SG50 holiday of 7 August 2015.
///
/// The table is the Ministry of Manpower's *Public holidays* lists for 2010 to 2027
/// (`https://www.mom.gov.sg/employment-practices/public-holidays`, and its press releases), but for 2024, which is
/// from MOM's dataset on data.gov.sg (`d_4e19214c3a5288eab7a27235f43da4fa`): no MOM page was found for it, and the
/// dataset is known to leave out two substitutes of 2022.
///
/// It covers 2010 to 2027: the first year whose list was found, to the last year published.
///
/// @since 0.1.1
public final class SingaporeCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Singapore";

    private static final YearRange YEARS = new YearRange(2010, 2027);

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("National Day", Month.AUGUST, 9),
        WesternHolidays.CHRISTMAS_DAY,
        Holidays.published("Public holidays", YEARS,
            "2010-02-14", "2010-02-15", "2010-02-16", "2010-05-28", "2010-09-10", "2010-11-05", "2010-11-17",
            "2011-02-03", "2011-02-04", "2011-05-02", "2011-05-17", "2011-08-30", "2011-10-26", "2011-11-06",
            "2011-11-07", "2011-12-26", "2012-01-02", "2012-01-23", "2012-01-24", "2012-05-05", "2012-08-19",
            "2012-08-20", "2012-10-26", "2012-11-13", "2013-02-10", "2013-02-11", "2013-02-12", "2013-05-24",
            "2013-08-08", "2013-10-15", "2013-11-02", "2014-01-31", "2014-02-01", "2014-05-13", "2014-07-28",
            "2014-10-05", "2014-10-06", "2014-10-22", "2015-02-19", "2015-02-20", "2015-06-01", "2015-07-17",
            "2015-08-10", "2015-09-24", "2015-11-10", "2016-02-08", "2016-02-09", "2016-05-02", "2016-05-21",
            "2016-07-06", "2016-09-12", "2016-10-29", "2016-12-26", "2017-01-02", "2017-01-28", "2017-01-29",
            "2017-01-30", "2017-05-10", "2017-06-25", "2017-06-26", "2017-09-01", "2017-10-18", "2018-02-16",
            "2018-02-17", "2018-05-29", "2018-06-15", "2018-08-22", "2018-11-06", "2019-02-05", "2019-02-06",
            "2019-05-19", "2019-05-20", "2019-06-05", "2019-08-11", "2019-08-12", "2019-10-27", "2019-10-28",
            "2020-01-25", "2020-01-26", "2020-01-27", "2020-05-07", "2020-05-24", "2020-05-25", "2020-07-31",
            "2020-08-10", "2020-11-14", "2021-02-12", "2021-02-13", "2021-05-13", "2021-05-26", "2021-07-20",
            "2021-11-04", "2022-02-01", "2022-02-02", "2022-05-02", "2022-05-03", "2022-05-15", "2022-05-16",
            "2022-07-10", "2022-07-11", "2022-10-24", "2022-12-26", "2023-01-02", "2023-01-22", "2023-01-23",
            "2023-01-24", "2023-04-22", "2023-06-02", "2023-06-29", "2023-11-12", "2023-11-13", "2024-02-10",
            "2024-02-11", "2024-02-12", "2024-04-10", "2024-05-22", "2024-06-17", "2024-10-31", "2025-01-29",
            "2025-01-30", "2025-03-31", "2025-05-12", "2025-06-07", "2025-10-20", "2026-02-17", "2026-02-18",
            "2026-03-21", "2026-05-27", "2026-05-31", "2026-06-01", "2026-08-10", "2026-11-08", "2026-11-09",
            "2027-02-06", "2027-02-07", "2027-02-08", "2027-03-10", "2027-05-17", "2027-05-20", "2027-10-28"),
        Holidays.oneOff("Polling days and declared public holidays", "2011-05-07", "2011-08-27", "2015-08-07",
            "2015-09-11", "2020-07-10", "2023-09-01", "2025-05-03"));

    /// Creates the calendar.
    public SingaporeCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
