/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.util.function.Function;

/**
 * Interface for curve classes. These classes provide the y-coordinate for each x-coordinate on the curve.
 * <p>
 * A curve is immutable: a change to its points makes a new curve, through {@link #builder()} or
 * {@link #withLastKnot(double)}, and leaves this one as it was.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Curve {

    /**
     * Get the y-coordinate of a point with the specified x-coordinate.
     *
     * @param x the x-coordinate for the point.
     * @return the y-coordinate for the point.
     */
    double getY(double x);

    /**
     * Creates a builder initialized with the values from this curve instance: its points and its interpolation and
     * extrapolation methods. Changes to the builder do not change this curve.
     * @return An instance of the builder.
     */
    Builder builder();

    /**
     * Creates a curve that is this one with a new y-coordinate at its last point, the one with the highest
     * x-coordinate, and the same interpolation and extrapolation methods. This curve is unchanged.
     *
     * @param yValue the new y-coordinate of the last point.
     * @return the new curve.
     */
    Curve withLastKnot(double yValue);

    /**
     * Converts the curve to a single argument function on the x-coordinate.
     *
     * @return A function object.
     */
    default Function<Double, Double> asFunction() {
        return this::getY;
    }

    /**
     * The base class for curve builder classes.
     */
    interface Builder {
        /**
         * Add a point to the curve. The points do not need to be added in the order of the x-coordinates,
         * they will be sorted when the curve is built.
         *
         * @param xValue the x-coordinate for the point.
         * @param yValue the y-coordinate for the point.
         * @return An instance of the builder.
         */
        Builder addPoint(double xValue, double yValue);

        /**
         * Sets the coordinates of the last point added to the curve.
         *
         * @param xValue the new x-coordinate for the point.
         * @param yValue the new y-coordinate for the point.
         * @return An instance of the builder.
         * @throws IllegalStateException if no point has been added.
         */
        Builder setLastPoint(double xValue, double yValue);

        /**
         * Creates a copy of this builder, with its points and settings, which later changes to either do not reach.
         *
         * @return the copy.
         */
        Builder copy();

        /**
         * Removes every point added to the builder, keeping its other settings.
         *
         * @return An instance of the builder.
         */
        Builder clearPoints();

        /**
         * Creates an instance of the curve based upon the values set into the builder. The curve holds a copy of the
         * points, so later changes to the builder do not change it.
         * @return An instance of the curve.
         */
        Curve build();
    }

    /**
     * Gets the x-coordinates of the curve's points, in ascending order.
     * @return a copy of the x-coordinates, which the caller may change without changing the curve.
     */
    double[] getKnotXValues();
}
