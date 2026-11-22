/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import com.soliscode.quant.rate.InterestRateBasis;

/**
 * Interface for a market factor in a scenario.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Factor {

    /**
     * Returns a factor path with a constant value for all times.
     *
     * @param <T> The type of the factor value.
     * @param value The constant value of the factor.
     * @return A constant factor path.
     */
    static <T> FactorPath<T> constant(final T value) {
        return new ConstantFactorPath<>(value);
    }

    /**
     * Returns a rate path with a constant value for all times.
     *
     * @param rate The constant value of the rate.
     * @param basis The basis for the rate.
     * @param tenor The tenor of the rate.
     * @return A constant rate path.
     */
    static RatePath constantRate(final Double rate, final InterestRateBasis basis, final Double tenor) {
        return new ConstantRatePath(rate, basis, tenor);
    }

    /**
     * Returns a rate path with a constant value for all times.
     *
     * @param rate The constant value of the rate.
     * @param basis The basis for the rate.
     * @return A constant rate path.
     */
    static RatePath constantRate(final Double rate, final InterestRateBasis basis) {
        return new ConstantRatePath(rate, basis, 0.0);
    }
}
