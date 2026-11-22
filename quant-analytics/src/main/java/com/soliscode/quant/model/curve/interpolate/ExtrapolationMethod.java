/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * Interface for extrapolation method builder classes. Instances of these classes are provided to curve
 * builders so that the extrapolation method can be specified while delaying the construction of the
 * extrapolator instance until all the curve points are available. The curve points must be available
 * when the extrapolator is created in order to support extrapolators that need to fit to the curve points.
 * <p>
 * Instances of the various extrapolation methods can be found in the {@link ExtrapolationMethods} utility class.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface ExtrapolationMethod {

    /**
     * Builds an instance of the extrapolator for this methodology on a curve's points, given as their x-coordinates
     * in strictly ascending order and their y-coordinates. The extrapolator must not keep the arrays it is given
     * without copying them.
     *
     * @param xValues the x-coordinates of the curve points, strictly ascending.
     * @param yValues the y-coordinates of the curve points.
     * @return an instance of the extrapolator.
     */
    Extrapolator build(double[] xValues, double[] yValues);
}
