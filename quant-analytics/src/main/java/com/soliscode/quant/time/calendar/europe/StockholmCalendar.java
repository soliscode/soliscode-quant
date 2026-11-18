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

import java.time.DayOfWeek;
import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Stockholm bank business days (the ISDA business centre SEST): Sweden's public holidays and the banks' three
/// eves. A holiday at a weekend is not moved.
///
/// - The public holidays of Lag (1989:253) om allmänna helgdagar, §§1 and 2, as amended by SFS 2004:1320 (in force
///   1 April 2005, which made 6 June a holiday in place of Whit Monday): New Year's Day, Epiphany, Good Friday,
///   Easter Monday, 1 May, Ascension Day, the National Day (6 June), Christmas Day and Boxing Day. Midsummer Day
///   and All Saints' Day are always Saturdays.
/// - Midsummer Eve (the Friday from 19 to 25 June), Christmas Eve and New Year's Eve, on which the banks are closed:
///   the Swedish Bankers' Association's (Finance Sweden's) annual *Bankfria helgdagar* lists, 2015 to 2026, and the
///   Riksbank's *Bank Holidays* lists of 2018 to 2025, which give the same days. The Riksbank refers to the
///   Association for the days of payment.
///
/// It covers 2015 to 2199: 2015 is the first year of the Association's lists that could be found, and the Easter
/// table ends in 2199.
///
/// @since 0.1.1
public final class StockholmCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Stockholm";

    private static final YearRange YEARS = new YearRange(2015, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.EPIPHANY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.ASCENSION_DAY,
        Holidays.fixed("National Day", Month.JUNE, 6),
        Holidays.dayOfWeekOnOrAfter("Midsummer Eve", Month.JUNE, 19, DayOfWeek.FRIDAY),
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY,
        WesternHolidays.NEW_YEARS_EVE);

    /// Creates the calendar.
    public StockholmCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
