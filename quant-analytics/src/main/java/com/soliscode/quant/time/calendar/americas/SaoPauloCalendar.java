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

import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// The session days of B3, São Paulo's exchange (for the ISDA business centre BRSP): the national holidays of
/// [BrazilCalendar], and two days on which B3 has no trading session (the user's decision, #66):
/// - 24 December;
/// - the last weekday of the year, 31 December or the Friday before it ("Expediente interno... sem sessão de
///   negociação": 30 December 2022, 29 December 2023, 31 December 2024 to 2026).
///
/// From 2022, B3 trades, clears and settles on every segment on the São Paulo city and state holidays (25 January,
/// 9 July, and 20 November before it was national), which are business days here (B3, Ofício Circular 150/2020-PRE,
/// 17 November 2020: "Desde o calendário de 2022, a bolsa do Brasil não para durante os feriados municipais e
/// estaduais de São Paulo"). Before 2022 it closed on them in part, so the calendar starts in 2022.
///
/// 24 December and the last weekday are business days of the financial system (ANBIMA's list; Res. CMN 4.880/2020,
/// art. 3, though the branches are closed to the public on the last): for São Paulo as the financial market's
/// business days, use [BrazilCalendar].
///
/// It covers 2022 to 2199. Its dates for 2022 to 2026 are those of B3's Ofícios Circulares (OC 150/2020-PRE,
/// OC 151/2022-PRE, OC 149/2024-PRE) and its *Feriados* page (b3.com.br, PUMA Trading System, *Calendário de
/// negociação*).
///
/// @since 0.1.1
public final class SaoPauloCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "São Paulo";

    private static final YearRange YEARS = new YearRange(2022, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = holidays();

    /// Creates the calendar.
    public SaoPauloCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }

    private static List<Holiday> holidays() {
        final List<Holiday> holidays = new ArrayList<>(BrazilCalendar.HOLIDAYS);
        holidays.add(WesternHolidays.CHRISTMAS_EVE);
        holidays.add(new LastWeekday());
        return List.copyOf(holidays);
    }

    /// The last weekday of the year: 31 December, or the Friday before it when it is a Saturday or a Sunday.
    private record LastWeekday() implements Holiday {

        @Override
        public String getName() {
            return "Last weekday of the year";
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return date.equals(dateForYear(date.getYear()));
        }

        @Override
        public LocalDate dateForYear(final int year) {
            final LocalDate last = LocalDate.of(year, Month.DECEMBER, 31);
            return switch (last.getDayOfWeek()) {
                case SATURDAY -> last.minusDays(1);
                case SUNDAY -> last.minusDays(2);
                default -> last;
            };
        }
    }
}
