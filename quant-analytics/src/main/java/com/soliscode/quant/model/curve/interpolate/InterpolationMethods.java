/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * Utility class that contains builders for the standard interpolation methods.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class InterpolationMethods {

    /** Builds an interpolator for a curve that does not support interpolation. */
    public static final InterpolationMethod NONE = (xValues, yValues) -> new NoInterpolator();

    /** Builds a stepwise interpolator for a curve. */
    public static final InterpolationMethod STEPWISE = StepwiseInterpolator::new;

    /** Builds a linear interpolator for a curve. */
    public static final InterpolationMethod LINEAR = LinearInterpolator::new;

    private InterpolationMethods() {
    }
}
