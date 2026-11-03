package com.soliscode.quant.model;

import java.time.LocalDate;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * A factor path the support a rate. This represents the same rate at different points in time along the rate path.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface RatePath extends FactorPath<Double> {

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
