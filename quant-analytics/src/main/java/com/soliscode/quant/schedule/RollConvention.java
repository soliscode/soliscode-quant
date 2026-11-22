/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

/**
 * The interface for date roll conventions, which say on which day of its month each regular date of a
 * {@link PeriodicSchedule} falls. The common conventions are in {@link RollConventions}.
 *
 * <p>A schedule finds each regular date as a whole number of periods from its anchor (the end the dates are generated
 * from), by {@link LocalDate#plusMonths(long)}, which keeps the anchor's day of the month or the month's last day if
 * the month is shorter. The roll convention then moves that date within its month. The business-day adjustment is
 * applied after the roll.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface RollConvention {

    /**
     * Gets the name of the date roll convention.
     * @return The name of the roll convention.
     */
    String  getName();

    /**
     * Moves a date, found a whole number of periods from the schedule's anchor, to the day of its month that the
     * convention gives. The result is in the same month as {@code date}.
     *
     * @param date          The date to roll.
     * @param isEndOfMonth  Whether the schedule's anchor is the last day of its month.
     * @return The rolled date, in the same month.
     */
    LocalDate adjust(LocalDate date, boolean isEndOfMonth);
}
