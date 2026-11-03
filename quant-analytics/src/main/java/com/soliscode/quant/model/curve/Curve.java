package com.soliscode.quant.model.curve;

import java.util.List;
import java.util.function.Function;

/**
 * Interface for curve classes. These classes provide the y-coordinate for each x-coordinate on the curve.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Curve {

    /**
     * Get the y-coordinate of a point with the specified x-coordinate.
     *
     * @param x the x-coordinate for the point.
     * @return the y-coordinate for the point.
     */
    double getY(double x);

    /**
     * Creates a builder initialized with the values from this curve instance.
     * @return An instance of the builder.
     */
    Builder builder();

    /**
     * Converts the curve to a single argument function on the x-coordinate.
     *
     * @return A function object.
     */
    default Function<Double, Double> asFunction() {
        return this::getY;
    }

    /**
     * The base class for curve builder classes.
     */
    interface Builder {
        /**
         * Add a point to the curve. The points do not need to be added in the order of the x-coordinates,
         * they will be sorted when the curve is built.
         *
         * @param xValue the x-coordinate for the point.
         * @param yValue the y-coordinate for the point.
         * @return An instance of the builder.
         */
        Builder addPoint(double xValue, double yValue);

        /**
         * Sets the coordinates of the last point added to the curve.
         *
         * @param xValue the new x-coordinate for the point.
         * @param yValue the new y-coordinate for the point.
         * @return An instance of the builder.
         */
        Builder setLastPoint(double xValue, double yValue);

        /**
         * Creates an instance of the curve based upon the values set into the builder.
         * @return An instance of the curve.
         */
        Curve build();
    }

    /**
     * Gets the points of the curve.
     * @return The points if the curve.
     */
    List<Double> getKnotXValues();
}
