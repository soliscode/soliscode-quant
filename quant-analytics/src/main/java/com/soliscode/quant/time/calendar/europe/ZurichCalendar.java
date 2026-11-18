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

/// Zurich bank business days (the ISDA business centre CHZU): the clearing days of SIC, the Swiss franc payment
/// system, from SIX's annual *Schedule of clearing days*, whose days are "determined by the competent banking
/// committees in consultation with SIX". The days on which SIC does not clear: 1 and 2 January, Good Friday, Easter
/// Monday, 1 May, Ascension Day, Whit Monday, 1 August and 25 and 26 December. A holiday at a weekend is not moved,
/// and 24 and 31 December are clearing days. The schedules of 2020 to 2027 agree. Most of these days are public
/// holidays in Zurich (Ruhetags- und Ladenöffnungsgesetz, LS 822.4, §1; 1 August, Verordnung über den Bundesfeiertag,
/// SR 116); 2 January (Berchtoldstag) is SIX's alone. euroSIC, the euro system, keeps other days and is not this
/// calendar.
///
/// It covers 2020 to 2199: 2020 is the first year of SIX's schedules that could be found, and the Easter table ends
/// in 2199.
///
/// @since 0.1.1
public final class ZurichCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Zurich";

    private static final YearRange YEARS = new YearRange(2020, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.fixed("Berchtold's Day", Month.JANUARY, 2),
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.WHIT_MONDAY,
        Holidays.fixed("Swiss National Day", Month.AUGUST, 1),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public ZurichCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
