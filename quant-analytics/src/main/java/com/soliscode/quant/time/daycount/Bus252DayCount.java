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
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.time.calendar.Calendar;

/// The Business/252 day count of the Brazilian market: the number of business days in the period, by a holiday
/// calendar, divided by 252.
///
/// Source: Tesouro Nacional, *Metodologia de Cálculo dos Títulos Públicos Federais Ofertados nos Leilões Primários*
/// (2024): "du = número de dias úteis entre a data de liquidação (inclusive) e a data de vencimento (exclusive)", on
/// a base of 252 business days a year. OpenGamma's *Interest Rate Instruments and Market Conventions Guide* (2013),
/// section 3.14, gives the same: "the number of business days (in a given calendar) from and including the start
/// date up to and excluding the end date". The reference period plays no part.
///
/// The calendar decides which days are business days. [DayCounts#BUS_252] uses the Brazilian national calendar,
/// [com.soliscode.quant.time.calendar.Calendars#BRAZIL], whose holidays are ANBIMA's; [#withCalendar(Calendar)] gives
/// the day count over another calendar. A date outside the calendar's years
/// ([Calendar#getCoveredYears()]) throws [com.soliscode.quant.time.calendar.YearNotCoveredException], from
/// `daysBetween` and from `addYearFraction` when it measures a date outside them.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Bus252DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 252.0;

    private final Calendar calendar;

    /// Creates a Business/252 day count over a holiday calendar.
    ///
    /// @param calendarArg the calendar that decides which days are business days
    public Bus252DayCount(final Calendar calendarArg) {
        super("Bus/252");
        this.calendar = Objects.requireNonNull(calendarArg, "calendar");
    }

    /// Returns this convention over another calendar.
    ///
    /// @param calendarArg the calendar that decides which days are business days
    /// @return the day count over that calendar
    public Bus252DayCount withCalendar(final Calendar calendarArg) {
        return new Bus252DayCount(calendarArg);
    }

    /// Gets the calendar that decides which days are business days.
    ///
    /// @return the calendar
    public Calendar getCalendar() {
        return calendar;
    }

    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof Bus252DayCount other && calendar.equals(other.calendar);
    }

    @Override
    public int hashCode() {
        return 31 * name().hashCode() + calendar.hashCode();
    }

    @Override
    public String toString() {
        return name() + " [" + calendar.getName() + "]";
    }

    /// One business day: 1/252.
    @Override
    double largestDayStep() {
        return 1 / DAYS_IN_YEAR;
    }

    /// The first day of the calendar's years.
    @Override
    LocalDate firstMeasurableDate() {
        return LocalDate.of(calendar.getCoveredYears().first(), 1, 1);
    }

    /// The first day after the calendar's years, which is a date measured to but not counted, or the last of
    /// `LocalDate`'s range for a calendar that covers every year.
    @Override
    LocalDate lastMeasurableDate() {
        final int last = calendar.getCoveredYears().last();
        return last == LocalDate.MAX.getYear() ? LocalDate.MAX : LocalDate.of(last + 1, 1, 1);
    }

    /// {@inheritDoc}
    ///
    /// The days counted are the business days from `firstDate`, included, to `secondDate`, excluded.
    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        int days = 0;
        for (LocalDate date = firstDate; date.isBefore(secondDate); date = date.plusDays(1)) {
            if (calendar.isBusinessDay(date)) {
                days++;
            }
        }
        return days;
    }

    /// {@inheritDoc}
    ///
    /// Moving forward, the dates after a business day up to the next one all count the same business days, so the
    /// result is moved on to that next business day: ten business days after a Monday, on a calendar of weekends
    /// only, is the Monday two weeks later.
    @Override
    public LocalDate addYearFraction(final LocalDate date, final double yearFraction) {
        LocalDate result = super.addYearFraction(date, yearFraction);
        if (yearFraction > 0) {
            final double found = yearFraction(date, result);
            while (!calendar.isBusinessDay(result) && yearFraction(date, result.plusDays(1)) == found) {
                result = result.plusDays(1);
            }
        }
        return result;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
