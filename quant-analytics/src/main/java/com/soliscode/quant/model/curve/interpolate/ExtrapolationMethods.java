/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * Utility class that contains builders for the standard extrapolation methods.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class ExtrapolationMethods {

    /** Builds an extrapolator for a curve that does not support extrapolation. */
    public static final ExtrapolationMethod NONE = (xValues, yValues) -> new NoExtrapolator();

    /** Builds a constant extrapolator for a curve. */
    public static final ExtrapolationMethod CONSTANT = ConstantExtrapolator::new;

    /** Builds a linear extrapolator for a curve. */
    public static final ExtrapolationMethod LINEAR = LinearExtrapolator::new;

    // Don't allow instantiation this utility class
    private ExtrapolationMethods() {
    }
}
