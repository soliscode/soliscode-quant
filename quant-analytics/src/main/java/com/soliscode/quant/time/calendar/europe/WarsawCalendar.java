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

/// Warsaw bank business days (the ISDA business centre PLWA): the days on which SORBNET2, the payment system of the
/// Narodowy Bank Polski (NBP), operates, every day but Saturdays, Sundays and "dni określone ustawą z dnia 18
/// stycznia 1951 r." (the SORBNET2 schedule, January 2020). A holiday at a weekend is not moved.
///
/// - New Year's Day, Easter Monday, 1 and 3 May, Corpus Christi, 15 August, 1 and 11 November, 25 and 26 December:
///   the Act of 18 January 1951 on days off work, article 1 (Dz.U. 2020, item 1920).
/// - Epiphany, from 2011: Dz.U. 2010, item 1459. Christmas Eve, from 2025: Dz.U. 2024, item 1965.
///
/// 12 November 2018 is a business day: an Act made it a day off work (Dz.U. 2018, item 2117), but the payment
/// systems operated and the NBP published its rates (table 219/A/NBP/2018). Good Friday, 2 May and New Year's Eve
/// are business days too.
///
/// It covers 2006 to 2199. The NBP published no rates on 8 April 2005, the funeral of John Paul II, and no notice
/// of a closing was found, so the calendar starts the year after; the Easter table ends in 2199.
public final class WarsawCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Warsaw";

    private static final YearRange YEARS = new YearRange(2006, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.startingIn(WesternHolidays.EPIPHANY, 2011),
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Constitution Day", Month.MAY, 3),
        WesternHolidays.CORPUS_CHRISTI,
        WesternHolidays.ASSUMPTION_DAY,
        WesternHolidays.ALL_SAINTS_DAY,
        Holidays.fixed("Independence Day", Month.NOVEMBER, 11),
        Holidays.startingIn(WesternHolidays.CHRISTMAS_EVE, 2025),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public WarsawCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
