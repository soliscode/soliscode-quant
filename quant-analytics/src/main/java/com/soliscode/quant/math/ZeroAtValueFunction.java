/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math;

import org.hipparchus.analysis.differentiation.Derivative;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;

import com.soliscode.common.core.util.Preconditions;

/**
 * This class converts a {@code UnivariateDifferentiableFunction} into a function that returns
 * zero at a target value. This is used to provide a function to a solver that is designed to
 * optimize for a zero return value.
 */
public class ZeroAtValueFunction implements UnivariateDifferentiableFunction {

    private final double value;
    private final UnivariateDifferentiableFunction function;

    /**
     * Fields constructor for a {@code ZeroAtValueFunction}.
     *
     * @param valueArg the target value to return zero for.
     * @param functionArg the function to be converted.
     * @throws NullPointerException if the {@code function} argument is null.
     */
    public ZeroAtValueFunction(final double valueArg, final UnivariateDifferentiableFunction functionArg) {
        Preconditions.notNull(functionArg, "function");
        this.value = valueArg;
        this.function = functionArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double value(final double x) {
        return function.value(x) - value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <T extends Derivative<T>> T value(final T t) {
        return function.value(t).subtract(value);
    }
}
