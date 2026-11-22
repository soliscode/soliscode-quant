/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * Interface for a rate curve. Rate curves will have a base date, normally the date on which the rates were determined,
 * and the interest rate basis for the rates.
 * <p>
 * This class assumes that all the rates have the same interest rate basis. To represent rates that have not been
 * normalized, use {@link YieldTermStructure}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface RateCurve extends DateCurve {

    /**
     * Gets the interest rate basis for all the rates in the curve.
     *
     * @return the interest rate basis for the rates in the curve.
     */
    InterestRateBasis getBasis();
}
