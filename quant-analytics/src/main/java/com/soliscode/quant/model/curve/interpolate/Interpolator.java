/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * Interface for all interpolation methodologies used to interpolate between points on a curve.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Interpolator {

    /**
     * Interpolate for an x coordinate between two points in a curve. The indices of the points
     * must be provided in increasing order of their x-coordinates.
     * <p>
     * This method takes the indices of the bracketing points instead of just the x-coordinate of
     * the interpolated point because in order to determine that interpolation is required (and
     * not extrapolation), the bracketing points must have already been identified.
     *
     * @param lowerIndex the index of the point with the lower x-coordinate.
     * @param higherIndex the index of the point with the higher x-coordinate.
     * @param x the x-coordinate of the point to be interpolated.
     * @return The y-coordinate of the interpolated point.
     * @throws IndexOutOfBoundsException if either the {@code lowerIndex} or {@code higherIndex} arguments are invalid.
     * @throws IllegalArgumentException if the curve points do not bracket the interpolated point.
     */
    double interpolate(int lowerIndex, int higherIndex, double x);
}
