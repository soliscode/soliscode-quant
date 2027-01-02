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

/// Helsinki bank business days (the ISDA business centre FIHE): the days that are not among the Bank of Finland's
/// *National holidays when banks are closed* (`https://www.suomenpankki.fi/en/money-and-payments/bank-holidays`,
/// read for 2026 to 2028). A holiday at a weekend is not moved.
///
/// - New Year's Day, Epiphany, Good Friday, Easter Monday, Ascension Day, Christmas Day and Boxing Day: Church Act
///   (Kirkkolaki) 652/2023, chapter 1, section 6, and 1054/1993 before it. Its other days, Midsummer Day and All
///   Saints' Day among them, are always at a weekend.
/// - 1 May: Act 272/1944. Independence Day, 6 December: Act 388/1937.
/// - Midsummer Eve (the Friday from 19 to 25 June) and Christmas Eve, by the finance sector's collective agreement:
///   "Juhannusaatto ja jouluaatto ovat vapaapäiviä" (the agreements from 25 March 2018 and for 2020 to 2022).
///
/// New Year's Eve is a business day, though the exchange is shut.
///
/// It covers 2018 to 2199: 2018 is the first year of the collective agreements read, and the Easter table ends in
/// 2199.
public final class HelsinkiCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Helsinki";

    private static final YearRange YEARS = new YearRange(2018, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.EPIPHANY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.MIDSUMMER_EVE,
        Holidays.fixed("Independence Day", Month.DECEMBER, 6),
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public HelsinkiCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
