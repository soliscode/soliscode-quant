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
import java.time.LocalDate;
import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Mexico City bank business days (the ISDA business centre MXMC): the days on which the CNBV's *Disposiciones de
/// carácter general que señalan los días del año ... en que las entidades financieras sujetas a la supervisión de la
/// Comisión Nacional Bancaria y de Valores, deberán cerrar sus puertas y suspender operaciones*, published in the
/// Diario Oficial de la Federación each December under the Ley de Instituciones de Crédito, art. 95, close the credit
/// institutions.
///
/// The rules, as the *Disposiciones* for 2022 to 2026 state them:
/// - The days of rest of the Ley Federal del Trabajo, art. 74: 1 January; the first Monday of February, for
///   5 February; the third Monday of March, for 21 March; 1 May; 16 September; the third Monday of November, for
///   20 November; 25 December. (The Mondays are those of the reform of 17 January 2006.)
/// - The inauguration of the President every six years (art. 74, fraction VII): 1 December until 2018 (a Saturday),
///   and 1 October from 2024, by the reform of 30 September 2024 (2024, 2030, ...).
/// - The banks' own days, which the *Disposiciones* add: Holy Thursday and Good Friday, 2 November and 12 December.
///
/// None is moved at a weekend: a holiday on a Saturday or a Sunday is lost (2 November 2019, 12 December 2020). The
/// federal election day, a day of rest, is always a Sunday.
///
/// It covers 2018 to 2199: 2018 is the first year of the *Disposiciones* read, and the Easter table ends in 2199. The
/// dates of 2018 to 2026 are those of the *Disposiciones* in the DOF of 18 December 2017, 11 December 2018,
/// 20 December 2019, 10 December 2020, 24 December 2021, 28 November 2022, 12 December 2023, 27 December 2024 and
/// 10 December 2025.
///
/// @since 0.1.1
public final class MexicoCityCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Mexico City";

    private static final YearRange YEARS = new YearRange(2018, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.nthDayOfWeek("Constitution Day", Month.FEBRUARY, 1, DayOfWeek.MONDAY),
        Holidays.nthDayOfWeek("Benito Juárez's Birthday", Month.MARCH, 3, DayOfWeek.MONDAY),
        WesternHolidays.MAUNDY_THURSDAY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Independence Day", Month.SEPTEMBER, 16),
        WesternHolidays.ALL_SOULS_DAY,
        Holidays.nthDayOfWeek("Revolution Day", Month.NOVEMBER, 3, DayOfWeek.MONDAY),
        Holidays.fixed("Our Lady of Guadalupe", Month.DECEMBER, 12),
        WesternHolidays.CHRISTMAS_DAY,
        new Inauguration());

    /// Creates the calendar.
    public MexicoCityCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }

    /// The day of the President's inauguration, every six years: 1 December until 2018, and 1 October from 2024.
    private record Inauguration() implements Holiday {

        private static final int FIRST_IN_OCTOBER = 2024;

        private static final int TERM = 6;

        @Override
        public String getName() {
            return "Inauguration Day";
        }

        @Override
        public boolean existsInYear(final int year) {
            return Math.floorMod(year - FIRST_IN_OCTOBER, TERM) == 0;
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && date.equals(dateForYear(date.getYear()));
        }

        @Override
        public LocalDate dateForYear(final int year) {
            if (!existsInYear(year)) {
                throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
            }
            return LocalDate.of(year, year < FIRST_IN_OCTOBER ? Month.DECEMBER : Month.OCTOBER, 1);
        }
    }
}
