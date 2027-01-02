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

/// Budapest bank business days (the ISDA business centre HUBU): the days that are neither public holidays nor the
/// rest days that each year's decree sets. A holiday at a weekend is not moved.
///
/// - New Year's Day, 15 March, Easter Monday, 1 May, Whit Monday, 20 August, 23 October, 1 November, 25 and 26
///   December: the Labour Code (Act I of 2012), section 102(1). Good Friday, from 2017: Act XIII of 2017. 24
///   December, from 2026: Act LXXII of 2026.
/// - The weekdays that the decree of each year makes rest days in exchange for a working Saturday, a table: decrees
///   28/2012, 33/2013, 28/2014, 18/2015 and 9/2017 NGM, 6/2018 and 7/2019 PM, 14/2020 and 23/2021 ITM, 15/2023 GFM,
///   11/2024 NGM, and 10/2025 NGM as amended by 4/2026 SZCSM (`https://njt.jog.gov.hu`). 2017, 2023 and 2027 have
///   none, and KELER, the central depository, says that "there will be no Saturday workday in 2027".
///
/// **The working Saturdays are not business days here**, by decision of this library (F-008 D-23). Forint payments
/// are made on them, in the payment system VIBER. But the Magyar Nemzeti Bank's order of submission says of foreign
/// exchange that "a szombati munkanap nem minősül üzleti napnak", it publishes no exchange rate on them, and the
/// exchange is shut. New Year's Eve is a business day unless the decree makes it a rest day.
///
/// It covers 2013 to 2027: 2013 is the first whole year of the Labour Code, in force from 1 July 2012, and a decree
/// for 2028 is due by 31 October 2027.
public final class BudapestCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Budapest";

    private static final YearRange YEARS = new YearRange(2013, 2027);

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.fixed("Revolution Day of 1848", Month.MARCH, 15),
        Holidays.startingIn(WesternHolidays.GOOD_FRIDAY, 2017),
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.WHIT_MONDAY,
        Holidays.fixed("St Stephen's Day, 20 August", Month.AUGUST, 20),
        Holidays.fixed("Revolution Day of 1956", Month.OCTOBER, 23),
        WesternHolidays.ALL_SAINTS_DAY,
        Holidays.startingIn(WesternHolidays.CHRISTMAS_EVE, 2026),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY,
        Holidays.published("Exchanged rest days", YEARS,
            "2013-08-19", "2013-12-24", "2013-12-27", "2014-05-02", "2014-10-24", "2014-12-24", "2015-01-02",
            "2015-08-21", "2015-12-24", "2016-03-14", "2016-10-31", "2018-03-16", "2018-04-30", "2018-10-22",
            "2018-11-02", "2018-12-24", "2018-12-31", "2019-08-19", "2019-12-24", "2019-12-27", "2020-08-21",
            "2020-12-24", "2021-12-24", "2022-03-14", "2022-10-31", "2024-08-19", "2024-12-24", "2024-12-27",
            "2025-05-02", "2025-10-24", "2025-12-24", "2026-01-02", "2026-08-21"));

    /// Creates the calendar.
    public BudapestCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
