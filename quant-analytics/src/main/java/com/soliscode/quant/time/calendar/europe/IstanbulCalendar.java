/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.europe;

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Istanbul bank business days (the ISDA business centre TRIS): the days that are not public holidays for the whole
/// day, by Law 2429 on national and general holidays. A holiday at a weekend is not moved.
///
/// - 1 January, 23 April, 1 May, 19 May, 30 August and 29 October: Law 2429, articles 1 and 2. 15 July, from 2017:
///   Law 6752, in force from 29 October 2016.
/// - The weekdays of the feasts of Ramazan (three days) and Kurban (four days), a table: Borsa İstanbul's *Resmi
///   Tatil Günleri* for 2012 to 2027 (`https://borsaistanbul.com/resmi-tatil-gunleri`), and the *Resmi Tatiller* of
///   the Diyanet, the state's authority on religious dates, for 2028 to 2035
///   (`https://vakithesaplama.diyanet.gov.tr`), which agree with the exchange's for 2023 to 2027.
///
/// **The half days are business days**, by decision of this library (F-008 D-21): 28 October and the eves of the
/// two feasts, when the holiday begins at 13:00. The central bank's payment systems are open until then, lira bonds
/// settle and the overnight rate TLREF is published. But dollars and euros are not settled, shares do not settle,
/// and the central bank publishes no exchange rate. The days given to public employees as administrative leave are
/// business days too.
///
/// It covers 2012 to 2035, the years of the two lists.
public final class IstanbulCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Istanbul";

    private static final YearRange YEARS = new YearRange(2012, 2035);

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.fixed("National Sovereignty and Children's Day", Month.APRIL, 23),
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Youth and Sports Day", Month.MAY, 19),
        Holidays.startingIn(Holidays.fixed("Democracy and National Unity Day", Month.JULY, 15), 2017),
        Holidays.fixed("Victory Day", Month.AUGUST, 30),
        Holidays.fixed("Republic Day", Month.OCTOBER, 29),
        Holidays.published("Ramazan and Kurban", YEARS,
            "2012-08-20", "2012-08-21", "2012-10-25", "2012-10-26", "2013-08-08", "2013-08-09", "2013-10-15",
            "2013-10-16", "2013-10-17", "2013-10-18", "2014-07-28", "2014-07-29", "2014-07-30", "2014-10-06",
            "2014-10-07", "2015-07-17", "2015-09-24", "2015-09-25", "2016-07-05", "2016-07-06", "2016-07-07",
            "2016-09-12", "2016-09-13", "2016-09-14", "2016-09-15", "2017-06-26", "2017-06-27", "2017-09-01",
            "2017-09-04", "2018-06-15", "2018-08-21", "2018-08-22", "2018-08-23", "2018-08-24", "2019-06-04",
            "2019-06-05", "2019-06-06", "2019-08-12", "2019-08-13", "2019-08-14", "2020-05-25", "2020-05-26",
            "2020-07-31", "2020-08-03", "2021-05-13", "2021-05-14", "2021-07-20", "2021-07-21", "2021-07-22",
            "2021-07-23", "2022-05-02", "2022-05-03", "2022-05-04", "2022-07-11", "2022-07-12", "2023-04-21",
            "2023-06-28", "2023-06-29", "2023-06-30", "2024-04-10", "2024-04-11", "2024-04-12", "2024-06-17",
            "2024-06-18", "2024-06-19", "2025-03-31", "2025-04-01", "2025-06-06", "2025-06-09", "2026-03-20",
            "2026-05-27", "2026-05-28", "2026-05-29", "2027-03-09", "2027-03-10", "2027-03-11", "2027-05-17",
            "2027-05-18", "2027-05-19", "2028-02-28", "2028-05-05", "2028-05-08", "2029-02-14", "2029-02-15",
            "2029-02-16", "2029-04-24", "2029-04-25", "2029-04-26", "2029-04-27", "2030-02-04", "2030-02-05",
            "2030-02-06", "2030-04-15", "2030-04-16", "2031-01-24", "2031-04-02", "2031-04-03", "2031-04-04",
            "2032-01-14", "2032-01-15", "2032-01-16", "2032-03-22", "2032-03-23", "2032-03-24", "2032-03-25",
            "2033-01-03", "2033-01-04", "2033-03-11", "2033-03-14", "2033-12-23", "2034-03-01", "2034-03-02",
            "2034-03-03", "2034-12-12", "2034-12-13", "2034-12-14", "2035-02-19", "2035-02-20", "2035-02-21",
            "2035-12-03"));

    /// Creates the calendar.
    public IstanbulCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
