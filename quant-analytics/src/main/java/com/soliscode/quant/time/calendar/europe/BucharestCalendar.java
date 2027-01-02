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
import com.soliscode.quant.time.calendar.orthodox.OrthodoxHolidays;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Bucharest bank business days (the ISDA business centre ROBU): the days on which ReGIS, the National Bank of
/// Romania's payment system, operates, "daily, with the exception of Saturdays, Sundays and official national
/// holidays" (the ReGIS rules, 16 November 2026). The holidays are those of the Labour Code (Law 53/2003), article
/// 139, with Orthodox Easter. A holiday at a weekend is not moved.
///
/// - 1 and 2 January, Easter Monday, 1 May, Whit Monday, 15 August, 1 December, 25 and 26 December. Whit Monday and
///   15 August are from 2009 (Law 202/2008).
/// - St Andrew's Day (30 November), from 2012: Law 147/2012.
/// - Unification Day (24 January) and Children's Day (1 June), from 2017: Laws 176/2016 and 220/2016.
/// - Good Friday, from 2018: Law 64/2018.
/// - Epiphany and St John's Day (6 and 7 January), from 2024: Law 52/2023.
/// - 3 January 2012, which the National Bank declared a non-banking day (Circular 43 of 7 December 2011).
///
/// The bridge days that the government gives to public employees are business days, and so is New Year's Eve,
/// though the exchange may be shut. The Labour Inspectorate publishes the list of article 139 as it stands; the
/// contents of Laws 202/2008, 64/2018 and 52/2023 were read in summaries, and the National Bank's daily rates agree
/// with the first year of each.
///
/// It covers 2009 to 2199: 2009 is the first year of Law 202/2008's days, and the years for which Orthodox Easter
/// is given end in 2199.
public final class BucharestCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Bucharest";

    private static final YearRange YEARS = new YearRange(2009, OrthodoxHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.fixed("2 January", Month.JANUARY, 2),
        Holidays.startingIn(WesternHolidays.EPIPHANY, 2024),
        Holidays.startingIn(Holidays.fixed("St John's Day", Month.JANUARY, 7), 2024),
        Holidays.startingIn(Holidays.fixed("Unification Day", Month.JANUARY, 24), 2017),
        Holidays.startingIn(OrthodoxHolidays.GOOD_FRIDAY, 2018),
        OrthodoxHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.startingIn(Holidays.fixed("Children's Day", Month.JUNE, 1), 2017),
        OrthodoxHolidays.WHIT_MONDAY,
        WesternHolidays.ASSUMPTION_DAY,
        Holidays.startingIn(Holidays.fixed("St Andrew's Day", Month.NOVEMBER, 30), 2012),
        Holidays.fixed("National Day", Month.DECEMBER, 1),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY,
        Holidays.oneOff("Non-banking day", "2012-01-03"));

    /// Creates the calendar.
    public BucharestCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
