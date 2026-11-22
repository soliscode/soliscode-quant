/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.util.List;

/**
 * Interface for a date schedule: its periods in order, each with unadjusted dates, which interest accrues between,
 * and dates adjusted to business days, on which payments are made.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Schedule {

    /**
     * Get all the unadjusted end dates for the schedule periods in order.
     * @return the unadjusted period end dates.
     */
    List<LocalDate> getDates();

    /**
     * Gets all the end dates for the schedule periods adjusted to business days, in order: the payment dates.
     * @return the adjusted period end dates.
     */
    default List<LocalDate> getAdjustedDates() {
        return getPeriods().stream().map(SchedulePeriod::getAdjustedEndDate).toList();
    }

    /**
     * Gets all the schedule periods in order.
     * @return the schedule periods.
     */
    List<SchedulePeriod> getPeriods();
}
