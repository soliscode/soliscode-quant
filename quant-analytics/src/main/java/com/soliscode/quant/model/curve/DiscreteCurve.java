package com.soliscode.quant.model.curve;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethod;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.Extrapolator;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethod;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.model.curve.interpolate.Interpolator;

/**
 * A curve with discrete points that supports interpolation and extrapolation.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DiscreteCurve implements Curve {

    private final Interpolator interpolator;
    private final Extrapolator higherExtrapolator;
    private final Extrapolator lowerExtrapolator;
    private final List<Point> points;

    /**
     * Fields constructor for {@code DiscreteCurve} objects.
     * @param pointsArg The curve points.
     * @param interpolatorArg The interpolator to use for values between the discrete points.
     * @param lowerExtrapolatorArg The extrapolator to use for values below the lowest discrete point.
     * @param higherExtrapolatorArg The extrapolator to use for values above the highest discrete point.
     * @throws NullPointerException if any of the arguments are null.
     */
    public DiscreteCurve(final List<Point> pointsArg, final Interpolator interpolatorArg,
            final Extrapolator lowerExtrapolatorArg, final Extrapolator higherExtrapolatorArg) {
        Preconditions.notNull(pointsArg, interpolatorArg, lowerExtrapolatorArg, higherExtrapolatorArg);
        this.points = pointsArg;
        this.interpolator = interpolatorArg;
        this.lowerExtrapolator = lowerExtrapolatorArg;
        this.higherExtrapolator = higherExtrapolatorArg;
    }

    /**
     * Constructor for a {@code DiscreteCurve} with no points.
     * @param interpolatorArg The interpolator to use for values between the discrete points.
     * @param lowerExtrapolatorArg The extrapolator to use for values below the lowest discrete point.
     * @param higherExtrapolatorArg The extrapolator to use for values above the highest discrete point.
     * @throws NullPointerException if any of the arguments are null.
     */
    public DiscreteCurve(final Interpolator interpolatorArg, final Extrapolator lowerExtrapolatorArg,
            final Extrapolator higherExtrapolatorArg) {
        this(new ArrayList<>(), interpolatorArg, lowerExtrapolatorArg, higherExtrapolatorArg);
    }

    @Override
    public final double getY(final double xValue) {
        int index = Collections.binarySearch(points, new Point(xValue, 0));
        if (index >= 0) {
            return points.get(index).getY();
        } else {
            int i = -index - 1;
            if (i > 0 && i <= points.size() - 1) {
                // Interpolate
                double interpolatedValue = interpolator.interpolate(i - 1, i, xValue);
                return interpolatedValue;
            } else if (i == 0) {
                return lowerExtrapolator.extrapolate(xValue);
            } else {
                return higherExtrapolator.extrapolate(xValue);
            }
        }
    }

    /**
     * Adds a point to the curve.
     *
     * @param x the x-coordinate for the point.
     * @param y the y-coordinate for the point.
     */
    public void addPoint(final double x, final double y) {
        if (x >= points.getLast().getX()) {
            points.add(new Point(x, y));
        } else {
            Point newPoint = new Point(x, y);
            int index = Collections.binarySearch(points, newPoint);
            points.add(index, newPoint);
        }
    }

    /**
     * Sets a new value for a point.
     *
     * @param i The index of the point to be set.
     * @param x the new x-coordinate for the point.
     * @param y the new y-coordinate for the point.
     */
    public void setPoint(final int i, final double x, final double y) {
        points.set(i, new Point(x, y));
    }

    /**
     * A point in a discrete curve.
     */
    public static final class Point implements CurvePoint, Comparable<Point> {

        private final double xValue;
        private final double yValue;

        /**
         * Constructor for {@code DiscreteCurve.Point} objects.
         *
         * @param xValueArg the x-coordinate.
         * @param yValueArg the y-coordinate.
         */
        public Point(final double xValueArg, final double yValueArg) {
            this.xValue = xValueArg;
            this.yValue = yValueArg;
        }

        @Override
        public double getX() {
            return xValue;
        }

        @Override
        public double getY() {
            return yValue;
        }

        @Override
        public int compareTo(final Point other) {
            return Double.compare(xValue, other.xValue);
        }
    }

    @Override
    public final List<Double> getKnotXValues() {
        return points.stream().map(Point::getX).toList();
    }

    /**
     * Builder class for {@code DiscreteCurve} objects.
     */
    public static class Builder implements Curve.Builder {

        private final List<Point> points = new ArrayList<>();
        private InterpolationMethod interpolation = InterpolationMethods.LINEAR;
        private ExtrapolationMethod lowerExtrapolation = ExtrapolationMethods.CONSTANT;
        private ExtrapolationMethod higherExtrapolation = ExtrapolationMethods.CONSTANT;

        /**
         * Creates a new {@code Builder}.
         */
        public Builder() {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder addPoint(final double years, final double value) {
            points.add(new Point(years, value));
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder setLastPoint(final double years, final double value) {
            points.set(points.size() - 1, new Point(years, value));
            return this;
        }

        /**
         * Sets the interpolation method in to the builder. Potential interpolation methods can be found in the
         * utility class {@link InterpolationMethods}.
         *
         * @param newInterpolation the interpolation method.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code newInterpolation} argument is null.
         */
        public final Builder setInterpolation(final InterpolationMethod newInterpolation) {
            Preconditions.notNull(newInterpolation);
            this.interpolation = newInterpolation;
            return this;
        }

        /**
         * Sets the interpolation method for both lower and higher values into to the builder. Potential interpolation
         * methods can be found in the utility class {@link ExtrapolationMethods}.
         * @param extrapolation the extrapolation method.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code extrapolation} argument is null.
         */
        public final Builder setExtrapolation(final ExtrapolationMethod extrapolation) {
            Preconditions.notNull(extrapolation);
            this.lowerExtrapolation = extrapolation;
            this.higherExtrapolation = extrapolation;
            return this;
        }

        /**
         * Sets the interpolation method for lower values into to the builder. Potential interpolation
         * methods can be found in the utility class {@link ExtrapolationMethods}.
         * @param extrapolation the extrapolation method.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code extrapolation} argument is null.
         */
        public final Builder setLowerExtrapolation(final ExtrapolationMethod extrapolation) {
            this.lowerExtrapolation = extrapolation;
            return this;
        }

        /**
         * Sets the interpolation method for higher values into to the builder. Potential interpolation
         * methods can be found in the utility class {@link InterpolationMethods}.
         * @param extrapolation the extrapolation method.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code extrapolation} argument is null.
         */
        public final Builder setHigherExtrapolation(final ExtrapolationMethod extrapolation) {
            this.higherExtrapolation = extrapolation;
            return this;
        }

        @Override
        public final Curve build() {
            Collections.sort(points);
            Interpolator interpolator = interpolation.build(points);
            Extrapolator lowExtrapolator = lowerExtrapolation.build(points);
            Extrapolator highExtrapolator = higherExtrapolation.build(points);
            return new DiscreteCurve(points, interpolator, lowExtrapolator, highExtrapolator);
        }
    }

    @Override
    public final Curve.Builder builder() {
        return new Builder();
    }
}
