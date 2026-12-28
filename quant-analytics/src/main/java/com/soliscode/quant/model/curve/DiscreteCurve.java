/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethod;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.Extrapolator;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethod;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.model.curve.interpolate.Interpolator;

/**
 * A curve with discrete points that supports interpolation and extrapolation.
 * <p>
 * The curve is immutable. Its points are held as two {@code double[]} arrays, the x-coordinates in strictly
 * ascending order, copied from the builder when the curve is built, and its interpolator and extrapolators are built
 * on them once, then. A lookup is a binary search over the x-coordinates that allocates nothing. A curve with a
 * changed point is a new curve, made by {@link #builder()} or {@link #withLastKnot(double)}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class DiscreteCurve implements Curve {

    private final double[] xValues;
    private final double[] yValues;
    private final InterpolationMethod interpolation;
    private final ExtrapolationMethod lowerExtrapolation;
    private final ExtrapolationMethod higherExtrapolation;
    private final Interpolator interpolator;
    private final Extrapolator lowerExtrapolator;
    private final Extrapolator higherExtrapolator;

    /**
     * Builds a curve on arrays that it owns: no other code holds them, and nothing changes them.
     */
    private DiscreteCurve(final double[] xValuesArg, final double[] yValuesArg,
            final InterpolationMethod interpolationArg, final ExtrapolationMethod lowerExtrapolationArg,
            final ExtrapolationMethod higherExtrapolationArg) {
        this.xValues = xValuesArg;
        this.yValues = yValuesArg;
        this.interpolation = interpolationArg;
        this.lowerExtrapolation = lowerExtrapolationArg;
        this.higherExtrapolation = higherExtrapolationArg;
        this.interpolator = interpolationArg.build(xValuesArg.clone(), yValuesArg.clone());
        this.lowerExtrapolator = lowerExtrapolationArg.build(xValuesArg.clone(), yValuesArg.clone());
        this.higherExtrapolator = higherExtrapolationArg.build(xValuesArg.clone(), yValuesArg.clone());
    }

    @Override
    public double getY(final double xValue) {
        final int index = Arrays.binarySearch(xValues, xValue);
        if (index >= 0) {
            return yValues[index];
        }
        final int higher = -index - 1;
        if (higher == 0) {
            return lowerExtrapolator.extrapolate(xValue);
        } else if (higher == xValues.length) {
            return higherExtrapolator.extrapolate(xValue);
        } else {
            return interpolator.interpolate(higher - 1, higher, xValue);
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The new curve shares nothing that can change with this one.
     */
    @Override
    public DiscreteCurve withLastKnot(final double yValue) {
        final double[] newYValues = yValues.clone();
        newYValues[newYValues.length - 1] = yValue;
        return new DiscreteCurve(xValues, newYValues, interpolation, lowerExtrapolation, higherExtrapolation);
    }

    @Override
    public double[] getKnotXValues() {
        return xValues.clone();
    }

    /**
     * Gets the y-coordinates of the curve's points, in the order of their x-coordinates.
     * @return a copy of the y-coordinates, which the caller may change without changing the curve.
     */
    public double[] getKnotYValues() {
        return yValues.clone();
    }

    @Override
    public Builder builder() {
        return new Builder(this);
    }

    /**
     * Builder class for {@code DiscreteCurve} objects. A builder is mutable and not safe for use from several
     * threads; the curve it builds is immutable.
     */
    public static class Builder implements Curve.Builder {

        private final List<Knot> points;
        private InterpolationMethod interpolation = InterpolationMethods.LINEAR;
        private ExtrapolationMethod lowerExtrapolation = ExtrapolationMethods.CONSTANT;
        private ExtrapolationMethod higherExtrapolation = ExtrapolationMethods.CONSTANT;

        /**
         * Creates a new {@code Builder}.
         */
        public Builder() {
            this.points = new ArrayList<>();
        }

        private Builder(final Builder other) {
            this.points = new ArrayList<>(other.points);
            this.interpolation = other.interpolation;
            this.lowerExtrapolation = other.lowerExtrapolation;
            this.higherExtrapolation = other.higherExtrapolation;
        }

        private Builder(final DiscreteCurve curve) {
            this.points = new ArrayList<>(curve.xValues.length);
            for (int i = 0; i < curve.xValues.length; i++) {
                points.add(new Knot(curve.xValues[i], curve.yValues[i]));
            }
            this.interpolation = curve.interpolation;
            this.lowerExtrapolation = curve.lowerExtrapolation;
            this.higherExtrapolation = curve.higherExtrapolation;
        }

        /**
         * {@inheritDoc}
         *
         * @throws IllegalArgumentException if {@code years} is not finite.
         */
        @Override
        public final Builder addPoint(final double years, final double value) {
            points.add(new Knot(requireNumber(years), value));
            return this;
        }

        /**
         * {@inheritDoc}
         *
         * @throws IllegalArgumentException if {@code years} is not finite.
         */
        @Override
        public final Builder setLastPoint(final double years, final double value) {
            if (points.isEmpty()) {
                throw new IllegalStateException("setLastPoint: no point has been added");
            }
            points.set(points.size() - 1, new Knot(requireNumber(years), value));
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder copy() {
            return new Builder(this);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder clearPoints() {
            points.clear();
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
            Preconditions.notNull(newInterpolation, "newInterpolation");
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
            Preconditions.notNull(extrapolation, "extrapolation");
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
            this.lowerExtrapolation = Objects.requireNonNull(extrapolation, "extrapolation");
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
            this.higherExtrapolation = Objects.requireNonNull(extrapolation, "extrapolation");
            return this;
        }

        /**
         * {@inheritDoc}
         * <p>
         * The points are sorted by x-coordinate in the curve; the builder keeps them in the order they were added.
         *
         * @throws IncompleteBuilderException if no point has been added.
         * @throws IllegalArgumentException if two points have the same x-coordinate (the user's decision, #33).
         */
        @Override
        public final DiscreteCurve build() {
            if (points.isEmpty()) {
                throw new IncompleteBuilderException("Must add at least one point to the curve");
            }
            final List<Knot> sorted = new ArrayList<>(points);
            sorted.sort(Comparator.comparingDouble(Knot::x));
            final double[] xValues = new double[sorted.size()];
            final double[] yValues = new double[sorted.size()];
            for (int i = 0; i < sorted.size(); i++) {
                xValues[i] = sorted.get(i).x();
                yValues[i] = sorted.get(i).y();
                if (i > 0 && !(xValues[i] > xValues[i - 1])) {
                    throw new IllegalArgumentException("points: two points at x = " + xValues[i]);
                }
            }
            return new DiscreteCurve(xValues, yValues, interpolation, lowerExtrapolation, higherExtrapolation);
        }

        private static double requireNumber(final double years) {
            if (!Double.isFinite(years)) {
                throw new IllegalArgumentException("years: the x-coordinate of a point must be finite, not " + years);
            }
            return years;
        }
    }

    /** A point added to a builder. */
    private record Knot(double x, double y) {
    }
}
