/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.stream.Collector;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

/**
 * Implements as algebra on instances of {@code DerivativeStructure}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DerivativeStructureAlgebra implements Algebra<DerivativeStructure> {

    /**
     * Creates a new {@code DerivativeStructureAlgebra}.
     */
    public DerivativeStructureAlgebra() {
    }

    /**
     * Adds the two {@code DerivativeStructure} values and returns the result.
     * <p>
     * \[ f(x,y) = x + y \]
     * \[ f'(x,y) = x' + y' \]
     * \[ f''(x,y) = x'' + y'' \]
     * \[ f'''(x,y) = ... \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a {@code DerivativeStructure} value.
     * @return The sum of the two arguments as an instance of {@code DerivativeStructure}.
     */
    @Override
    public DerivativeStructure add(final DerivativeStructure x, final DerivativeStructure y) {
        return x.add(y);
    }

    /**
     * Adds the {@code DerivativeStructure} value and the {@code double} value and returns the result.
     * <p>
     * \[ f(x,y) = x + y \]
     * \[ f'(x,y) = x' + 1 \]
     * \[ f''(x,y) = x'' \]
     * \[ f'''(x,y) = ... \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a double value
     * @return The sum of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure add(final DerivativeStructure x, final double y) {
        return x.add(y);
    }

    /**
     * Adds the {@code double} value and the {@code DerivativeStructure} value and returns the result.
     * <p>
     * \[ f(x,y) = x + y \]
     * \[ f'(x,y) = 1 + y' \]
     * \[ f''(x,y) = y'' \]
     * \[ f'''(x,y) = ... \]
     *
     * @param x a double value
     * @param y a {@code DerivativeStructure} value.
     * @return The sum of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure add(final double x, final DerivativeStructure y) {
        return y.add(x);
    }

    /**
     * Subtracts the two {@code DerivativeStructure} values and returns the result.
     * <p>
     * \[ f(x,y) = x - y \]
     * \[ f'(x,y) = x' - y' \]
     * \[ f''(x,y) = x'' - y'' \]
     * \[ f'''(x,y) = ... \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a {@code DerivativeStructure} value.
     * @return The difference of the two arguments as an instance of {@code DerivativeStructure}.
     */
    @Override
    public DerivativeStructure subtract(final DerivativeStructure x, final DerivativeStructure y) {
        return x.subtract(y);
    }

    /**
     * Subtracts the {@code DerivativeStructure} value and the {@code double} value and returns the result.
     * <p>
     * \[ f(x,y) = x - y \]
     * \[ f'(x,y) = x' - 1 \]
     * \[ f''(x,y) = x'' \]
     * \[ f'''(x,y) = ... \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a double value
     * @return The difference of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure subtract(final DerivativeStructure x, final double y) {
        return x.subtract(y);
    }

    /**
     * Adds the {@code double} value and the {@code DerivativeStructure} value and returns the result.
     * <p>
     * \[ f(x,y) = x - y \]
     * \[ f'(x,y) = 1 - y' \]
     * \[ f''(x,y) = y'' \]
     * \[ f'''(x,y) = ... \]
     *
     * @param x a double value
     * @param y a {@code DerivativeStructure} value.
     * @return The difference of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure subtract(final double x, final DerivativeStructure y) {
        return y.getFactory().constant(x).subtract(y);
    }

    /**
     * Multiplies the two {@code DerivativeStructure} values and returns the result.
     * <p>
     * \[ f(x,y) = x * y \]
     * \[ f'(x,y) = x * y + x * y' \]
     * \[ f''(x,y) = ... \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a {@code DerivativeStructure} value.
     * @return The product of the two arguments as an instance of {@code DerivativeStructure}.
     */
    @Override
    public DerivativeStructure multiply(final DerivativeStructure x, final DerivativeStructure y) {
        return x.multiply(y);
    }

    /**
     * Multiplies the {@code DerivativeStructure} value and the {@code double} value and returns the result.
     * <p>
     * \[ f(x,y) = x * y \]
     * \[ f'(x,y) = 2 * x \]
     * \[ f''(x,y) = ... \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a double value
     * @return The product of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure multiply(final DerivativeStructure x, final double y) {
        return x.multiply(y);
    }

    /**
     * Multiplies the {@code double} value and the {@code DerivativeStructure} value and returns the result.
     * <p>
     * \[ f(x,y) = x * y \]
     * \[ f'(x,y) = 2 * y' \]
     * \[ f''(x,y) = ... \]
     *
     * @param x a double value
     * @param y a {@code DerivativeStructure} value.
     * @return The product of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure multiply(final double x, final DerivativeStructure y) {
        return y.getFactory().constant(x).multiply(y);
    }

    /**
     * Divides the two {@code DerivativeStructure} values and returns the result.
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a {@code DerivativeStructure} value.
     * @return The ratio of the two arguments as an instance of {@code DerivativeStructure}.
     */
    @Override
    public DerivativeStructure divide(final DerivativeStructure x, final DerivativeStructure y) {
        return x.divide(y);
    }

    /**
     * Divides the {@code DerivativeStructure} value and the {@code double} value and returns the result.
     *
     * @param x a {@code DerivativeStructure} value.
     * @param y a double value
     * @return The ration of the two arguments as an instance of {@code Double}.
     */
    @Override
    public DerivativeStructure divide(final DerivativeStructure x, final double y) {
        return x.divide(y);
    }

    /**
     * Divides the {@code double} value and the {@code DerivativeStructure} value and returns the result.
     *
     * @param x a double value
     * @param y a {@code DerivativeStructure} value.
     * @return The ratio of the two arguments as an instance of {@code DerivativeStructure}.
     */
    @Override
    public DerivativeStructure divide(final double x, final DerivativeStructure y) {
        return y.getFactory().constant(x).divide(y);
    }

    /**
     * Returns the reciprocal of the value.
     * \[ f(x,y) = 1/x \]
     *
     * @param x a {@code DerivativeStructure} value.
     * @return The reciprocal of the argument as an instance of {@code DerivativeStructure}..
     */
    @Override
    public DerivativeStructure reciprocal(final DerivativeStructure x) {
        return x.reciprocal();
    }

    /**
     * Finds the absolute value of a {@code DerivativeStructure} value.
     * @param x a {@code DerivativeStructure} value.
     * @return the absolute value of x.
     */
    @Override
    public DerivativeStructure abs(final DerivativeStructure x) {
        return x.abs();
    }

    /**
     * Returns a zero value with the dame structure as an example value.
     * @param x an example vale.
     * @return an instance of {@code DerivativeStructure} with a zero value.
     */
    @Override
    public DerivativeStructure zero(final DerivativeStructure x) {
        return x.getFactory().constant(0.0);
    }

    /**
     * Gets the value of a {@code DerivativeStructure} object as a {@code double}.
     *
     * @param x the value to get as a {@code double}.
     * @return a {@code double} value.
     */
    @Override
    public double asDouble(final DerivativeStructure x) {
        return x.getValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure exp(final DerivativeStructure x) {
        return x.exp();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure log(final DerivativeStructure x) {
        return x.log();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure log10(final DerivativeStructure x) {
        return x.log10();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure rint(final DerivativeStructure x) {
        return x.rint();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure sqrt(final DerivativeStructure x) {
        return x.sqrt();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure cbrt(final DerivativeStructure x) {
        return x.cbrt();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure pow(final DerivativeStructure x, final DerivativeStructure y) {
        return x.pow(y);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure pow(final double x, final DerivativeStructure y) {
        return y.getFactory().constant(x).pow(y);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure pow(final DerivativeStructure x, final double y) {
        return x.pow(y);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Class<DerivativeStructure> numericClass() {
        return DerivativeStructure.class;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collector<DerivativeStructure, ?, DerivativeStructure> sum(final DerivativeStructure zero) {
        return DerivativeStructureCollectors.sum(zero);
    }
}
