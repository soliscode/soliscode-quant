/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;

import com.soliscode.common.core.util.Preconditions;

/**
 * Factor path for factors with a constant value for all dates.
 *
 * @param <T> the type of the factor value.
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ConstantFactorPath<T> implements FactorPath<T> {
    private final T factor;

    /**
     * Construct a factor path with a constant value.
     * @param factorArg The constant value of the factor.
     */
    public ConstantFactorPath(final T factorArg) {
        Preconditions.notNull(factorArg, "factor");
        this.factor = factorArg;
    }

    /**
     * {@inheritDoc}
     * This method will always return the same value for any date.
     */
    @Override
    public T getAtDate(final LocalDate date) {
        return factor;
    }

    /**
     * {@inheritDoc}
     * @return {@code true}.
     */
    @Override
    public boolean isConstant() {
        return true;
    }
}
