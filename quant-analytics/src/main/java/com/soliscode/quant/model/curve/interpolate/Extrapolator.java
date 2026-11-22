/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * Interface for all extrapolation methodologies used to find points outside the range of the curve.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */

public interface Extrapolator {

    /**
     * Interpolate for an x coordinate outside the range of a curve.
     *
     * @param x the x-coordinate of the point to be extrapolated.
     * @return The y-coordinate of the extrapolated point.
     * @throws IndexOutOfBoundsException if either the {@code lowerIndex} or {@code higherIndex} arguments are invalid.
     * @throws IllegalArgumentException if the curve points do not bracket the interpolated point.
     */
    double extrapolate(double x);
}
