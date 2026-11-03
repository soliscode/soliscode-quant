package com.soliscode.quant.time;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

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
     * Returns the latest time in the day as of now. For the current date that will be the current time, for any other
     * day it will be the end of the day.
     * @param date The date to find the time for.
     * @return The latest time of the day as of now.
     */
    public static LocalDateTime lastTimeAsOfNow(final LocalDate date) {
        LocalDate now = LocalDate.now(ZoneId.systemDefault());
        if (date.isEqual(now)) {
            return LocalDateTime.now(ZoneId.systemDefault());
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
