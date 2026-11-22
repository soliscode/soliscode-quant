/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;

/**
 * Interface for a date series of factor values.
 *
 * @param <T> the type of the factor value.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface FactorPath<T> extends Factor {

    /**
     * Gets the value of a factor for a given date.
     *
     * @param date the date to retrieve the factor value for.
     * @return the factor value.
     */
    T getAtDate(LocalDate date);

    /**
     * Determines if the factor has a constant value for all dates. This allows some calculations to
     * optimize performance for constant factor values.
     *
     * @return {@code true} if the factor value is constant, {@code false} if it is no.
     */
    boolean isConstant();

    /**
     * Gets an empty factor path.
     * @param <T> the type of the facto value.
     * @return an empty factor path.
     */
    static <T> FactorPath<T> empty() {
        return new FactorPath<>() {
            @Override
            public T getAtDate(final LocalDate date) {
                throw new UnsupportedOperationException("Unimplemented method 'getAtDate'");
            }

            @Override
            public boolean isConstant() {
                return true;
            }
        };
    }
}
