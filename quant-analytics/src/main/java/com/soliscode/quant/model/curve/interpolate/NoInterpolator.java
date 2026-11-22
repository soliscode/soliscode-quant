/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * This interpolation methodology does not support interpolation. This class is used when no
 * interpolation is desired between curve points (i.e. only lookups of the values of the curve
 * points are intended), or for curves of a single point that cannot support interpolation.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class NoInterpolator implements Interpolator {

    /**
     * Creates a new {@code NoInterpolator}.
     */
    public NoInterpolator() {
    }

    /**
     * Does not do any interpolation and always throws a {@link UnsupportedOperationException}.
     *
     * @param lowerIndex the index of the point with the lower x-coordinate.
     * @param higherIndex the index of the point with the higher x-coordinate.
     * @param x the x-coordinate of the point to be interpolated.
     * @return never returns a value.
     * @throws UnsupportedOperationException always.
     */
    @Override
    public double interpolate(final int lowerIndex, final int higherIndex, final double x) {
        throw new UnsupportedOperationException("Interpolation is not supported");
    }
}
