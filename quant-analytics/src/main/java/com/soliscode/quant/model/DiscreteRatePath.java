package com.soliscode.quant.model;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.common.collection.series.ParallelArraySeries;
import com.soliscode.common.collection.series.Series;
import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * A time series of values for rates sampled at discrete time points. This class does not do any interpolation of
 * the rate values. Each rate is considered valid and constant until the next sampled rate.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DiscreteRatePath implements RatePath {

    private final Series<LocalDate, Double> rateSeries;
    private final InterestRateBasis basis;
    private final LocalDate baseDate;

    /**
     * Fields constructor for {@code DiscreteRatePath} objects.
     *
     * @param rateSeriesArg The underlying rate series.
     * @param baseDateArg The based date for the rate path.
     * @param basisArg The interest rate basis for the rate path.
     * @throws NullPointerException if the {@code rateSeries}, {@code baseDate}, or {@code basis} arguments are null.
     * @throws IllegalArgumentException if the series is not in ascending date order (a descending view, or a
     *         series with a comparator other than the natural order).
     */
    public DiscreteRatePath(final Series<LocalDate, Double> rateSeriesArg, final LocalDate baseDateArg,
                            final InterestRateBasis basisArg) {
        Preconditions.notNull(rateSeriesArg, baseDateArg, basisArg);
        if (!DiscreteFactorPath.inDateOrder(rateSeriesArg)) {
            throw new IllegalArgumentException("rateSeriesArg: the series must be in ascending date order");
        }
        this.rateSeries = rateSeriesArg;
        this.basis = basisArg;
        this.baseDate = baseDateArg;
    }

    /**
     * Gets the rate at a date: the one sampled at the latest date on or before it.
     *
     * @param date the date to get the rate at.
     * @return the rate.
     * @throws IllegalArgumentException if the path is empty or {@code date} is before its first date.
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        final Double rate = rateSeries.valueAsOf(date);
        if (rate == null) {
            throw new IllegalArgumentException(
                "date: " + date + " is before the first rate of the path, or the path is empty");
        }
        return rate;
    }

    /**
     * Determines if the rate path represents a constant rate. Each rate holds until the next, so the path is
     * constant when it has at most one rate.
     *
     * @return {@code true} if the rate is constant, {@code false} if it is not.
     */
    @Override
    public boolean isConstant() {
        return rateSeries.size() <= 1;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException if the path is empty or {@code date} is before its first date.
     */
    @Override
    public FixedRate getRateAtDate(final LocalDate date) {
        return new FixedRate(getAtDate(date), basis);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedRate getRateAtYears(final double years) {
        LocalDate date = basis.getDayCount().addYearFraction(baseDate, years);
        return getRateAtDate(date);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getBasis() {
        return basis;
    }

    /**
     * Builder for {@link DiscreteRatePath} objects.
     */
    public static class Builder {

        private final Series<LocalDate, Double> rateSeries = new ParallelArraySeries<>();
        private Optional<LocalDate> baseDate = Optional.empty();
        private Optional<InterestRateBasis> basis = Optional.empty();

        /**
         * Creates a new {@code Builder}.
         */
        public Builder() {
        }

        /**
         * Add a rate to the rate path at a given date.
         * @param date the date to add the rate for.
         * @param value the rate value to add.
         * @return An instance of the builder.
         * @throws IllegalArgumentException if a rate was already added at {@code date}.
         */
        public Builder add(final LocalDate date, final Double value) {
            if (rateSeries.putIfAbsent(date, value) != null) {
                throw new IllegalArgumentException("date: a rate was already added at " + date);
            }
            return this;
        }

        /**
         * Sets the interest rate basis for the rates in the rate path.
         *
         * @param basisArg the interest rate basis.
         * @return An instance of the builder.
         */
        public Builder setBasis(final InterestRateBasis basisArg) {
            this.basis = Optional.of(basisArg);
            return this;
        }

        /**
         * Sets the base date for the rate path.
         *
         * @param date the base date for the rate path.
         * @return An instance of the builder.
         */
        public Builder setBaseDate(final LocalDate date) {
            this.baseDate = Optional.of(date);
            return this;
        }

        /**
         * Build a {@code DiscreteRatePath} object.
         * @return An instance of the builder.
         */
        public DiscreteRatePath build() {
            if (baseDate.isEmpty() || basis.isEmpty()) {
                throw new IncompleteBuilderException();
            }
            return new DiscreteRatePath(rateSeries, baseDate.get(), basis.get());
        }
    }
}
