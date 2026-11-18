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
package com.soliscode.quant.time.calendar.europe;

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Milan bank business days (the ISDA business centre ITMI): the Italian civil holidays, on which banks close. A
/// holiday at a weekend is not moved.
///
/// The holidays of Legge 27 maggio 1949, n. 260, articles 1 and 2, as amended:
/// - 1 January, Epiphany (6 January, restored by D.P.R. 28 dicembre 1985, n. 792), Easter Monday, 25 April, 1 May,
///   2 June (restored by Legge 20 novembre 2000, n. 336, art. 1), 15 August, 1 November, 8 December, 25 and
///   26 December;
/// - 4 October, the feast of St Francis of Assisi, from 2026 (Legge 8 ottobre 2025, n. 151, arts. 1(2) and 3(3)).
///
/// Banks are open, with shorter hours, on the semi-holidays of the banking collective agreement (CCNL ABI, art. 54):
/// 14 August, 24 and 31 December and the patron saint's day, St Ambrose (7 December) in Milan, as First Cisl Milano
/// Metropoli's annual lists of holidays and semi-holidays show (2020 to 2022, and the 2026 list of the UniCredit
/// group). Good Friday is not a civil holiday and not in those lists, so it is a business day here, though TARGET
/// and Borsa Italiana are closed on it: join this calendar with `Calendars.TARGET` for euro settlement.
///
/// It covers 2020 to 2199: the banks' days, as against the civil holidays, are sourced from 2020, the first of
/// First Cisl's lists that could be found, and the Easter table ends in 2199.
///
/// @since 0.1.1
public final class MilanCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Milan";

    private static final YearRange YEARS = new YearRange(2020, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.EPIPHANY,
        WesternHolidays.EASTER_MONDAY,
        Holidays.fixed("Liberation Day", Month.APRIL, 25),
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Republic Day", Month.JUNE, 2),
        WesternHolidays.ASSUMPTION_DAY,
        Holidays.startingIn(Holidays.fixed("St Francis of Assisi", Month.OCTOBER, 4), 2026),
        WesternHolidays.ALL_SAINTS_DAY,
        WesternHolidays.IMMACULATE_CONCEPTION,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public MilanCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
