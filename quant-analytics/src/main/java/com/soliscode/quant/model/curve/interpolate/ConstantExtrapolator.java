/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;

/**
 * A constant extrapolation methodology used to extrapolate a set of curve points. The y-coordinates of the points at
 * each end of the curve will be used for any points beyond that end of the curve. If there is only one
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
public class ConstantExtrapolator implements Extrapolator {

    private final double firstX;
    private final double firstY;
    private final double lastX;
    private final double lastY;

    /**
     * Constructs a constant extrapolator for a set of curve points, given as their x-coordinates and y-coordinates.
     * It keeps only the points at each end.
     *
     * @param xValues the x-coordinates of the curve points, strictly ascending.
     * @param yValues the y-coordinates of the curve points.
     * @throws NullPointerException if either argument is null.
     * @throws IllegalArgumentException if the arrays are empty or of different lengths, or the x-coordinates are not
     *         finite and strictly ascending.
     */
    public ConstantExtrapolator(final double[] xValues, final double[] yValues) {
        Knots.check(xValues, yValues);
        this.firstX = xValues[0];
        this.firstY = yValues[0];
        this.lastX = xValues[xValues.length - 1];
        this.lastY = yValues[yValues.length - 1];
    }

    /**
     * Calculates the y-coordinate for a point whose x-coordinate is outside the range of the curve points.
     * The y-value is calculated based up the following conditions:
     * <ul>
     * <li>If the curve has only one point, the y-coordinate for that point will be returned.</li>
     * <li>If the x-coordinate is lower than the first point on the curve, the value will the y-coordinate of the
     *     lowest point</li>
     * <li>If the x-coordinate is higher than the last point on the curve, the value will the y-coordinate of the
     *     highest point</li>
     * </ul>
     *
     * @param x the x-coordinate for the point to be extrapolated.
     * @return the y coordinate for the curve to be extrapolated.
     * @throws IllegalArgumentException if the point to be extrapolated is inside the range of the curve points.
     */
    @Override
    public double extrapolate(final double x) {
        if (x < firstX) {
            return firstY;
        } else if (x > lastX) {
            return lastY;
        } else {
            throw Knots.inside(x, firstX, lastX);
        }
    }
}
