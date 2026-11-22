/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * Interface for interpolation method builder classes. Instances of these classes are provided to curve
 * builders so that the interpolation method can be specified while delaying the construction of the
 * interpolator instance until all the curve points are available. The curve points must be available
 * when the interpolator is created in order to support interpolators that need to fit to the curve points.
 * <p>
 * Instances of the various interpolation methods can be found in the {@link InterpolationMethods} utility class.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface InterpolationMethod {

    /**
     * Builds an instance of the interpolator for this methodology on a curve's points, given as their x-coordinates
     * in strictly ascending order and their y-coordinates. The interpolator must not keep the arrays it is given
     * without copying them.
     *
     * @param xValues the x-coordinates of the curve points, strictly ascending.
     * @param yValues the y-coordinates of the curve points.
     * @return an instance of the interpolator.
     */
    Interpolator build(double[] xValues, double[] yValues);
}
