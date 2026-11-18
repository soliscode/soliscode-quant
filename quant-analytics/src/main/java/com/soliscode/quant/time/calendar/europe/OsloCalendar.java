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

/// Oslo bank business days (the ISDA business centre NOOS): the settlement days of Norges Bank's settlement system
/// (NBO), which "er stengt lørdag og søndag og følgende nasjonale hellig- og høytidsdager" (Norges Bank,
/// *Oppgjørsdager*, the editions of 2018 to 2026). A holiday at a weekend is not moved.
///
/// - The holidays of Lov om helligdager og helligdagsfred (LOV-1995-02-24-12), §2: New Year's Day, Maundy Thursday,
///   Good Friday, Easter Monday, Ascension Day, Whit Monday, Christmas Day and Boxing Day.
/// - 1 and 17 May, days of celebration "jamstelt med søndager" (Lov om 1 og 17 mai som høgtidsdager,
///   LOV-1947-04-26-1).
/// - Christmas Eve, on which NBO is closed though it is not a statutory holiday (*Oppgjørsdager*).
///
/// 31 December is a settlement day: it is on none of Norges Bank's lists.
///
/// It covers 2018 to 2199: 2018 is the first year of Norges Bank's lists that could be found, and the Easter table
/// ends in 2199.
///
/// @since 0.1.1
public final class OsloCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Oslo";

    private static final YearRange YEARS = new YearRange(2018, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.MAUNDY_THURSDAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Constitution Day", Month.MAY, 17),
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.WHIT_MONDAY,
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public OsloCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
