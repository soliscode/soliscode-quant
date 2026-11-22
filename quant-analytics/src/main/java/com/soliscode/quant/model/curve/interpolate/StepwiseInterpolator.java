/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * A stepwise interpolation methodology used to interpolate a set of curve points. The two points bracketing the
 * point to be interpolated will be found and the y-coordinate of the first point will be used for all the points
 * between them. This methodology will not work on a curve with less than two points.
 * <p>
 * This interpolation methodology will throw an exception if the interpolated point is outside the range of
 * the curve points. It is only used to specify interpolation and does not know what methodology should be
 * used for extrapolation.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class StepwiseInterpolator implements Interpolator {

    private final double[] xValues;
    private final double[] yValues;

    /**
     * Constructs a stepwise interpolator for a set of curve points, given as their x-coordinates and y-coordinates.
     * The arrays are copied.
     *
     * @param xValuesArg the x-coordinates of the curve points, strictly ascending.
     * @param yValuesArg the y-coordinates of the curve points.
     * @throws NullPointerException if either argument is null.
     * @throws IllegalArgumentException if the arrays are empty or of different lengths, or the x-coordinates are not
     *         finite and strictly ascending.
     */
    public StepwiseInterpolator(final double[] xValuesArg, final double[] yValuesArg) {
        Knots.check(xValuesArg, yValuesArg);
        this.xValues = xValuesArg.clone();
        this.yValues = yValuesArg.clone();
    }

    /**
     * Calculates the y-coordinate for a point whose x-coordinate is inside the range of the curve points. The
     * y-coordinate of the first bracketing curve point will be used.
     *
     * @param lowerIndex the index of the point with the lower x-coordinate.
     * @param higherIndex the index of the point with the higher x-coordinate.
     * @param x the x-coordinate of the point to be interpolated.
     * @return The y-coordinate of the interpolated point.
     * @throws IllegalArgumentException if either index is out of range.
     */
    @Override
    public final double interpolate(final int lowerIndex, final int higherIndex, final double x) {
        if (lowerIndex < 0 || higherIndex >= xValues.length) {
            throw Knots.outside(x, xValues[0], xValues[xValues.length - 1]);
        }
        return yValues[lowerIndex];
    }
}
