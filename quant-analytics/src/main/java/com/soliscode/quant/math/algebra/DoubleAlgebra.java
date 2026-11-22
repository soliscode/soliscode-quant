/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.stream.Collector;

/**
 * Implements as algebra on instances of {@code Double}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DoubleAlgebra implements Algebra<Double> {

    /**
     * Default constructor for a double algebra. Use the static instance {@link Algebras#DOUBLE} instead.
     */
    public DoubleAlgebra() {
    }

    /**
     * Adds the two double values and returns the result.
     * <p>
     * \( f(x,y) = x + y \)
     *
     * @param x a {@code Double} value.
     * @param y a {@code Double} value.
     * @return The sum of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double add(final Double x, final Double y) {
        return x + y;
    }

    /**
     * Adds the two double values and returns the result.
     * <p>
     * \( f(x,y) = x + y \)
     *
     * @param x a {@code Double} value.
     * @param y a double value
     * @return The sum of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double add(final Double x, final double y) {
        return x + y;
    }

    /**
     * Adds the two double values and returns the result.
     * <p>
     * \( f(x,y) = x + y \)
     *
     * @param x a double value
     * @param y a {@code Double} value.
     * @return The sum of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double add(final double x, final Double y) {
        return x + y;
    }

    /**
     * Subtracts the two values and returns the result.
     * <p>
     * \( f(x,y) = x - y \)
     *
     * @param x An instance of {@code Double}.
     * @param y An instance of {@code Double}.
     * @return The difference of the two arguments as an instance of Double.
     */
    @Override
    public Double subtract(final Double x, final Double y) {
        return x - y;
    }

    /**
     * Subtracts an instance of {@code Double} and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x - y \)
     * @param x An instance of {@code Double}.
     * @param y A primitive double value.
     * @return The difference of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double subtract(final Double x, final double y) {
        return x - y;
    }

    /**
     * Subtracts a primitive {@code double} and instance of {@code Double} and returns the result.
     * <p>
     * \( f(x,y) = x - y \)
     *
     * @param x A primitive double value.
     * @param y An instance of {@code Double}.
     * @return The difference of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double subtract(final double x, final Double y) {
        return x - y;
    }

    /**
     * Multiplies the two values and returns the result.
     * <p>
     * \[ f(x,y) = x y \]
     *
     * @param x An instance of {@code Double}.
     * @param y An instance of {@code Double}.
     * @return The product of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double multiply(final Double x, final Double y) {
        return x * y;
    }

    /**
     * Multiplies an instance of {@code Double} and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x y \)
     * @param x An instance of {@code Double}.
     * @param y A primitive double value.
     * @return The product of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double multiply(final Double x, final double y) {
        return x * y;
    }

    /**
     * Multiplies a primitive {@code double} and instance of {@code Double} and returns the result.
     * <p>
     * \( f(x,y) = x y \)
     *
     * @param x A primitive double value.
     * @param y An instance of {@code Double}.
     * @return The product of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double multiply(final double x, final Double y) {
        return x * y;
    }

    /**
     * Divides the two values and returns the result.
     * <p>
     * \( f(x,y) = x/y \)
     *
     * @param x An instance of {@code Double}.
     * @param y An instance of {@code Double}.
     * @return The quotient of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double divide(final Double x, final Double y) {
        return x / y;
    }

    /**
     * Divides an instance of {@code Double} and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x/y \)
     * @param x An instance of {@code Double}.
     * @param y A primitive double value.
     * @return The quotient of the two arguments as an instance of {@code Double}.
     */
    @Override
    public Double divide(final Double x, final double y) {
        return x / y;
    }

    /**
     * Divides a primitive {@code double} and instance of {@code Double} and returns the result.
     * <p>
     * \( f(x,y) = x/y \)
     *
     * @param x A primitive double value.
     * @param y An instance of {@code Double}.
     * @return The quotient of the two arguments as an instance of `Double`.
     */
    @Override
    public Double divide(final double x, final Double y) {
        return x / y;
    }

    /**
     * Returns the reciprocal of the value.
     * \[ f(x,y) = 1/x \]
     *
     * @param x A primitive double value.
     * @return The reciprocal of the argument as an instance of `Double`.
     */
    @Override
    public Double reciprocal(final Double x) {
        return 1.0 / x;
    }

    /**
     * Returns a zero as an instance of {@code Double}. The argument will be ignored.
     *
     * @param  x   An instance of {@code Double}
     * @return the new zero value.
     */
    @Override
    public Double zero(final Double x) {
        return 0.0;
    }

    /**
     * Converts an instance of {@code Double} to a primitive double, if that makes sense for the numeric type.
     * @param x  The value to convert to a double.
     * @return the new double value.
     */
    @Override
    public double asDouble(final Double x) {
        return x;
    }

    /**
     * Returns the absolute value of an {@code Double} value.
     * <p>
     * \( f(x) = abs(x) \)
     *
     * @param x The value to take the absolute value of.
     * @return the absolute value of the argument as an instance of {@code Double}.
     */
    @Override
    public Double abs(final Double x) {
        return Math.abs(x);
    }

    /**
     * Returns Euler's number <i>e</i> raised to the power of a value.
     * <p>
     * \[ f(x) = e^x \]
     *
     * @param x The power to raise Euler's number to.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double exp(final Double x) {
        return Math.exp(x);
    }

    /**
     * Returns the natural logarithm of a value.
     * <p>
     * \( f(x) = ln(x) \)
     *
     * @param x The value to take the natural logarithm of.
     * @return as an instance of {@code Double}.
     */
    @Override
    public Double log(final Double x) {
        return Math.log(x);
    }

    /**
     * Returns the base-10 logarithm of a value.
     * <p>
     * \( f(x) = log(x) \)
     *
     * @param x The value to take the natural logarithm of.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double log10(final Double x) {
        return Math.log10(x);
    }

    /**
     * Returns the value of the {@code Double} that is closest in value to the argument and is equal to a mathematical
     * integer.
     * @param  x The value to find the integer value closest to.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double rint(final Double x) {
        return Math.rint(x);
    }

    /**
     * Returns the square root of a value.
     * <p>
     * \( f(x) = \sqrt{x} \)
     *
     * @param x The value to take the square root of.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double sqrt(final Double x) {
        return Math.sqrt(x);
    }

    /**
     * Returns the cube root of a value.
     * <p>
     * \( f(x) = \sqrt[3]{x} \)
     *
     * @param x The value to take the cube root of.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double cbrt(final Double x) {
        return Math.cbrt(x);
    }

    /**
     * Returns the result of a value raised to th power of another value.
     * <p>
     * \( f(x) = x^y \)
     * @param x the base value.
     * @param y the exponent.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double pow(final Double x, final Double y) {
        return Math.pow(x, y);
    }

    /**
     * Returns the result of a double value raised to th power of the value of a {@code Double} instance.
     * <p>
     * \[ f(x) = x^y \]
     *
     * @param x the base value.
     * @param y the exponent.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double pow(final double x, final Double y) {
        return Math.pow(x, y);
    }

    /**
     * Returns the result of the value of a {@code Double} instance raised to th power of a double value.
     * <p>
     * \[ f(x) = x^y \]
     *
     * @param x the base value.
     * @param y the exponent.
     * @return the result as an instance of {@code Double}.
     */
    @Override
    public Double pow(final Double x, final double y) {
        return Math.pow(x, y);
    }

    /**
     * Returns the class of {@code Double} (i.e. {@code Class<Double>}).
     * @return An instance of {@code Class<Double>}.
     */
    @Override
    public Class<Double> numericClass() {
        return Double.class;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collector<Double, ?, Double> sum(final Double zero) {
        return DoubleCollectors.sum();
    }
}
