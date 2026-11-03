package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import com.soliscode.quant.model.curve.CurvePoint;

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

    private final List<? extends CurvePoint> points;

    /**
     * Constructs a constant extrapolator for a set of curve points.
     *
     * @param pointsArg the point on the curve to be extrapolated.
     * @throws NullPointerException if the {@code points} argument is null.
     * @throws IllegalArgumentException if the {@code points} argument is empty.
     */
    public ConstantExtrapolator(final List<? extends CurvePoint> pointsArg) {
        if (pointsArg.isEmpty()) {
            throw new IllegalArgumentException("Point list must be non-empty");
        }
        this.points = pointsArg;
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
        CurvePoint firstPoint = points.getFirst();
        if (x < firstPoint.getX()) {
            return firstPoint.getY();
        } else {
            CurvePoint lastPoint = points.getLast();
            if (x > lastPoint.getX()) {
                return lastPoint.getY();
            } else {
                throw new IllegalArgumentException("Value " + x + "is inside the range []" + firstPoint.getX()
                        + "," + lastPoint.getX() + "], use interpolation instead of extrapolation");
            }
        }
    }
}
