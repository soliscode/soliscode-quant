/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.stream.Collector;
import java.util.stream.Stream;

/// Defines the interface for an algebra class that allows mathematical code to be written so that it can run
/// with different numerical types, including non-builtin types. To add support for a new numerical type, a
/// new Algebra class can be defined and passed to the method that implements the math operation. The code
/// is not as readable as using the primitive builtin math operations (i.e. +,-,*,/), but since Java does not
/// allow operator overloading, this is the next best approach.
///
/// This interface assumes that all the supported types are equivalent to real numbers (e.g. not integers)
/// and that they can interoperate with doubles.
/// <p>
/// To implement a method that uses an algebra, the method should accept an algebra as a parameter:
/// ```java
///     public <N> N compoundFactor(final N annualRate, final double years, Algebra<N> algebra) {
///         1.0 + annualRate * years;
///         return algebra.plus(1.0, algebra.multiply(annualRate * years));
///     }
/// ```
///
/// Using algebras on primitive double values will be less performant than operation on primitive double, particularly
/// for the basic math operations that do not involve a function call (i.e. +,-,*,/). For this reason, they are best
/// used to implement operations on more complex numeric types that can will also be run on Double values to incur less
/// cpu and memory overhead. If a method wants to provide an optimized implementation for a specific numeric type
/// (e.g. [Double]), it can detect this case and switch on the type.
/// ```java
///      public <N> mathFunction(N x, Algebra<N> algebra) {
///          return switch(x) {
///              case Double d ->  // use primitive math operations
///              default ->  // use Algebra methods.
///          };
///      }
/// ```
/// If for some reason a method needs to perform an operation with an algebra and does not accept at least one parameter
/// of the numeric type `<N>`, the method [Algebra#numericClass] can be used to switch on the type.
/// ```java
///      public <N> mathFunction(Algebra<N> algebra) {
///          return switch(algebra.numericClass) {
///                    case Double.class ->  ...use primitive math operations
///                    default -> ...use Algebra methods.
///          };
///      }
/// ```
/// Algebra types should be stateless. Instances for the predefined algebra types can be found in
/// [Algebras].
///
/// @param <N> A numerical type for the algebra to operate on.
/// @author evanbergstrom
/// @since 1.0.0
public interface Algebra<N> {

    /**
     * Adds the two values and returns the result.
     * <p>
     * \( f(x,y) = x + y \)
     *
     * @param x An instance of the numeric type.
     * @param y An instance of the numeric type.
     * @return The sum of the two arguments as an instance of the numeric type.
     */
    N add(N x, N y);

    /**
     * Adds an instance of the numeric type and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x + y \)
     *
     * @param x An instance of the numeric type.
     * @param y A primitive double value.
     * @return The sum of the two arguments as an instance of the numeric type.
     */
    N add(N x, double y);

    /**
     * Adds a primitive {@code double} and instance of the numeric type and returns the result.
     * <p>
     * \( f(x,y) = x + y \)
     *
     * @param x A primitive double value.
     * @param y An instance of the numeric type.
     * @return The sum of the two arguments as an instance of the numeric type.
     */
    N add(double x, N y);

    /**
     * Subtracts the two values and returns the result.
     * <p>
     * \( f(x,y) = x - y \)
     *
     * @param x An instance of the numeric type.
     * @param y An instance of the numeric type.
     * @return The difference of the two arguments as an instance of the numeric type.
     */
    N subtract(N x, N y);

    /**
     * Subtracts an instance of the numeric type and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x - y \)
     * @param x An instance of the numeric type.
     * @param y A primitive double value.
     * @return The difference of the two arguments as an instance of the numeric type.
     */
    N subtract(N x, double y);

    /**
     * Subtracts a primitive {@code double} and instance of the numeric type and returns the result.
     * <p>
     * \( f(x,y) = x - y \)
     *
     * @param x A primitive double value.
     * @param y An instance of the numeric type.
     * @return The difference of the two arguments as an instance of the numeric type.
     */
    N subtract(double x, N y);

    /**
     * Multiplies the two values and returns the result.
     * <p>
     * \( f(x,y) = x y \)
     *
     * @param x An instance of the numeric type.
     * @param y An instance of the numeric type.
     * @return The product of the two arguments as an instance of the numeric type.
     */
    N multiply(N x, N y);

    /**
     * Multiplies an instance of the numeric type and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x y \)
     * @param x An instance of the numeric type.
     * @param y A primitive double value.
     * @return The product of the two arguments as an instance of the numeric type.
     */
    N multiply(N x, double y);

    /**
     * Multiplies a primitive {@code double} and instance of the numeric type and returns the result.
     * <p>
     * \( f(x,y) = x y \)
     *
     * @param x A primitive double value.
     * @param y An instance of the numeric type.
     * @return The product of the two arguments as an instance of the numeric type.
     */
    N multiply(double x, N y);

    /**
     * Divides the two values and returns the result.
     * \( f(x,y) = x/y \)
     *
     * @param x An instance of the numeric type.
     * @param y An instance of the numeric type.
     * @return The quotient of the two arguments as an instance of the numeric type.
     */
    N divide(N x, N y);

    /**
     * Divides an instance of the numeric type and a primitive {@code double} and returns the result.
     * <p>
     * \( f(x,y) = x/y \)
     * @param x An instance of the numeric type.
     * @param y A primitive double value.
     * @return The quotient of the two arguments as an instance of the numeric type.
     */
    N divide(N x, double y);

    /**
     * Returns the reciprocal of the value.
     * \[ f(x,y) = 1/x \]
     *
     * @param x An instance of the numeric type.
     * @return The reciprocal of the argument.
     */
    N reciprocal(N x);

    /**
     * Divides a primitive {@code double} and instance of the numeric type and returns the result.
     * <p>
     * \( f(x,y) = x/y \)
     *
     * @param x A primitive double value.
     * @param y An instance of the numeric type.
     * @return The quotient of the two arguments as an instance of the numeric type.
     */
    N divide(double x, N y);

    /**
     * Returns the absolute value of a value.
     * <p>
     * \( f(x) = abs(x) \)
     *
     * @param x The value to take the absolute value of.
     * @return the absolute value of the argument as an instance of the numeric type.
     */
    N abs(N x);

    /**
     * Returns Euler's number <i>e</i> raised to the power of a value.
     * <p>
     * \( f(x) = e^x \)
     *
     * @param x The power to raise Euler's number to.
     * @return the result as an instance of the numeric type.
     */
    N exp(N x);

    /**
     * Returns the natural logarithm of a value.
     * <p>
     * \( f(x) = ln(x) \)
     *
     * @param x The value to take the natural logarithm of.
     * @return as an instance of the numeric type.
     */
    N log(N x);

    /**
     * Returns the base-10 logarithm of a value.
     * <p>
     * \( f(x) = log(x) \)
     *
     * @param x The value to take the natural logarithm of.
     * @return the result as an instance of the numeric type.
     */
    N log10(N x);

    /**
     * Returns the value of the numeric type that is closest in value to the argument and is equal to a mathematical
     * integer.
     * @param  x The value to find the integer value closest to.
     * @return the result as an instance of the numeric type.
     */
    N rint(N x);

    /**
     * Returns the square root of a value.
     * <p>
     * \( f(x) = \sqrt{x} \)
     *
     * @param x The value to take the square root of.
     * @return the result as an instance of the numeric type.
     */
    N sqrt(N x);

    /**
     * Returns the cube root of a value.
     * <p>
     * \( f(x) = \sqrt[3]{x} \)
     *
     * @param x The value to take the cube square root of.
     * @return the result as an instance of the numeric type.
     */
    N cbrt(N x);

    /**
     * Returns the result of a value raised to th power of another value.
     * <p>
     * \( f(x) = x^y \)
     * @param x the base value.
     * @param y the exponent.
     * @return the result as an instance of the numeric type.
     */
    N pow(N x, N y);

    /**
     * Returns the result of a double value raised to th power of the value of a numeric type instance.
     * <p>
     * \( f(x) = x^y \)
     * @param x the base value.
     * @param y the exponent.
     * @return the result as an instance of the numeric type.
     */
    N pow(double x, N y);

    /**
     * Returns the result of the value of a numeric instance raised to th power of a double value.
     * <p>
     * \( f(x) = x^y \)
     * @param x the base value.
     * @param y the exponent.
     * @return the result as an instance of the numeric type.
     */
    N pow(N x, double y);

    /**
     * Returns a zero equivalent value. This method takes a parameter so that it can match it's the 'dimensions'
     * when creating the zero value.
     *
     * @param  x   The value to copy the dimensions from.
     * @return the new zero value.
     */
    N zero(N x);

    /**
     * Converts an instance of the numeric type to a double, if that makes sense for the numeric type.
     * @param x  The value to convert to a double.
     * @return the new double value.
     */
    double asDouble(N x);

    /**
     * Returns the class of the numeric type.
     * @return the class of the numeric type.
     */
    Class<N> numericClass();

    /**
     * Returns a collector that will calculate the sum of the numeric values from a {@link Stream}.
     * @param zero a value representing zero for the numeric type.
     * @return the collector to calculate the sum.
     */
    Collector<N, ?, N> sum(N zero);
}
