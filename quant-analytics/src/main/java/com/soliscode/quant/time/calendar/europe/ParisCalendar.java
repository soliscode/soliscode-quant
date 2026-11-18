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

/// Paris bank business days (the ISDA business centre FRPA): the French public holidays and TARGET's closing days
/// (the user's decision, #64). A holiday at a weekend is not moved.
///
/// - The public holidays of the Code du travail, article L3133-1: 1 January, Easter Monday, 1 May, 8 May, Ascension
///   Day, Whit Monday, 14 July, the Assumption, All Saints' Day, 11 November and Christmas Day. The banks' collective
///   agreement (Convention collective de la banque, IDCC 2120, article 67) makes them rest days, and the Banque de
///   France's counters and the cheque clearing (CEPC) close on them (Banque de France, *Info-SERI* n° 346,
///   20 February 2025).
/// - Good Friday and 26 December, TARGET closing days (see [TargetCalendar]), on which there is no euro interbank
///   settlement and which "will not be settlement days for the euro money market or for foreign exchange
///   transactions involving the euro" (ECB press release of 14 December 2000).
///
/// CFONB's *Calendrier de place en France* gives both sets each year, the T2 days (JFT2) and the French public
/// holidays (JFF). T2 and the euro settlement systems are open on the French public holidays: for euro settlement
/// alone, use `Calendars.TARGET`.
///
/// It covers 2008 to 2199: bank practice on Whit Monday from 2005 to 2007, when it was by default the *journée de
/// solidarité*, is not sourced, and the Easter table ends in 2199.
///
/// @since 0.1.1
public final class ParisCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Paris";

    private static final YearRange YEARS = new YearRange(2008, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Victory in Europe Day", Month.MAY, 8),
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.WHIT_MONDAY,
        Holidays.fixed("Bastille Day", Month.JULY, 14),
        WesternHolidays.ASSUMPTION_DAY,
        WesternHolidays.ALL_SAINTS_DAY,
        Holidays.fixed("Armistice Day", Month.NOVEMBER, 11),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public ParisCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
