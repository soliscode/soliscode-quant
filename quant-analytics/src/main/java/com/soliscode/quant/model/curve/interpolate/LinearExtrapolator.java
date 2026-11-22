/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * A linear extrapolation methodology used to extrapolate a set of curve points. The two points at the end
 * of the curve to be extrapolated are used to plot a linear continuation of the curve. If there is only one
 * point in the curve, it will be used as the extrapolated value for all other points. This methodology will
 * not work on  an empty curve.
 * <p>
 * This extrapolation methodology will throw an exception if the extrapolated point is inside the range of
 * the curve points. It is only used to specify extrapolation and does not know what methodology should be
 * used for interpolation.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class LinearExtrapolator implements Extrapolator {

    private final double firstX;
    private final double firstY;
    private final double lastX;
    private final double lowerRise;
    private final double lowerRun;
    private final double beforeLastX;
    private final double beforeLastY;
    private final double higherRise;
    private final double higherRun;

    /**
     * Constructs a linear extrapolator for a set of curve points, given as their x-coordinates and y-coordinates. It
     * keeps only the two points at each end and computes the rise and run of the segment at each end once, here.
     *
     * @param xValues the x-coordinates of the curve points, strictly ascending.
     * @param yValues the y-coordinates of the curve points.
     * @throws NullPointerException if either argument is null.
     * @throws IllegalArgumentException if the arrays are empty or of different lengths, or the x-coordinates are not
     *         finite and strictly ascending.
     */
    public LinearExtrapolator(final double[] xValues, final double[] yValues) {
        Knots.check(xValues, yValues);
        final int last = xValues.length - 1;
        this.firstX = xValues[0];
        this.firstY = yValues[0];
        this.lastX = xValues[last];
        final int second = Math.min(1, last);
        final int beforeLast = Math.max(last - 1, 0);
        this.lowerRise = yValues[second] - yValues[0];
        this.lowerRun = xValues[second] - xValues[0];
        this.beforeLastX = xValues[beforeLast];
        this.beforeLastY = yValues[beforeLast];
        this.higherRise = yValues[last] - yValues[beforeLast];
        this.higherRun = xValues[last] - xValues[beforeLast];
    }

    /**
     * Calculates the y-coordinate for a point whose x-coordinate is outside the range of the curve points.
     * The y-value is calculated based up the following conditions:
     * <ul>
     * <li>If the curve has only one point, the y-coordinate for that point will be returned.</li>
     * <li>If the x-coordinate is lower than the first point on the curve, the value will be extrapolated based upon
     *     the first two points of the curve.</li>
     * <li>If the x-coordinate is higher than the last point on the curve, the value will be extrapolated based upon
     *     the last two points of the curve.</li>
     * </ul>
     *
     * @param x the x-coordinate for the point to be extrapolated.
     * @return the y coordinate for the curve to be extrapolated.
     * @throws IllegalArgumentException if the point to be extrapolated is inside the range of the curve points.
     */
    @Override
    public final double extrapolate(final double x) {
        if (firstX == lastX) {
            return firstY;
        } else if (x < firstX) {
            // Along the first two points and the last two, in the same order of operations as before #33.
            return firstY + (x - firstX) * lowerRise / lowerRun;
        } else if (x > lastX) {
            return beforeLastY + (x - beforeLastX) * higherRise / higherRun;
        } else {
            throw Knots.inside(x, firstX, lastX);
        }
    }
}
