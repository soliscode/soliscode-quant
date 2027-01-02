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

/// Prague bank business days (the ISDA business centre CZPR): the days on which CERTIS, the Czech National Bank's
/// payment system, operates, "každý kalendářní den, který není dnem pracovního klidu nebo pracovního volna v České
/// republice" (the CERTIS rules, annex 3, version 8). A holiday at a weekend is not moved.
///
/// - New Year's Day, Easter Monday, 1 May, Liberation Day (8 May), Cyril and Methodius Day (5 July), Jan Hus Day (6
///   July), Statehood Day (28 September), Independence Day (28 October), Freedom and Democracy Day (17 November),
///   and 24, 25 and 26 December: Act 245/2000 Sb., sections 1 and 2.
/// - Good Friday, from 2016: Act 359/2015 Sb., in force from December 2015.
///
/// New Year's Eve is a business day, though the exchange is shut.
///
/// It covers 2001 to 2199: 2001 is the first whole year of the Act, in force from 9 August 2000, and the Easter
/// table ends in 2199.
public final class PragueCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Prague";

    private static final YearRange YEARS = new YearRange(2001, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.startingIn(WesternHolidays.GOOD_FRIDAY, 2016),
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Liberation Day", Month.MAY, 8),
        Holidays.fixed("Cyril and Methodius Day", Month.JULY, 5),
        Holidays.fixed("Jan Hus Day", Month.JULY, 6),
        Holidays.fixed("Statehood Day", Month.SEPTEMBER, 28),
        Holidays.fixed("Independence Day", Month.OCTOBER, 28),
        Holidays.fixed("Freedom and Democracy Day", Month.NOVEMBER, 17),
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public PragueCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
