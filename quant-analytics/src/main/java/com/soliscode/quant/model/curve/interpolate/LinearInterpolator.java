/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * A linear interpolation methodology used to interpolate a set of curve points. The two points bracketing the
 * point to be interpolated will be found and a linear interpolation will be plotted between them. This methodology
 * will not work on a curve with less than two points.
 * <p>
 * This interpolation methodology will throw an exception if the interpolated point is outside the range of
 * the curve points. It is only used to specify interpolation and does not know what methodology should be
 * used for extrapolation.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class LinearInterpolator implements Interpolator {

    private final double[] xValues;
    private final double[] yValues;
    private final double[] rises;
    private final double[] runs;

    /**
     * Constructs a linear interpolator for a set of curve points, given as their x-coordinates and y-coordinates.
     * The arrays are copied, and the rise and run of each segment between two points are computed once, here.
     *
     * @param xValuesArg the x-coordinates of the curve points, strictly ascending.
     * @param yValuesArg the y-coordinates of the curve points.
     * @throws NullPointerException if either argument is null.
     * @throws IllegalArgumentException if the arrays are empty or of different lengths, or the x-coordinates are not
     *         finite and strictly ascending.
     */
    public LinearInterpolator(final double[] xValuesArg, final double[] yValuesArg) {
        Knots.check(xValuesArg, yValuesArg);
        this.xValues = xValuesArg.clone();
        this.yValues = yValuesArg.clone();
        this.rises = new double[xValues.length - 1];
        this.runs = new double[xValues.length - 1];
        for (int i = 0; i < rises.length; i++) {
            rises[i] = yValues[i + 1] - yValues[i];
            runs[i] = xValues[i + 1] - xValues[i];
        }
    }

    /**
     * Calculates the y-coordinate for a point whose x-coordinate is inside the range of the curve points. The
     * curve points at the indices provided will be used to plot a linear path between them to find the interpolated
     * y-coordinate.
     *
     * @param lowerIndex the index of the point with the lower x-coordinate.
     * @param higherIndex the index of the point with the higher x-coordinate.
     * @param x the x-coordinate of the point to be interpolated.
     * @return The y-coordinate of the interpolated point.
     * @throws IllegalArgumentException if either index is out of range, or the curve points do not bracket the
     *         interpolated point.
     */
    @Override
    public final double interpolate(final int lowerIndex, final int higherIndex, final double x) {
        if (lowerIndex < 0 || higherIndex >= xValues.length || lowerIndex >= higherIndex) {
            throw Knots.outside(x, xValues[0], xValues[xValues.length - 1]);
        }
        final double x0 = xValues[lowerIndex];
        final double x1 = xValues[higherIndex];
        if (x0 > x || x1 < x) {
            throw new IllegalArgumentException("The points [" + x0 + "," + x1 + "] do not bracket " + x);
        }
        // The same order of operations as before #33, so that every result is unchanged to the last bit.
        if (higherIndex == lowerIndex + 1) {
            return yValues[lowerIndex] + (x - x0) * rises[lowerIndex] / runs[lowerIndex];
        }
        return yValues[lowerIndex] + (x - x0) * (yValues[higherIndex] - yValues[lowerIndex]) / (x1 - x0);
    }
}
