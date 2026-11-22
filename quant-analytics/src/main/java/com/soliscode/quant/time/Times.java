/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Utility methods for LocalDateTime objects.
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class Times {

    private Times() {
    }

    /**
     * Gets a {@code LocalDateTime} object that represents the minimum time in the day. The time will be just after
     * midnight.
     * @param date The date to find the earliest time for.
     * @return The earliest time in the day.
     */
    public static LocalDateTime atStartOfDay(final LocalDate date) {
        return date.atTime(LocalTime.MIN);
    }

    /**
     * Gets a {@code LocalDateTime} object that represents the maximum time in the day. The time will be just before
     * midnight.
     * @param date The date to find the latest time for.
     * @return The latest time in the day.
     */
    public static LocalDateTime atEndOfDay(final LocalDate date) {
        return date.atTime(LocalTime.MAX);
    }

    /**
     * Returns the latest time in the day as of now by a clock. For the clock's current date that will be the current
     * time, for an earlier day the end of the day, and for a later day its start.
     * @param date  The date to find the time for.
     * @param clock The clock that gives the current date and time.
     * @return The latest time of the day as of now.
     */
    public static LocalDateTime lastTimeAsOfNow(final LocalDate date, final Clock clock) {
        LocalDate now = LocalDate.now(clock);
        if (date.isEqual(now)) {
            return LocalDateTime.now(clock);
        } else if (date.isBefore(now)) {
            return atEndOfDay(date);
        } else {
            return atStartOfDay(date);
        }
    }

    /**
     * Returns the earliest of two times. If the times are equal, the first times object is returned.
     *
     * @param first  The first times to compare
     * @param second The second times to compare
     * @return The earliest times.
     */
    public static LocalDateTime min(final LocalDateTime first, final LocalDateTime second) {
        if (second.isBefore(first)) {
            return second;
        } else {
            return first;
        }
    }

    /**
     * Returns the latest of two times. If the times are equal, the first times object is returned.
     *
     * @param first  The first times to compare
     * @param second The second times to compare
     * @return The latest times.
     */
    public static LocalDateTime max(final LocalDateTime first, final LocalDateTime second) {
        if (second.isAfter(first)) {
            return second;
        } else {
            return first;
        }
    }
}
