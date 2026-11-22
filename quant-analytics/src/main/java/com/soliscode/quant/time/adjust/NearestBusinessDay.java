/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.adjust;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;

/**
 * This class will adjust the date for any payment that falls on a holiday to the nearest business date.
 *
 * <p> This class does not have any state and it designed to be used through a singleton
 * instance provided in the {@link DateAdjustments} class.<p>
 * ```java
 *     DateAdjustment adjust = DateAdjustments.NEAREST;
 * ```
 * @author evanbergstrom
 * @since 1.0.0
 * @see DateAdjustments
 */
public class NearestBusinessDay implements DateAdjustment {

    /**
     * This class does not have any state and it designed to be used through a singleton
     * instance provided in the {@link DateAdjustments} class.
     */
    NearestBusinessDay() {
    }

    /**
     * Checks if the object is an instance of NearestBusinessDay that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code NearestBusinessDay}, {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        return (obj instanceof NearestBusinessDay);
    }

    /**
     * Provides a hash code for this instance of FollowingBusinessDay.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Objects.hashCode(getName());
    }

    /**
     * Gets the string representation of the {@code NearestBusinessDay} object.
     *
     * @return the string representation if the object.
     */
    @Override
    public String toString() {
        return NearestBusinessDay.class.getSimpleName();
    }

    /**
     * {@inheritDoc}
     * For the {@link NearestBusinessDay} class the value returned by this method
     * will be "Nearest"
     */
    @Override
    public String getName() {
        return "Nearest";
    }

    /**
     * {@inheritDoc}
     * For the {@link NearestBusinessDay} class the value returned by this method will be the
     * nearest business date base upon the holiday calendar provided.
     */
    @Override
    public LocalDate adjust(final LocalDate date, final Calendar calendar) {
      if (calendar.isBusinessDay(date)) {
        return date;
      } else if ((date.getDayOfWeek() == DayOfWeek.SUNDAY) || (date.getDayOfWeek() == DayOfWeek.MONDAY)) {
        return calendar.nextBusinessDate(date);
      } else {
        return calendar.previousBusinessDate(date);
      }
    }
}
