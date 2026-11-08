package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.curve.CurvePoint;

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

    private final List<? extends CurvePoint> points;

    /**
     * Constructs a stepwise extrapolator for a set of curve points.
     *
     * @param pointsArg the point on the curve to be extrapolated.
     * @throws NullPointerException if the {@code points} argument is null.
     * @throws IllegalArgumentException if the {@code points} argument is empty.
     */
    public StepwiseInterpolator(final List<? extends CurvePoint> pointsArg) {
        Preconditions.notNull(pointsArg);
        Preconditions.notEmpty(pointsArg);
        this.points = pointsArg;
    }

    /**
     * Calculates the y-coordinate for a point whose x-coordinate is inside the range of the curve points. The
     * y-coordinate of the first bracketing curve point will be used.
     *
     * @param lowerIndex the index of the point with the lower x-coordinate.
     * @param higherIndex the index of the point with the higher x-coordinate.
     * @param x the x-coordinate of the point to be interpolated.
     * @return The y-coordinate of the interpolated point.
     * @throws IndexOutOfBoundsException if either the {@code lowerIndex} is invalid.
     */
    @Override
    public final double interpolate(final int lowerIndex, final int higherIndex, final double x) {
        if (lowerIndex < 0 || higherIndex >= points.size()) {
            throw new IllegalArgumentException("Value " + x + "is outside the range [" + points.getFirst().getX()
            + "," + points.getLast().getX() + "], use extrapolation instead of interpolation");
        }
        return points.get(lowerIndex).getY();
    }
}
