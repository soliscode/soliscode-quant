/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.adjust;

import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;

/**
 * This class will adjust the date for any payment that falls on a holiday to the next business date.
 * This is the most commonly used {@link DateAdjustment} type.
 *
 * This class does not have any state and it designed to be used through a singletons
 * instance provided in the {@link DateAdjustments} class.
 * ```java
 *     DateAdjustment adjust = DateAdjustments.FOLLOWING;
 * ```
 * @author evanbergstrom
 * @since 1.0.0
 * @see DateAdjustments
 */
public class FollowingBusinessDay implements DateAdjustment {

    private final boolean sameMonth;

    /**
     * This class does not have any state and it designed to be used through a singleton
     * instance provided in the {@link DateAdjustments} class. Consider using the constant
     * {@link DateAdjustments#FOLLOWING} or {@link DateAdjustments#MODIFIED_FOLLOWING} rather
     * than creating a new instance.
     * @param sameMonthArg Flag indicating if the new date should be in the same month.
     */
    public FollowingBusinessDay(final boolean sameMonthArg) {
        this.sameMonth = sameMonthArg;
    }

    /**
     * Checks if the object is an instance of FollowingBusinessDay that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code FollowingBusinessDay}, {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof FollowingBusinessDay other)) {
            return false;
        }
        return sameMonth == other.sameMonth;
    }

    /**
     * Provides a hash code for this instance of FollowingBusinessDay.
     *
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
        return FollowingBusinessDay.class.getSimpleName() + "[sameMonth=" + sameMonth + "]";
    }

    /**
     * {@inheritDoc}
     * For the {@link FollowingBusinessDay} class the value returned by this method
     * will be "Following" if the {@code sameMonth} attributer is set to {@code false} or "Modified Following"
     * if it is set to {@code true}.
     */
    @Override
    public String getName() {
        return sameMonth ? "Modified Following" : "Following";
    }

    /**
     * {@inheritDoc}
     * For the {@link FollowingBusinessDay} class the value returned by this method will be the
     * next business date base upon the holiday calendar provided. If the adjusted date would be in next
     * month and the {@code sameMonth} attribute is set to true, then it will return the preceding business day
     * instead. The search for a business day in the month stops at its last day, so the calendar is asked only about
     * the days the answer may be: the last day of a calendar's years adjusts without asking about the year after.
     */
    @Override
    public LocalDate adjust(final LocalDate date, final Calendar calendar) {
        if (!sameMonth) {
            return calendar.nextBusinessDateIfHoliday(date);
        }
        final LocalDate monthEnd = date.with(TemporalAdjusters.lastDayOfMonth());
        LocalDate adjusted = date;
        while (!calendar.isBusinessDay(adjusted)) {
            if (adjusted.equals(monthEnd)) {
                return calendar.previousBusinessDateIfHoliday(date);
            }
            adjusted = adjusted.plusDays(1);
        }
        return adjusted;
    }
}
