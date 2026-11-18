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

/// Copenhagen bank business days (the ISDA business centre DKCO): the days on which "Danmarks Nationalbank and
/// banks in general are closed" (Danmarks Nationalbank, *Bank holidays*, and its earlier page *Opening hours and
/// bank holidays*, the editions of 2014 to 2027). A holiday at a weekend is not moved.
///
/// - New Year's Day, Maundy Thursday, Good Friday, Easter Monday, Ascension Day, Whit Monday, Christmas Day and
///   Boxing Day, Denmark's public holidays.
/// - Great Prayer Day (Store Bededag), the fourth Friday after Easter, until 2023: "Bededag ... afskaffes som
///   helligdag med virkning fra den 1. januar 2024" (Bekendtgørelse nr. 270 of 7 March 2023, §1).
/// - The Friday after Ascension Day, Constitution Day (5 June) and Christmas Eve, bank closing days by the sector's
///   collective agreement, on every Nationalbanken list from 2014.
/// - New Year's Eve: "In future, Danish banks will be closed on New Year's Eve ... The first time will be
///   31 December 2003" (Nationalbanken press release 2003-10E, 15 April 2003).
///
/// It covers 2014 to 2199: 2014 is the first year of Nationalbanken's lists that could be found, and the Easter
/// table ends in 2199.
///
/// @since 0.1.1
public final class CopenhagenCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Copenhagen";

    /// The last year Great Prayer Day was a holiday.
    private static final int LAST_GREAT_PRAYER_DAY = 2023;

    private static final YearRange YEARS = new YearRange(2014, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.MAUNDY_THURSDAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        Holidays.endingIn(WesternHolidays.easter("Great Prayer Day", 26), LAST_GREAT_PRAYER_DAY),
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.easter("Day after Ascension Day", 40),
        WesternHolidays.WHIT_MONDAY,
        Holidays.fixed("Constitution Day", Month.JUNE, 5),
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY,
        WesternHolidays.NEW_YEARS_EVE);

    /// Creates the calendar.
    public CopenhagenCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
