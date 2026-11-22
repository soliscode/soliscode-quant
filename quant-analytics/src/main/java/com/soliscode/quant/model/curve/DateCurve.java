/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.time.LocalDate;
import java.util.function.Function;

import com.soliscode.quant.time.daycount.DayCount;

/**
 * Interface for curves that can be accessed by date. The x-axis of a date curve represents
 * time in years and the Y axis represents a floating rate value. Dates are convented to a
 * fractional number of years using the associated day count methodology ({@link DayCount}).
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface DateCurve {

    /**
     * Gets the base date for the curve. This is the date that the rates were determined.
     *
     * @return the base date for the curve.
     */
    LocalDate getBaseDate();

    /**
     * Gets the value for he curve for a date.
     *
     * @param date the date to get the value for.
     * @return the value at the date.
     */
    double getAtDate(LocalDate date);

    /**
     * Gets the value for he curve for a number of years.
     *
     * @param years the number of years to get the value for.
     * @return the value at the number of years.
     */
    double getAtYear(double years);

    /**
     * Gets the day count methodology associated with the curve. The day count is used to convert from a date to
     * a number of years to perform a lookup on the curve.
     *
     * @return the day count convention.
     */
    DayCount getDayCount();

    /**
     * Converts this curve to a function that takes a number of years as a {@code double}.
     * @return a function that looks up curve values based upon time.
     */
    default Function<Double, Double> asAtYearFunction() {
        return this::getAtYear;
    }

    /**
     * Converts this curve to a function that takes a date.
     * @return a function that looks up curve values based upon date.
     */
    default Function<LocalDate, Double> asAtDateFunction() {
        return this::getAtDate;
    }
}
