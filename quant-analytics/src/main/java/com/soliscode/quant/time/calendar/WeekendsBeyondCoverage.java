/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/// A calendar that goes on with its weekends alone in the years it does not cover: inside
/// [Calendar#getCoveredYears()] it answers as the calendar given does, and outside them a weekend day is a holiday and
/// every other day a business day (F-002 design section 11). [#isExtrapolated(LocalDate)] says which answer a date
/// has.
///
/// A calendar refuses a year it does not cover ([YearNotCoveredException]), since it does not know that year's
/// holidays. Use this one where a date a day or two off is better than none, as for the payments of a bond a century
/// from now. A perpetual leg's calendars are used through it.
///
/// Two are equal when their calendars are.
///
/// @param calendar the calendar that is followed in the years it covers.
public record WeekendsBeyondCoverage(Calendar calendar) implements Calendar {

    /// Checks the calendar. One of these is taken as the calendar that it follows, so that wrapping it again changes
    /// nothing.
    ///
    /// @param calendar the calendar that is followed in the years it covers.
    /// @throws NullPointerException if `calendar` is `null`.
    public WeekendsBeyondCoverage {
        calendar = Objects.requireNonNull(calendar, "calendar") instanceof WeekendsBeyondCoverage wrapped
                ? wrapped.calendar() : calendar;
    }

    /// Returns whether the answer for a date is by its weekends alone, since its year is not one that the calendar
    /// covers.
    ///
    /// @param date the date.
    /// @return `true` if it is.
    public boolean isExtrapolated(final LocalDate date) {
        return !calendar.getCoveredYears().contains(date.getYear());
    }

    /// {@inheritDoc}
    /// It is the calendar's, with "weekends beyond" and the years it covers.
    @Override
    public String getName() {
        return calendar.getName() + " (weekends beyond " + calendar.getCoveredYears() + ")";
    }

    /// {@inheritDoc}
    /// They are the calendar's, which hold in the years it covers.
    @Override
    public List<Holiday> getHolidays() {
        return calendar.getHolidays();
    }

    @Override
    public List<DayOfWeek> getWeekendDays() {
        return calendar.getWeekendDays();
    }

    @Override
    public Set<LocalDate> getWorkingWeekendDays() {
        return calendar.getWorkingWeekendDays();
    }

    /// {@inheritDoc}
    /// It has an answer for every year.
    @Override
    public YearRange getCoveredYears() {
        return YearRange.ALL;
    }

    @Override
    public boolean isHoliday(final LocalDate date) {
        return isExtrapolated(date) ? isWeekendDay(date) : calendar.isHoliday(date);
    }
}
