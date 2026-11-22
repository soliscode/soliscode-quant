/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;

import com.soliscode.quant.rate.BenchmarkRates;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * A factor path the support a rate. This represents the same rate at different points in time along the rate path.
 * It is the {@link BenchmarkRates} a {@link com.soliscode.quant.rate.FloatingRate} floats on.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface RatePath extends FactorPath<Double>, BenchmarkRates {

    /**
     * Gets the rate at a date on the path.
     *
     * @param date the date to get he rate for.
     * @return the rate at the date.
     */
    FixedRate getRateAtDate(LocalDate date);

    /**
     * Gets the rate at a number of years in the future on the path.
     * @param years the number of years to look up the date for.
     *
     * @return the rate at that number of years.x
     */
    FixedRate getRateAtYears(double years);

    /**
     * Get the basis for the rate.
     *
     * @return the interest rate basis.
     */
    InterestRateBasis getBasis();
}
