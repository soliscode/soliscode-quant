package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.curve.CurvePoint;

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

    private final List<? extends CurvePoint> points;

    /**
     * Constructs a linear extrapolator for a set of curve points.
     *
     * @param pointsArg the point on the curve to be extrapolated.
     * @throws NullPointerException if the {@code points} argument is null.
     * @throws IllegalArgumentException if the {@code points} argument is empty.
     */
    public LinearExtrapolator(final List<? extends CurvePoint> pointsArg) {
        Preconditions.notNull(pointsArg);
        Preconditions.notEmpty(pointsArg);
        this.points = pointsArg;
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
        if (points.size() == 1) {
            return points.getFirst().getY();
        } else if (x < points.get(0).getX()) {
            return linearExtrapolation(x, points.get(0), points.get(1));
        } else if (x > points.getLast().getX()) {
            return linearExtrapolation(x, points.get(points.size() - 2), points.getLast());
        } else {
            throw new IllegalArgumentException("Value " + x + "is inside the range []" + points.getFirst().getX()
                + "," + points.getLast().getX() + "], use interpolation instead of extrapolation");
        }
    }

    private double linearExtrapolation(final double x, final CurvePoint p0, final CurvePoint p1) {
        return p0.getY() + (x - p0.getX()) * (p1.getY() - p0.getY()) / (p1.getX() - p0.getX());
    }
}
