/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

/**
 * Utility class that contains instances of algebras for various numeric types.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class Algebras {

    /**
     * Algebra for math operations on {@code Double} values.
     */
    public static final Algebra<Double> DOUBLE = new DoubleAlgebra();

    /**
     * Algebra for math operations on {@code DerivativeStructure} values.
     */
    public static final Algebra<DerivativeStructure> DERIVATIVE_STRUCTURE = new DerivativeStructureAlgebra();

    private Algebras() {
    }

    /**
     * Gets an appropriate algebra based upon an instance of the numeric type.
     *
     * @param <T> The type of the numeric argument.
     * @param t An instance of the numeric type.
     * @return An appropriate algebra.
     * @throws UnsupportedOperationException if no appropriate algebra is available.
     */
    @SuppressWarnings("unchecked")
     public static <T> Algebra<T> of(final T t) {
        if (t instanceof Double) {
            return (Algebra<T>) DOUBLE;
        } else if (t instanceof DerivativeStructure) {
            return (Algebra<T>) DERIVATIVE_STRUCTURE;
        } else {
            throw new UnsupportedOperationException("Cannot find an algebra for " + t.getClass().getSimpleName());
        }
    }
}
