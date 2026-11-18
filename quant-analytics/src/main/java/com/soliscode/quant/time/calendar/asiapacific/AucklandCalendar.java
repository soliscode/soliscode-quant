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

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;

/// Auckland bank business days (the ISDA business centre NZAU): New Zealand's national public holidays
/// ([NewZealandHolidays]) and Auckland Anniversary Day, a public holiday in Auckland alone (Holidays Act 2003,
/// s 44). Another city's anniversary day is a business day here.
///
/// Auckland Anniversary Day is "observed on the Monday nearest to the actual day", 29 January (Employment New Zealand,
/// *Public holidays and anniversary dates*), which is the Monday on or before 1 February: 26 January 2026 (29 January a
/// Thursday), 1 February 2027 (a Friday). The New Zealand Financial Benchmark Facility lists it as a day that is not a
/// New Zealand Business Day (*New Zealand Business Day*, `https://www.nzfbf.co.nz/holidays`).
///
/// It covers 2014 to 2052: from the year Waitangi Day and Anzac Day were first moved at a weekend to the last year of
/// the Matariki table. The dates of 2021 to 2027 are those of Employment New Zealand's lists
/// (`https://www.employment.govt.nz/leave-and-holidays/public-holidays/public-holidays-and-anniversary-dates`).
///
/// @since 0.1.1
public final class AucklandCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Auckland";

    private static final List<Holiday> HOLIDAYS = NewZealandHolidays.with(
        Holidays.dayOfWeekOnOrBefore("Auckland Anniversary Day", Month.FEBRUARY, 1, DayOfWeek.MONDAY));

    /// Creates the calendar.
    public AucklandCalendar() {
        super(NAME, NewZealandHolidays.YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
