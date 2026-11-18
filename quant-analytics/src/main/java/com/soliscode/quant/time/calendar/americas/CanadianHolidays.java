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
package com.soliscode.quant.time.calendar.americas;

import java.time.DayOfWeek;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// The federal holidays on which Canadian banks close, which [TorontoCalendar] and [MontrealCalendar] share; each
/// adds its own province's days. They are the days on which Payments Canada's systems (ACSS, and Lynx from 2021)
/// close, from its *System closure schedule* (`https://www.payments.ca/system-closure-schedule`) for 2020 to 2027:
/// - New Year's Day, Good Friday, Victoria Day (the Monday on or before 24 May, "the first Monday immediately
///   preceding May 25", Holidays Act s. 4), Canada Day (1 July), Labour Day (the first Monday in September), the
///   National Day for Truth and Reconciliation (30 September, from 2021), Remembrance Day (11 November) and
///   Christmas Day: the Bills of Exchange Act, R.S.C. 1985, c. B-4, s. 42(a)(i), "Sundays, New Year's Day, Good
///   Friday, Victoria Day, Canada Day, Labour Day, National Day for Truth and Reconciliation, which is observed on
///   September 30, Remembrance Day and Christmas Day" (consolidated to 29 October 2026). Easter Monday is not one of
///   them, and is a business day, as in Payments Canada's schedules.
/// - Thanksgiving (the second Monday in October) and Boxing Day: the general holidays of the Canada Labour Code,
///   s. 166, on which Payments Canada closes too.
/// - A holiday at a weekend moves to the Monday after, and Christmas and Boxing Day each to the first later weekday
///   not already a holiday: Payments Canada's schedules (28 December 2020; 27 and 28 December 2021; 3 January, and
///   26 and 27 December 2022; 2 January, 3 July, 2 October and 13 November 2023), as the Canada Labour Code,
///   s. 193(2), allows. Section 42(a)(iv) moves only a Sunday New Year's Day or Christmas, and the Holidays Act,
///   s. 2(2), a Sunday Canada Day.
///
/// The day of mourning for Queen Elizabeth II, 19 September 2022, is not one: Payments Canada's systems were
/// "operational on September 19, 2022" (Payments Canada, 13 September 2022).
final class CanadianHolidays {

    /// The years the calendars cover: from 2020, the first year of the Payments Canada schedules found, to the end of
    /// the Easter table.
    static final YearRange YEARS = new YearRange(2020, WesternHolidays.EASTER_YEARS.last());

    /// The first year of the National Day for Truth and Reconciliation (S.C. 2021, c. 11, in force 3 June 2021).
    static final int TRUTH_AND_RECONCILIATION_START_YEAR = 2021;

    /// The federal holidays.
    static final List<Holiday> FEDERAL = List.of(
        Holidays.observedWeekendToMonday(WesternHolidays.NEW_YEARS_DAY),
        WesternHolidays.GOOD_FRIDAY,
        Holidays.dayOfWeekOnOrBefore("Victoria Day", Month.MAY, 24, DayOfWeek.MONDAY),
        Holidays.observedWeekendToMonday(Holidays.fixed("Canada Day", Month.JULY, 1)),
        Holidays.nthDayOfWeek("Labour Day", Month.SEPTEMBER, 1, DayOfWeek.MONDAY),
        Holidays.startingIn(Holidays.observedWeekendToMonday(
            Holidays.fixed("National Day for Truth and Reconciliation", Month.SEPTEMBER, 30)),
            TRUTH_AND_RECONCILIATION_START_YEAR),
        Holidays.nthDayOfWeek("Thanksgiving", Month.OCTOBER, 2, DayOfWeek.MONDAY),
        Holidays.observedWeekendToMonday(Holidays.fixed("Remembrance Day", Month.NOVEMBER, 11)),
        Holidays.substituted("Christmas and Boxing Day", Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Set.of(WesternHolidays.CHRISTMAS_DAY, WesternHolidays.BOXING_DAY)));

    private CanadianHolidays() {
    }

    /// The federal holidays with a province's own.
    ///
    /// @param provincial the province's holidays
    /// @return the holidays
    static List<Holiday> with(final Holiday... provincial) {
        final List<Holiday> holidays = new ArrayList<>(FEDERAL);
        holidays.addAll(List.of(provincial));
        return List.copyOf(holidays);
    }
}
