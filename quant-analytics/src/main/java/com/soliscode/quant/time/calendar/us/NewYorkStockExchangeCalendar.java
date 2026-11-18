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
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// The trading days of the New York Stock Exchange. A day it closes early is a trading day.
///
/// The rules, from NYSE Rule 7.2 (as amended by SR-NYSE-2021-56, Exhibit 5; 86 FR 55068, 5 October 2021): "The
/// Exchange will not be open for business on New Year's Day, Martin Luther King Jr. Day, Presidents' Day, Good
/// Friday, Memorial Day, Juneteenth National Independence Day, Independence Day, Labor Day, Thanksgiving Day and
/// Christmas Day." When a holiday falls on a Saturday the Exchange is closed the Friday before, and on a Sunday the
/// Monday after, unless "unusual business conditions exist, such as the ending of a monthly or yearly accounting
/// period", which has only ever kept it open on 31 December: a Saturday New Year's Day is not observed (31 December
/// 2010 and 2021 open; nyse.com: "no New Year's Day holiday is observed" for 2028). The holidays are those of
/// [USHolidays], whose observed dates are these.
/// - Martin Luther King Jr. Day from 1998 (SR-NYSE-97-22, 62 FR, 16 July 1997), the calendar's first year.
/// - Juneteenth from 2022 (SR-NYSE-2021-56, effective 28 September 2021).
///
/// The unscheduled closures, a record that does not limit the years (Rule 7.2's predecessor, Rule 51, lets the
/// Exchange close for "a period of mourning or recognition for a person or event" and for "severe climatic
/// conditions"): 11 to 14 September 2001 (SEC release 2001-92); 11 June 2004, President Reagan (SEC release 2004-77);
/// 2 January 2007, President Ford (NYSE Group, 29 December 2006); 29 and 30 October 2012, Hurricane Sandy (SEC
/// release 2012-219); 5 December 2018, President George H. W. Bush (ICE, 1 December 2018); 9 January 2025, President
/// Carter (ICE, 30 December 2024). [SifmaUSCalendar] leaves such closures out.
///
/// It covers 1998 to 2199: 1998 is the first year of the Martin Luther King Jr. Day closing, and the Easter table
/// ends in 2199. The dates of 2020 to 2028 are those of ICE's holiday announcements and nyse.com's *Holidays &
/// Trading Hours* (`https://www.nyse.com/markets/hours-calendars`).
///
/// @since 0.1.1
public final class NewYorkStockExchangeCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "New York Stock Exchange";

    /// The first year the Exchange closed for Juneteenth.
    private static final int JUNETEENTH_START_YEAR = 2022;

    private static final YearRange YEARS = new YearRange(1998, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        USHolidays.NEW_YEARS_DAY,
        USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY,
        USHolidays.WASHINGTONS_BIRTHDAY,
        WesternHolidays.GOOD_FRIDAY,
        USHolidays.MEMORIAL_DAY,
        Holidays.startingIn(USHolidays.JUNETEENTH, JUNETEENTH_START_YEAR),
        USHolidays.INDEPENDENCE_DAY,
        USHolidays.LABOR_DAY,
        USHolidays.THANKSGIVING_DAY,
        USHolidays.CHRISTMAS_DAY,
        Holidays.oneOff("Unscheduled closures", "2001-09-11", "2001-09-12", "2001-09-13", "2001-09-14",
            "2004-06-11", "2007-01-02", "2012-10-29", "2012-10-30", "2018-12-05", "2025-01-09"));

    /// Creates the calendar.
    public NewYorkStockExchangeCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
