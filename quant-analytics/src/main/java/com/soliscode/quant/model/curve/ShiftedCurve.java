/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.util.Arrays;
import java.util.stream.DoubleStream;

/// A curve with a [CurveShift] added to its values (F-001 design section 21.1): an overlay on the lookup, not a change
/// to the knots, so the shift is exact at every x whatever the interpolation. Its knots are the base curve's and the
/// shift's tenors within them, and its builder holds its values at them, so a curve made from its points keeps the
/// shift there.
final class ShiftedCurve implements Curve {

    private final Curve base;
    private final CurveShift shift;

    ShiftedCurve(final Curve baseArg, final CurveShift shiftArg) {
        this.base = baseArg;
        this.shift = shiftArg;
    }

    @Override
    public double getY(final double x) {
        return base.getY(x) + shift.shiftAt(x);
    }

    /// The base curve's builder, cleared, with a point at each knot at its shifted value, and the base curve's
    /// interpolation and extrapolation.
    @Override
    public Builder builder() {
        final Builder builder = base.builder().clearPoints();
        for (final double x : getKnotXValues()) {
            builder.addPoint(x, getY(x));
        }
        return builder;
    }

    @Override
    public Curve withLastKnot(final double yValue) {
        return builder().build().withLastKnot(yValue);
    }

    /// The base curve's knots and those of the shift's tenors that lie within them, in ascending order, so that no
    /// point needs the base to extrapolate.
    @Override
    public double[] getKnotXValues() {
        final double[] knots = base.getKnotXValues();
        if (!(shift instanceof CurveShift.KeyRate keyRate) || knots.length == 0) {
            return knots;
        }
        final double first = knots[0];
        final double last = knots[knots.length - 1];
        final DoubleStream tenors = Arrays.stream(keyRate.getTenors()).filter(t -> t > first && t < last);
        return DoubleStream.concat(Arrays.stream(knots), tenors).sorted().distinct().toArray();
    }
}
