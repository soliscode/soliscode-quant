/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.LocalDate;

/**
 * The interface for classes that implement date adjustment methodologies. When a payment for an instrument falls
 * on a non-business date, the business date it will occur on must be determined. The common date adjustment
 * methodologies are defined in the {@link com.soliscode.quant.time.adjust.DateAdjustments} class.
 * @author evanbergstrom
 * @since 1.0.0
 * @see com.soliscode.quant.time.adjust.DateAdjustments
 */
public interface DateAdjustment {

    /**
     * Returns the name of the date adjustment methodology.
     * @return The name of the date adjustment methodology.
     */
    String getName();

    /**
     * This method accepts the date that a payment would otherwise occur on and the holiday calendar
     * defining the business days for a market and determines the business date that the payment
     * will occur on. If the date provided is already a business date, the same date will be
     * returned. If it is not a business date, then a new date will be returned, most commonly either
     * the next or previous business date depending on the methodology defined by the implementing
     * class.
     *
     * @param date      The date the payment would otherwise occur on.
     * @param calendar  The holiday calendar defining the business days.
     * @return          The business date the payment will be made on.
     * @see Calendar
     */
    LocalDate adjust(LocalDate date, Calendar calendar);
}
