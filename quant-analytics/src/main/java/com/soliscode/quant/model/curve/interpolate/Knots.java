/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */


package com.soliscode.quant.model.curve.interpolate;

import java.util.Objects;

/// Checks of the knots that an interpolator or extrapolator is built on: the x-coordinates and the y-coordinates of
/// a curve's points, as two arrays of the same length, the x-coordinates strictly ascending.
final class Knots {

    private Knots() {
    }

    /// Refuses knots that are null, empty, of different lengths, or whose x-coordinates are not finite and strictly
    /// ascending.
    ///
    /// @param xValues the x-coordinates.
    /// @param yValues the y-coordinates.
    static void check(final double[] xValues, final double[] yValues) {
        Objects.requireNonNull(xValues, "xValues");
        Objects.requireNonNull(yValues, "yValues");
        if (xValues.length == 0) {
            throw new IllegalArgumentException("xValues: the curve must have at least one point");
        }
        if (xValues.length != yValues.length) {
            throw new IllegalArgumentException("yValues: " + yValues.length + " y-coordinates for "
                + xValues.length + " x-coordinates");
        }
        for (int i = 0; i < xValues.length; i++) {
            if (!Double.isFinite(xValues[i]) || (i > 0 && !(xValues[i] > xValues[i - 1]))) {
                throw new IllegalArgumentException("xValues: the x-coordinates must be finite and strictly "
                    + "ascending, but " + xValues[i] + " is at index " + i);
            }
        }
    }

    static IllegalArgumentException inside(final double x, final double first, final double last) {
        return new IllegalArgumentException("Value " + x + " is inside the range [" + first + "," + last
            + "], use interpolation instead of extrapolation");
    }

    static IllegalArgumentException outside(final double x, final double first, final double last) {
        return new IllegalArgumentException("Value " + x + " is outside the range [" + first + "," + last
            + "], use extrapolation instead of interpolation");
    }
}
