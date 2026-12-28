/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The base class for classes that implement the {@link RateCurve} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class AbstractRateCurve implements RateCurve {

    private final Curve rates;
    private final InterestRateBasis basis;
    private final LocalDate baseDate;

    /**
     * Fields constructor for {@code AbstractRateCurve} objects, to be called by subclass constructors.
     *
     * @param ratesArg  The curve that holds the underlying rate values.
     * @param basisArg  The interest rate bases for the rates.
     * @param baseDateArg  The base date for the curve, for computing time in years.
     * @throws NullPointerException if any of the parameters are null.
     */
    protected AbstractRateCurve(final Curve ratesArg, final InterestRateBasis basisArg, final LocalDate baseDateArg) {
        Objects.requireNonNull(ratesArg);
        Objects.requireNonNull(basisArg);
        Objects.requireNonNull(baseDateArg);

        this.rates = ratesArg;
        this.basis = basisArg;
        this.baseDate = baseDateArg;
    }

    /**
     * Get the underlying rates for the curve.
     * @return the rates for the curve.
     */
    protected Curve getRates() {
        return rates;
    }

    /**
     * Get the rate from the curve for a date.
     *
     * @param date the date to get the rate for.
     * @return the rate for the date.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    @Override
    public double getAtDate(final LocalDate date) {
        return getAtYear(basis.getDayCount().yearFraction(baseDate, date));
    }

    /**
     * Get the rate from the curve for a fractional number of years.
     *
     * @param years the number of years get the rate for.
     * @return the rate for the number of years.
     */
    @Override
    public double getAtYear(final double years) {
        return rates.getY(years);
    }

    /**
     * Gets the day count convention for the interest rate basis for the curve.
     * @return the day count convention.
     */
    @Override
    public DayCount getDayCount() {
        return basis.getDayCount();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getBasis() {
        return basis;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getBaseDate() {
        return baseDate;
    }

    /**
     * The base class for rate curve builders. This class provides the functionality to add points to the curve,
     * set the base date, and set the interest rate basis.
     *
     * @param <B> The builder type.
     * @param <C> The curve type.
     */
    public abstract static class Builder<B extends Builder<B, C>, C extends RateCurve>
            implements com.soliscode.common.core.builder.Builder<B, C> {

        private final Curve.Builder curveBuilder;
        private Optional<InterestRateBasis> basisOption = Optional.empty();
        private Optional<LocalDate> baseDateOption = Optional.empty();

        /**
         * Default constructor for {@code AbstractRateCurve.Builder}. Creates a builder
         * with no curve points and no initialized field values. This will use a {@link DiscreteCurve}
         * as the underlying curve representation, with the default interpolation and extrapolation
         * methods.
         */
        protected Builder() {
            this.curveBuilder = new DiscreteCurve.Builder();
        }

        /**
         * Custom curve constructor. Creates a builder that allows the specification of a custom curve builder for the
         * underlying curve representation. for example, the interpolation methodology of the underlying curve can be
         * set like this:
         * ```java
         *      ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder(new DiscreteCurve.Builder()
         *              .setInterpolation(InterpolationMethod.LINEAR)
         *              .setExtrapolation(ExtrapolationMethod.CONSTANT))
         *          .addPoint(1.0, 3.5)
         *          ...
         * ```
         *
         * @param curveBuilderArg the curve builder for the underlying curve representation.
         */
        protected Builder(final Curve.Builder curveBuilderArg) {
            Preconditions.notNull(curveBuilderArg, "curveBuilder");
            this.curveBuilder = curveBuilderArg;
        }

        /**
         * Copy constructor for {@code AbstractRateCurve.Builder}. The copy has a copy of the other builder's curve
         * builder, so a point added to either does not reach the other.
         *
         * @param other the builder to copy.
         */
        protected Builder(final Builder<B, C> other) {
            this.curveBuilder = other.curveBuilder.copy();
            this.basisOption = other.basisOption;
            this.baseDateOption = other.baseDateOption;
        }

        /**
         * Adds a rate point to the curve for a number of years. The points do not have to be added in order,
         * as the underlying curve builder will insure the correct order when building the curve. If they are
         * added in order, the build method will be faster, as the points will not need to be sorted.
         *
         * @param years the number of years to add the rate point for.
         * @param value the rate to use for the new rate point.
         * @return An instance of the builder.
         */
        public final B addPoint(final double years, final double value) {
            curveBuilder.addPoint(years, value);
            return self();
        }

        /**
         * Adds a rate point to the curve for a date. The points do not have to be added in order,
         * as the underlying curve builder will insure the correct order when building the curve. If they are
         * added in order, the build method will be faster, as the points will not need to be sorted.
         * <p>
         * The interest rate basis will be used to convert the date to a number of years for the point in the
         * underlying curve. For some day count conventions and base dates, multiple dates could map to the same
         * number of years (the 30th and 31st of a month under 30/360, say). The curve refuses two points at one
         * number of years when it is built.
         *
         * @param date the date to add the rate point for.
         * @param value the rate to use for the new rate point.
         * @return An instance of the builder.
         */
        public final B addPoint(final LocalDate date, final double value) {
            InterestRateBasis basis = basisOption.orElseThrow(() ->
               new IncompleteBuilderException("Must set basis before adding points by date")
            );
            LocalDate baseDate = baseDateOption.orElseThrow(() ->
                new IncompleteBuilderException("Must set base date before adding points by date")
            );
            curveBuilder.addPoint(basis.getDayCount().yearFraction(baseDate, date), value);
            return self();
        }

        /**
         * Gets the underlying curve builder.
         *
         * @return the underlying curve builder.
         */
        protected Curve.Builder getCurveBuilder() {
            return curveBuilder;
        }

        /**
         * Sets the interest rate basis for the curve into the builder.
         *
         * @param basis the interest rate basis for the curve.
         * @return An instance of the builder.
         */
        public final B setBasis(final InterestRateBasis basis) {
            this.basisOption = Optional.of(basis);
            return self();
        }

        /**
         * Gets the interest rate basis that has been set into the builder, if there is one.
         * @return the basis.
         */
        protected Optional<InterestRateBasis> getBasis() {
            return basisOption;
        }

        /**
         * Sets the base date for the curve.
         *
         * @param baseDate the base date for the curve.
         * @return An instance of the builder.
         */
        public final B setBaseDate(final LocalDate baseDate) {
            this.baseDateOption = Optional.of(baseDate);
            return self();
        }

        /**
         * Gets the base date that has been set in to the builder, if thee is one.
         * @return the baseDateOption
         */
        protected Optional<LocalDate> getBaseDate() {
            return baseDateOption;
        }
    }
}
