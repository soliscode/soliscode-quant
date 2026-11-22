/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * This extrapolation methodology does not support extrapolation. This class is used when no
 * extrapolation is outside the range of the curve points.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class NoExtrapolator implements Extrapolator {

    /**
     * Creates a new {@code NoExtrapolator}.
     */
    public NoExtrapolator() {
    }

    /**
     * Does not do any extrapolation and always throws a {@link UnsupportedOperationException}.
     *
     * @param x the x-coordinate of the point to be extrapolated.
     * @return never returns a value.
     * @throws UnsupportedOperationException always.
     */
    @Override
    public double extrapolate(final double x) {
        throw new UnsupportedOperationException("Extrapolation is not supported");
    }
}
