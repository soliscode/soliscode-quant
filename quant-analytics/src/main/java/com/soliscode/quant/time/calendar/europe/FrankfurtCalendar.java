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

/// Frankfurt bank business days (the ISDA business centre DEFR): the public holidays of Hesse, and 24 and
/// 31 December. A holiday at a weekend is not moved.
///
/// - The public holidays of the Hessisches Feiertagsgesetz, §1(1): New Year's Day, Good Friday, Easter Monday,
///   1 May, Ascension Day, Whit Monday, Corpus Christi, the Day of German Unity (3 October), and 25 and
///   26 December.
/// - 31 October 2017, Reformation Day, made a public holiday for that year under §2 of the Act (Verordnung zur
///   Bestimmung des Reformationstages 2017 zum gesetzlichen Feiertag, 16 October 2013, §1).
/// - 24 and 31 December, bank holidays (Bankfeiertage): "Nationale Geschäftstage sind die Tage Montag bis Freitag,
///   soweit nicht einer dieser Tage ein gesetzlicher Feiertag, der 24. oder der 31. Dezember ist" (Deutsche
///   Bundesbank, *Merkblatt unbarer Zahlungsverkehr an Feiertagen*, 1 December 2024, and its general terms,
///   Abschnitt I Nr. 26, quoted in Rundschreiben 56/2007); the Bundesbank's year-end circulars from Rundschreiben
///   65/2007 to 65/2025 close its branches on both; and the Manteltarifvertrag für das private Bankgewerbe, §3,
///   closes the banks ("Am 24. Dezember ist dienstfrei (Bankfeiertag)", "Am 31. Dezember ist grundsätzlich
///   dienstfrei. Die Geschäftsstellen bleiben geschlossen"). TARGET is open on both.
///
/// It covers 2005 to 2199: from 2005 every weekday closing is sourced (24 December first fell on a weekday after
/// 2004 in 2007, and the circular of 2004 names only 31 December), and the Easter table ends in 2199.
///
/// @since 0.1.1
public final class FrankfurtCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Frankfurt";

    private static final YearRange YEARS = new YearRange(2005, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.WHIT_MONDAY,
        WesternHolidays.CORPUS_CHRISTI,
        Holidays.fixed("Day of German Unity", Month.OCTOBER, 3),
        Holidays.oneOff("Reformation Day 2017", "2017-10-31"),
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY,
        WesternHolidays.NEW_YEARS_EVE);

    /// Creates the calendar.
    public FrankfurtCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
