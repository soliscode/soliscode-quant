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

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Brazilian business days (the ISDA business centre BRBD): the national holidays of ANBIMA's *Feriados nacionais*
/// (`https://www.anbima.com.br/feriados/feriados.asp`, 2001 to 2099), the days on which the banks' reserves do not
/// move ("os feriados em que não há sensibilização das Reservas Bancárias"), and the calendar of Business/252
/// ([com.soliscode.quant.time.daycount.DayCounts#BUS_252]).
///
/// The rules:
/// - 1 January, 21 April, 1 May, 7 September, 2 November, 15 November and 25 December: "São feriados nacionais os dias
///   1º de janeiro, 21 de abril, 1º de maio, 7 de setembro, 2 de novembro, 15 de novembro e 25 de dezembro" (Lei
///   662/1949, art. 1, as rewritten by Lei 10.607 of 19 December 2002). Before it, 21 April and 2 November were
///   holidays under Lei 1.266/1950, and ANBIMA's list shows the same days from 2001.
/// - 12 October, Nossa Senhora Aparecida: Lei 6.802/1980, art. 1.
/// - 20 November, the Dia Nacional de Zumbi e da Consciência Negra, from 2024: Lei 14.759 of 21 December 2023.
/// - Carnival Monday and Tuesday, and Corpus Christi, which are not business days for the financial system: Res. CMN
///   4.880/2020, art. 6, from 1 March 2021, and Res. CMN 2.932/2002, art. 5, and Res. CMN 2.516/1998 before it.
/// - Good Friday, on ANBIMA's list each year as "Paixão de Cristo" (a religious holiday under Lei 9.093/1995,
///   art. 2).
///
/// None is moved at a weekend. Ash Wednesday (a late opening), 24 December and the last business day of the year
/// (closed to the public at the branches and open for operations between institutions, Res. CMN 4.880/2020,
/// art. 3) are business days, and ANBIMA's list has neither the
/// municipal holidays nor election days.
///
/// It covers 2001 to 2199: 2001 is the first year of ANBIMA's list, and the Easter table ends in 2199. Its rules give
/// every date of ANBIMA's list for 2001 to 2099.
///
/// @since 0.1.1
public final class BrazilCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Brazil";

    /// The national holidays, which [SaoPauloCalendar] shares.
    static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.CARNIVAL_MONDAY,
        WesternHolidays.CARNIVAL_TUESDAY,
        WesternHolidays.GOOD_FRIDAY,
        Holidays.fixed("Tiradentes", Month.APRIL, 21),
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.CORPUS_CHRISTI,
        Holidays.fixed("Independence Day", Month.SEPTEMBER, 7),
        Holidays.fixed("Nossa Senhora Aparecida", Month.OCTOBER, 12),
        WesternHolidays.ALL_SOULS_DAY,
        Holidays.fixed("Proclamation of the Republic", Month.NOVEMBER, 15),
        Holidays.startingIn(Holidays.fixed("Black Consciousness Day", Month.NOVEMBER, 20), 2024),
        WesternHolidays.CHRISTMAS_DAY);

    private static final YearRange YEARS = new YearRange(2001, WesternHolidays.EASTER_YEARS.last());

    /// Creates the calendar.
    public BrazilCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
