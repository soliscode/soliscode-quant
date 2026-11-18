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

import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// The settlement days of TARGET, the euro area's real-time gross settlement system (TARGET2, and T2 since March
/// 2023): the ISDA business centre EUTA. Its closing days "will not be settlement days for the euro money market or
/// for foreign exchange transactions involving the euro" (ECB press release *Long-term calendar for TARGET closing
/// days*, 14 December 2000).
///
/// The closing days, besides Saturdays and Sundays, each year as the ECB set them:
/// - 1999: New Year's Day, Christmas Day and 31 December (ECB press releases *Year 2000 - Closing of TARGET on
///   31 December 1999*, 31 March 1999, and *TARGET closing days in 2000*, 15 July 1999); Good Friday and Easter
///   Monday were open.
/// - 2000: New Year's Day, Good Friday, Easter Monday, 1 May, Christmas Day and 26 December (the release of
///   15 July 1999).
/// - 2001: those of 2000 and 31 December (*TARGET closing days in 2001*, 25 May 2000).
/// - From 2002: those of 2000, "until further notice" (the release of 14 December 2000), as Decision ECB/2007/7,
///   Appendix V, and the ECB's T2 page state them today. Good Friday and Easter Monday follow "the calendar
///   applicable at the seat of the ECB", the Western Easter.
///
/// It covers 1999, TARGET's first year, to 2199, the end of the Easter table.
///
/// @since 0.1.1
public final class TargetCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "TARGET";

    /// The first year of the closing days set in 2000.
    private static final int FULL_SET_YEAR = 2000;

    private static final YearRange YEARS = new YearRange(1999, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.startingIn(WesternHolidays.GOOD_FRIDAY, FULL_SET_YEAR),
        Holidays.startingIn(WesternHolidays.EASTER_MONDAY, FULL_SET_YEAR),
        Holidays.startingIn(WesternHolidays.LABOUR_DAY, FULL_SET_YEAR),
        WesternHolidays.CHRISTMAS_DAY,
        Holidays.startingIn(WesternHolidays.BOXING_DAY, FULL_SET_YEAR),
        Holidays.oneOff("New Year's Eve closings", "1999-12-31", "2001-12-31"));

    /// Creates the calendar.
    public TargetCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
