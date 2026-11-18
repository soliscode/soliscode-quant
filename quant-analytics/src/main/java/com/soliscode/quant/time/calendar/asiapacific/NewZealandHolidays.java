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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// The national public holidays of New Zealand, which [WellingtonCalendar] and [AucklandCalendar] share; each adds its
/// own anniversary day. The rules, from the Holidays Act 2003, ss 44 and 45, as Employment New Zealand states them
/// (*When a public holiday falls on a weekend*):
/// - New Year's Day and 2 January, each moved at a weekend to the first later weekday not already a holiday (s 45):
///   3 and 4 January 2022, 2 and 3 January 2023, 4 January 2021.
/// - Waitangi Day, 6 February, and Anzac Day, 25 April, moved to the following Monday at a weekend, from 2014 (the
///   Holidays (Full Recognition of Waitangi Day and ANZAC Day) Amendment Act 2013, in force on 1 January 2014).
/// - Good Friday and Easter Monday.
/// - The Sovereign's Birthday, the first Monday in June, and Labour Day, the fourth Monday in October.
/// - Matariki, on the dates of Schedule 1 of Te Kāhui o Matariki Public Holiday Act 2022, from 2022 to 2052, as the
///   Matariki Advisory Committee gave them (MBIE, *Matariki Dates 2022 - 2052*, 21 May 2021). There was none before
///   2022, so the table holds every year to 2052.
/// - Christmas Day and Boxing Day, each moved at a weekend as New Year's Day is (s 45).
/// - Queen Elizabeth II Memorial Day, 26 September 2022 (Queen Elizabeth II Memorial Day Act 2022).
///
/// Anzac Day on Easter Sunday (2038) is moved to the Monday, which is Easter Monday, and gives no other day.
final class NewZealandHolidays {

    /// The years the calendars cover: from the first year of the 2013 amendment to the last of the Matariki table.
    static final YearRange YEARS = new YearRange(2014, 2052);

    /// The national public holidays.
    static final List<Holiday> NATIONAL = List.of(
        Holidays.substituted("New Year's Day and 2 January", Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Set.of(WesternHolidays.NEW_YEARS_DAY, Holidays.fixed("Day after New Year's Day", Month.JANUARY, 2))),
        Holidays.observedWeekendToMonday(Holidays.fixed("Waitangi Day", Month.FEBRUARY, 6)),
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        Holidays.observedWeekendToMonday(Holidays.fixed("Anzac Day", Month.APRIL, 25)),
        Holidays.nthDayOfWeek("Sovereign's Birthday", Month.JUNE, 1, DayOfWeek.MONDAY),
        Holidays.published("Matariki", new YearRange(YearRange.ALL.first(), YEARS.last()),
            "2022-06-24", "2023-07-14", "2024-06-28", "2025-06-20", "2026-07-10", "2027-06-25", "2028-07-14",
            "2029-07-06", "2030-06-21", "2031-07-11", "2032-07-02", "2033-06-24", "2034-07-07", "2035-06-29",
            "2036-07-18", "2037-07-10", "2038-06-25", "2039-07-15", "2040-07-06", "2041-07-19", "2042-07-11",
            "2043-07-03", "2044-06-24", "2045-07-07", "2046-06-29", "2047-07-19", "2048-07-03", "2049-06-25",
            "2050-07-15", "2051-06-30", "2052-06-21"),
        Holidays.nthDayOfWeek("Labour Day", Month.OCTOBER, 4, DayOfWeek.MONDAY),
        Holidays.substituted("Christmas and Boxing Day", Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Set.of(WesternHolidays.CHRISTMAS_DAY, WesternHolidays.BOXING_DAY)),
        Holidays.oneOff("Queen Elizabeth II Memorial Day", "2022-09-26"));

    private NewZealandHolidays() {
    }

    /// The national holidays with a city's anniversary day.
    ///
    /// @param anniversary the city's anniversary day
    /// @return the holidays
    static List<Holiday> with(final Holiday anniversary) {
        final List<Holiday> holidays = new ArrayList<>(NATIONAL);
        holidays.add(anniversary);
        return List.copyOf(holidays);
    }
}
