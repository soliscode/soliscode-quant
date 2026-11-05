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
package com.soliscode.quant.time.calendar.us;

import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;

/// The holiday schedule of the Federal Reserve Banks, on which Fedwire Funds, Fedwire Securities and the other
/// Federal Reserve Financial Services are closed: the eleven federal holidays of 5 U.S.C. &sect; 6103(a).
///
/// Source: Board of Governors of the Federal Reserve System, *Federal Reserve Holidays*
/// (https://www.federalreserve.gov/aboutthefed/k8.htm, updated 8 July 2026): "For holidays falling on Saturday,
/// Federal Reserve Banks and Branches will be open the preceding Friday; however, the Board of Governors will be
/// closed." "For holidays falling on Sunday, all Federal Reserve offices will be closed the following Monday."
/// So a holiday on a Saturday closes no weekday ([Holidays#observedSundayToMonday(Holiday)]), unlike the SIFMA
/// calendar, which closes the Friday before Independence Day, Juneteenth and Christmas on a Saturday.
///
/// Juneteenth is kept from 2022. It fell on a Saturday in 2021, two days after it became law, and the Board's press
/// release of 17 June 2021 (*Federal Reserve Board's offices in Washington, D.C., will be closed Friday, June 18*)
/// kept the Federal Reserve Financial Services open on Friday, June 18, as for any federal holiday on a Saturday.
/// The Reserve Banks first closed for it on Monday, June 20, 2022. Good Friday is not a Federal Reserve
/// holiday.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class FederalReserveCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "U.S. Federal Reserve Holiday Calendar";

    /// The first year the Reserve Banks closed for Juneteenth.
    private static final int JUNETEENTH_START_YEAR = 2022;

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.observedSundayToMonday(USHolidays.NEW_YEARS_DAY),
        USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY,
        USHolidays.WASHINGTONS_BIRTHDAY,
        USHolidays.MEMORIAL_DAY,
        Holidays.observedSundayToMonday(Holidays.startingIn(USHolidays.JUNETEENTH, JUNETEENTH_START_YEAR)),
        Holidays.observedSundayToMonday(USHolidays.INDEPENDENCE_DAY),
        USHolidays.LABOR_DAY,
        USHolidays.COLUMBUS_DAY,
        Holidays.observedSundayToMonday(USHolidays.VETERANS_DAY),
        USHolidays.THANKSGIVING_DAY,
        Holidays.observedSundayToMonday(USHolidays.CHRISTMAS_DAY));

    /// Creates the Federal Reserve calendar. [com.soliscode.quant.time.calendar.Calendars#US_FEDERAL_RESERVE] is the
    /// shared instance.
    public FederalReserveCalendar() {
        super(NAME);
    }

    /// {@inheritDoc}
    /// The federal holidays, each observed by the Reserve Banks' weekend rule.
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
