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
package com.soliscode.quant.time.calendar.asiapacific;

import java.time.DayOfWeek;
import java.time.Month;
import java.util.List;
import java.util.Set;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Sydney bank business days (the ISDA business centre AUSY): the public holidays of New South Wales and its Bank
/// Holiday.
///
/// The rules, from the Public Holidays Act 2010 (NSW), s 4 as in force from 2012 (Schedule 2.2, which commenced on
/// 31 December 2011):
/// - New Year's Day, and an additional holiday on the following Monday when 1 January is a Saturday or a Sunday.
/// - Australia Day, 26 January, or the following Monday when it is a Saturday or a Sunday.
/// - Good Friday and Easter Monday (Easter Saturday and Sunday are weekend days).
/// - Anzac Day, 25 April, "no matter which day of the week it falls on": not moved.
/// - The King's (before 2023, the Queen's) Birthday, the second Monday in June, and Labour Day, the first Monday in
///   October.
/// - Christmas Day and Boxing Day, each with an additional holiday when it falls at a weekend, so each is observed on
///   the first later weekday not already a holiday (27 and 28 December 2021, 27 December 2022, 28 December 2026).
///
/// The Bank Holiday, the first Monday in August, is not a public holiday: banks must close on it (Retail Trading Act
/// 2008 (NSW), Part 3A). The Reserve Bank of Australia says it is "not a good value date for AUD FX settlements", and
/// CLS rejects AUD settlement on it (Australian Foreign Exchange Committee, minutes of 27 February 2026).
///
/// The one-off days, each declared for the whole State by order under s 5(1): the National Day of Mourning for Queen
/// Elizabeth II, 22 September 2022; and the Mondays after Anzac Day, 27 April 2026 and 26 April 2027 (Public
/// Holidays Order 2011, as amended in 2026).
///
/// It covers 2012 to 2199: 2012 is the first year of the s 4 in force, and the Easter table ends in 2199. The dates
/// of 2021 to 2027 are those of the NSW Government's *NSW public holidays* lists
/// (`https://www.nsw.gov.au/about-nsw/public-holidays`).
///
/// @since 0.1.1
public final class SydneyCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Sydney";

    private static final YearRange YEARS = new YearRange(2012, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.observedWeekendToMonday(WesternHolidays.NEW_YEARS_DAY),
        Holidays.observedWeekendToMonday(Holidays.fixed("Australia Day", Month.JANUARY, 26)),
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        Holidays.fixed("Anzac Day", Month.APRIL, 25),
        Holidays.nthDayOfWeek("King's Birthday", Month.JUNE, 2, DayOfWeek.MONDAY),
        Holidays.nthDayOfWeek("Bank Holiday", Month.AUGUST, 1, DayOfWeek.MONDAY),
        Holidays.nthDayOfWeek("Labour Day", Month.OCTOBER, 1, DayOfWeek.MONDAY),
        Holidays.substituted("Christmas and Boxing Day", Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Set.of(WesternHolidays.CHRISTMAS_DAY, WesternHolidays.BOXING_DAY)),
        Holidays.oneOff("Declared public holidays", "2022-09-22", "2026-04-27", "2027-04-26"));

    /// Creates the calendar.
    public SydneyCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
