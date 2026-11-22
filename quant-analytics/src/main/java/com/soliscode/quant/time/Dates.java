/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

/**
 * Utility methods for LocalDate objects.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class Dates {

    private static final int DAYS_IN_DECEMBER = 31;

    private static final int[][] WEEK_RANGE = {{1, 7}, {8, 14}, {15, 21}, {22, 28}};

    private Dates() {
    }

    /**
     * Get the date for a weekday in a particular week in the month (i.e. 3rd Wednesday in March).
     *
     * @param year the year for the date.
     * @param month the month for the date.
     * @param ordinal the number of the week.
     * @param dayOfWeek the weekday for the date.
     * @return the date.
     */
    public static LocalDate dayOfWeekInMonth(final int year, final Month month, final int ordinal,
            final DayOfWeek dayOfWeek) {
        return YearMonth.of(year, month).atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dayOfWeek));
    }

    /**
     * Determine if this is the weekday in a particular week of the month (i.e. is this the 2nd Monday of the month?).
     *
     * @param date the date to check.
     * @param ordinal the number of the week in the month.
     * @param dayOfWeek the day of week.
     * @return {@code true} if the date is the weekday of the month, {@code false} if it is not.
     */
    public static boolean isDayOfWeekInMonth(final LocalDate date, final int ordinal, final DayOfWeek dayOfWeek) {
        int[] range = WEEK_RANGE[ordinal - 1];
        return date.getDayOfMonth() >= range[0] && date.getDayOfMonth() <= range[1] && date.getDayOfWeek() == dayOfWeek;
    }

    /**
     * Gets the last day of a particular weekday in the month (e.g. the last Friday in the month).
     *
     * @param year the year for the date.
     * @param month the month for the date.
     * @param dayOfWeek the day of the last week in the month to find the date for.
     * @return the date for the last weekday of the month.
     */
    public static LocalDate lastDayOfWeekInMonth(final int year, final Month month, final DayOfWeek dayOfWeek) {
        return YearMonth.of(year, month).atDay(1).with(TemporalAdjusters.lastInMonth(dayOfWeek));
    }

    /**
     * Determines if the date is a weekend day.
     *
     * @param date the date to check.
     * @return {@code true} if the date is a weekend day, {@code false} if it is not.
     */
    public static boolean isWeekendDay(final LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    /**
     * Determines if the date is a weekend day.
     *
     * @param date the date to check.
     * @return {@code true} if the date is a weekend day, {@code false} if it is not.
     */
    public static boolean isWeekDay(final LocalDate date) {
        return date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    /**
     * Determine if a date is the last day of the month.
     *
     * @param date the date to check.
     * @return {@code true} if the date is the last day of the month, {@code false} if it is not.
     */
    public static boolean isLastDayOfMonth(final LocalDate date) {
        return date.getMonth().length(date.isLeapYear()) == date.getDayOfMonth();
    }

    /**
     * Gets the first day of a year.
     *
     * @param date a date in the year to get the first day for.
     * @return the first day of the year.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    public static LocalDate firstDayOfYear(final LocalDate date) {
        return LocalDate.of(date.getYear(), Month.JANUARY, 1);
    }

    /**
     * Gets the last day of a year.
     *
     * @param date a date in the year to get the last day for.
     * @return the last day of the year.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    public static LocalDate lastDayOfYear(final LocalDate date) {
        return LocalDate.of(date.getYear(), Month.DECEMBER, DAYS_IN_DECEMBER);
    }

    /**
     * Returns the earliest of two dates. If the dates are equal, the first date object is returned.
     *
     * @param first  The first date to compare
     * @param second The second date to compare
     * @return The earliest date.
     */
    public static LocalDate min(final LocalDate first, final LocalDate second) {
        if (second.isBefore(first)) {
            return second;
        } else {
            return first;
        }
    }

    /**
     * Find the earliest in a set of dates. If there are multiple dates with the earliest value, The first date object
     * with that vale will be returned.
     *
     * @param values The set of dates to find the earliest of.
     * @return The earliest date
     * @throws IllegalArgumentException If no dates are passed to the function.
     */
    public static LocalDate min(final LocalDate... values) {
        if (values.length <= 1) {
            throw new IllegalArgumentException("min() must be called with at least one date");
        }

        LocalDate minDate = values[0];
        for (int i = 1; i < values.length; i++) {
            if (values[i].isBefore(minDate)) {
                minDate = values[i];
            }
        }
        return minDate;
    }

    /**
     * Returns the latest of two dates. If the dates are equal, the first date object is returned.
     *
     * @param first  The first date to compare
     * @param second The second date to compare
     * @return The latest date.
     */
    public static LocalDate max(final LocalDate first, final LocalDate second) {
        if (second.isAfter(first)) {
            return second;
        } else {
            return first;
        }
    }

    /**
     * Find the latest in a set of dates. If there are multiple dates with the latest value, The first date object with
     * that value will be returned.
     *
     * @param values The set of dates to find the latest of.
     * @return The latest date
     * @throws IllegalArgumentException If no dates are passed to the function.
     */
    public static LocalDate max(final LocalDate... values) {
        if (values.length <= 1) {
            throw new IllegalArgumentException("max() must be called with at least one date");
        }

        LocalDate maxDate = values[0];
        for (int i = 1; i < values.length; i++) {
            if (values[i].isAfter(maxDate)) {
                maxDate = values[i];
            }
        }
        return maxDate;
    }

    /**
     * Constructs a date for a year, month, and day. This is used to construct dates in tables in more
     * terse way than using {@code LocalDate.of()}.
     * @param year the year for the date.
     * @param month the month for the date.
     * @param day the day of the month for the date.
     * @return the new date.
     */
    public static LocalDate date(final int year, final int month, final int day) {
        return LocalDate.of(year, month, day);
    }
}
