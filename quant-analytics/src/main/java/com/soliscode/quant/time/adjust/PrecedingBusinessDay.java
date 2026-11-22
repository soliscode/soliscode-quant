/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.adjust;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;

/**
 * This class will adjust the date for any payment that falls on a holiday to the previous business date.
 *
 * <p> This class does not have any state and it designed to be used through a singleton
 * instance provided in the {@link DateAdjustments} class.<p>
 * ```java
 *     DateAdjustment adjust = DateAdjustments.PRECEDING;
 * ```
 * @author evanbergstrom
 * @since 1.0.0
 * @see DateAdjustments
 */
public class PrecedingBusinessDay implements DateAdjustment {

    private final boolean sameMonth;

    /**
     * This class does not have any state and it designed to be used through a singleton
     * instance provided in the {@link DateAdjustments} class.
     * @param sameMonthArg Flag indicating if the new date should be in the same month.
     */
    public PrecedingBusinessDay(final boolean sameMonthArg) {
        this.sameMonth = sameMonthArg;
    }

    /**
     * {@inheritDoc}
     * For the {@link PrecedingBusinessDay} class the value returned by this method
     * will be "Preceding" if the {@code sameMonth} attributer is set to {@code false} or "Modified Preceding"
     * if it is set to {@code true}.
     */
    @Override
    public String getName() {
        return sameMonth ? "Modified Preceding" : "Preceding";
    }

    /**
     * Checks if the object is an instance of PrecedingBusinessDay that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code PrecedingBusinessDay}, {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PrecedingBusinessDay other)) {
            return false;
        }
        return sameMonth == other.sameMonth;
    }

    /**
     * Provides a hash code for this instance of PrecedingBusinessDay.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Objects.hash(getName(), sameMonth);
    }

    /**
     * Gets the string representation of the {@code FollowingBusinessDay} object.
     *
     * @return the string representation if the object.
     */
    @Override
    public String toString() {
        return PrecedingBusinessDay.class.getSimpleName() + "[sameMonth=" + sameMonth + "]";
    }

    /**
     * {@inheritDoc}
     * For the {@link PrecedingBusinessDay} class the value returned by this method will be the
     * previous business date base upon the holiday calendar provided. If the adjusted date would be in previous
     * month and the {@code sameMonth} attribute is set to true, then it will return the following business day
     * instead. The search for a business day in the month stops at its first day, so the calendar is asked only about
     * the days the answer may be: the first day of a calendar's years adjusts without asking about the year before.
     * @see Calendar
     */
    @Override
    public LocalDate adjust(final LocalDate date, final Calendar calendar) {
        if (!sameMonth) {
            return calendar.previousBusinessDateIfHoliday(date);
        }
        final LocalDate monthStart = date.withDayOfMonth(1);
        LocalDate adjusted = date;
        while (!calendar.isBusinessDay(adjusted)) {
            if (adjusted.equals(monthStart)) {
                return calendar.nextBusinessDateIfHoliday(date);
            }
            adjusted = adjusted.minusDays(1);
        }
        return adjusted;
    }
}
