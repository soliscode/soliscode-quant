/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.TemporalUnit;
import java.util.List;
import java.util.Set;

import com.soliscode.common.core.util.Preconditions;

/**
 * This is the interface and common implementation for holiday calendars. Holiday calendars are used to determine
 * which dates are business days for a financial market. They are used to determine settlement dates for trades
 * and dates that payments will be received.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Calendar {

    /**
     * Gets the name of the calendar.
     * @return the name of the calendar.
     */
    String getName();

    /**
     * Returns a list of all the holidays in the calendar. This method will is overridden by specific calendar
     * implementations.
     *
     * @return A list of the holidays in the calendar
     */
    List<Holiday> getHolidays();

    /**
     * Returns a list of weekend days that are considered holidays. For most calendars, Saturday and Sunday are
     * considered weekend days (i.e. non-business days). That is the default unless overridden by a specific calendar
     * implementation (e.g. {@link NoHolidaysCalendar}). A working weekend day ({@link #getWorkingWeekendDays()}) falls
     * on one of them but is not a holiday.
     *
     * @return A list of weekend days that are holidays.
     */
    List<DayOfWeek> getWeekendDays();

    /**
     * Determines if a day falls on one of the weekend days ({@link #getWeekendDays()}). It tests the day of the week
     * alone, so it is {@code true} on a working weekend day too ({@link #getWorkingWeekendDays()}), which is not a
     * holiday.
     *
     * @param date The date to test.
     * @return {@code true} if the date is a weekend day, {@code false} if it is not.
     */
    default boolean isWeekendDay(final LocalDate date) {
        return getWeekendDays().contains(date.getDayOfWeek());
    }

    /**
     * The working weekend days: the dates on one of the weekend days that the weekend does not close, such as the
     * Saturdays a government makes working days. A holiday on one still closes it. Each falls on one of the weekend
     * days ({@link #getWeekendDays()}) and in the years covered ({@link #getCoveredYears()}).
     *
     * @return the working weekend days, unmodifiable; none by default
     */
    default Set<LocalDate> getWorkingWeekendDays() {
        return Set.of();
    }

    /**
     * Gets the years the calendar covers: those in which its rules and tables hold, as its sources give them. For a
     * date in any other year, {@link #isHoliday(LocalDate)} and every method that goes through it throw
     * {@link YearNotCoveredException}.
     *
     * @return the years covered; every year {@code LocalDate} holds by default
     */
    default YearRange getCoveredYears() {
        return YearRange.ALL;
    }

    /**
     * Test if a date is an observed holiday in the calendar.
     *
     * @param date The date to test.
     * @return {@code true} if the date is a holiday, {@code false} is it is not.
     * @throws YearNotCoveredException if the date's year is not one the calendar covers ({@link #getCoveredYears()})
     */
    boolean isHoliday(LocalDate date);

    /**
     * Test if a date is a business day in the calendar.
     *
     * @param date The date to test.
     * @return {@code true} if the date is a business day, {@code false} is it is not.
     */
    default boolean isBusinessDay(final LocalDate date) {
        return !isHoliday(date);
    }

    /**
     * Finds the next business day after the starting date provided as an argument.
     *
     * @param date The starting date.
     * @return The next business date after the starting date.
     */
    default LocalDate nextBusinessDate(final LocalDate date) {
        LocalDate next = date.plusDays(1);
        while (isHoliday(next)) {
            next = next.plusDays(1);
        }
        return next;
    }

    /**
     * If the date provided as an argument is a business day it is returned, otherwise the next business day after the
     * date is returned.
     *
     * @param date The starting date.
     * @return The earliest business day starting with the date argument.
     */
    default LocalDate nextBusinessDateIfHoliday(final LocalDate date) {
        LocalDate nextOrSame = date;
        while (isHoliday(nextOrSame)) {
            nextOrSame = nextOrSame.plusDays(1);
        }
        return nextOrSame;
    }

    /**
     * Finds the previous business day before the starting date provided as an argument.
     *
     * @param date The starting date.
     * @return The previous business date before the starting date.
     */
    default LocalDate previousBusinessDate(final LocalDate date) {
        LocalDate prev = date.minusDays(1);
        while (isHoliday(prev)) {
            prev = prev.minusDays(1);
        }
        return prev;
    }

    /**
     * If the date provided as an argument is a business day it is returned, otherwise the previous business day before
     * the date is returned.
     *
     * @param date The starting date.
     * @return The latest business day before with the date argument.
     */
    default LocalDate previousBusinessDateIfHoliday(final LocalDate date) {
        LocalDate prevOrSame = date;
        while (isHoliday(prevOrSame)) {
            prevOrSame = prevOrSame.minusDays(1);
        }
        return prevOrSame;
    }

    /**
     * Find a date that is a specified number of business days after the start date.
     *
     * @param date The date to start counting business days from.
     * @param days The number of business days to move forward.
     * @return The date that is the requested number of days after the start date.
     */
    default LocalDate plusBusinessDays(final LocalDate date, final long days) {
        Preconditions.notNull(date, "date");
        LocalDate result = date;
        long remaining = days;
        while (remaining > 0) {
            result = result.plusDays(1);
            if (isBusinessDay(result)) {
                remaining -= 1;
            }
        }
        return result;
    }

    /**
     * Find a date that is a specified number of business days before the start date.
     *
     * @param date The date to start counting business days from.
     * @param days The number of business days to move backward.
     * @return The date that is the requested number of days before the start date.
     */
    default LocalDate minusBusinessDays(final LocalDate date, final long days) {
        Preconditions.notNull(date, "date");
        LocalDate result = date;
        long remaining = days;
        while (remaining > 0) {
            result = result.minusDays(1);
            if (isBusinessDay(result)) {
                remaining -= 1;
            }
        }
        return result;
    }

    /// Moves forward from a starting date a specified number of time units. If the resulting date is not a
    /// business day, the provided date adjustment method will be used to move to an adjacent business day.
    ///
    /// For example, to find a business date 6 months after the starting date, this method would be used
    /// like this:
    /// ```java
    ///     calendar.moveForward(date, 6, ChronoUnit.MONTHS, DateAdjustments.FOLLOWING);
    /// ```
    /// @param date The starting date.
    /// @param n The number of time units to move forward.
    /// @param unit The time unit to use.
    /// @param dateAdjuster The date adjustment methodology to use to move the resulting date to a business day.
    /// @return The business day the specified number of time units after the start date.
    default LocalDate moveForward(final LocalDate date, final long n, final TemporalUnit unit,
            final DateAdjustment dateAdjuster) {
        LocalDate unadjusted = date.plus(n, unit);
        return dateAdjuster.adjust(unadjusted, this);
    }

    /**
     * Moves backward from a starting date a specified number of time units. If the resulting date is not a
     * business day, the provided date adjustment method will be used to move to an adjacent business day.
     * <p>For example, to find a business date 6 months before the starting date, this method would be used
     * like this:</p>
     * ```java
     *     calendar.moveBackward(date, 6, ChronoUnit.MONTHS, DateAdjustments.PRECEDING);
     * ```
     * @param date The starting date.
     * @param n The number of time units to move backward.
     * @param unit The time unit to use.
     * @param dateAdjuster The date adjustment methodology to use to move the resulting date to a business day.
     * @return The business day the specified number of time units before the start date.
     */
    default LocalDate moveBackward(final LocalDate date, final long n, final TemporalUnit unit,
            final DateAdjustment dateAdjuster) {
        LocalDate unadjusted = date.plus(-n, unit);
        return dateAdjuster.adjust(unadjusted, this);
    }

    /**
     * Moves forward from a starting date a specified time period, without adjusting the result to a business day: it
     * passes {@link NoDateAdjustment#INSTANCE} to {@link #moveForward(LocalDate, Period, DateAdjustment)}.
     * <p>For example, to find the date 6 months after the starting date, not adjusted, this method would be used
     * like this:</p>
     * ```java
     *     Period period = Period.ofMonths(6);
     *     calendar.moveForward(date, period);
     * ```
     * @param date The starting date.
     * @param period The time period to move forward.
     * @return The date the period after the start date, not adjusted.
     */
    default LocalDate moveForward(final LocalDate date, final Period period) {
        return moveForward(date, period, NoDateAdjustment.INSTANCE);
    }

    /**
     * Moves forward from a starting date a specified time period. If the resulting date is not a
     * business day, the provided date adjustment method will be used to move to an adjacent business day.
     * <p>For example, to find a business date 6 months after the starting date, this method would be used
     * like this:</p>
     * ```java
     *     Period period = Period.ofMonths(6);
     *     calendar.moveForward(date, period, DateAdjustments.FOLLOWING);
     * ```
     * @param date The starting date.
     * @param period The time period to move forward.
     * @param dateAdjuster The date adjustment methodology to use to move the resulting date to a business day.
     * @return The business day the specified number of time units after the start date.
     */
    default LocalDate moveForward(final LocalDate date, final Period period, final DateAdjustment dateAdjuster) {
        LocalDate result = date;
        for (final TemporalUnit unit : period.getUnits()) {
            result = result.plus(period.get(unit), unit);
        }
        return dateAdjuster.adjust(result, this);
    }

    /**
     * Moves backward from a starting date a specified time period. If the resulting date is not a
     * business day, the provided date adjustment method will be used to move to an adjacent business day.
     * <p>For example, to find a business date 6 months before the starting date, this method would be used
     * like this:</p>
     * ```java
     *     Period period = Period.ofMonths(6);
     *     calendar.moveBackward(date, period, DateAdjustments.FOLLOWING);
     * ```
     * @param date The starting date.
     * @param period The time period to move backward.
     * @param dateAdjuster The date adjustment methodology to use to move the resulting date to a business day.
     * @return The business day the specified number of time units before the start date.
     */
    default LocalDate moveBackward(final LocalDate date, final Period period, final DateAdjustment dateAdjuster) {
        LocalDate result = date;
        for (final TemporalUnit unit : period.getUnits()) {
            result = result.plus(-period.get(unit), unit);
        }
        return dateAdjuster.adjust(result, this);
    }
}
