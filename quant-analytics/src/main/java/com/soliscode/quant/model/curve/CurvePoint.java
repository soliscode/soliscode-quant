package com.soliscode.quant.model.curve;

/**
 * Represents a point on a curve.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface CurvePoint {

    /**
     * Gets the x-coordinate for the point.
     * @return the x-coordinate.
     */
    double getX();

    /**
     * Gets the y-coordinate for the point.
     * @return the y-coordinate.
     */
    double getY();

    /**
     * Creates a curve points based upon the x and y coordinates.
     * @param x the x-coordinate for the point.
     * @param y the y-coordinate for the point.
     * @return the curve point.
     */
    static CurvePoint of(final double x, final double y) {
        return new CurvePoint() {
            @Override
            public double getX() {
                return x;
            }

            @Override
            public double getY() {
                return y;
            }
        };
    }
}
