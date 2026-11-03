package com.soliscode.quant.model;

import com.soliscode.quant.collection.series.ArraySeries;
import com.soliscode.quant.core.builder.IncompleteBuilderException;
import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

import java.time.LocalDate;
import java.util.Optional;

/**
 * A time series of values for rates sampled at discrete time points. This class does not do any interpolation of
 * the rate values. Each rate is considered valid and constant until the next sampled rate.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class DiscreteRatePath implements RatePath {

    private final ArraySeries<LocalDate, Double> rateSeries;
    private final InterestRateBasis basis;
    private final LocalDate baseDate;

    /**
     * Fields constructor for {@code DiscreteRatePath} objects.
     *
     * @param rateSeries The underlying rate series.
     * @param baseDate The based date for the rate path.
     * @param basis The interest rate basis for the rate path.
     * @throws NullPointerException if the {@code rateSeries}, {@code baseDate}, or {@code basis} arguments are null.
     */
    public DiscreteRatePath(final ArraySeries<LocalDate, Double> rateSeries, final LocalDate baseDate,
                            final InterestRateBasis basis) {
        Preconditions.notNull(rateSeries, baseDate, basis);
        this.rateSeries = rateSeries;
        this.basis = basis;
        this.baseDate = baseDate;
    }

    /**
     * Gets the rate at a date.
     *
     * @param date the date to get the rate at.
     * @return the rate.
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        return rateSeries.get(date);
    }

    /**
     * Determines if the rate path represents a constant rate.
     *
     * @return {@code true} if the rate is constant, {@code false} if it is not.
     */
    @Override
    public boolean isConstant() {
        return rateSeries.size() != 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedRate getRateAtDate(final LocalDate date) {
        return new FixedRate(rateSeries.get(date), basis);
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

        private final ArraySeries<LocalDate, Double> rateSeries = new ArraySeries<>();
        private Optional<LocalDate> baseDate = Optional.empty();
        private Optional<InterestRateBasis> basis = Optional.empty();

        /**
         * Add a rate to the rate path at a given date.
         * @param date the date to add the rate for.
         * @param value the rate value to add.
         * @return An instance of the builder.
         */
        public Builder add(final LocalDate date, final Double value) {
            rateSeries.add(date, value);
            return this;
        }

        /**
         * Sets the interest rate basis for the rates in the rate path.
         *
         * @param basis the interest rate basis.
         * @return An instance of the builder.
         */
        public Builder setBasis(final InterestRateBasis basis) {
            this.basis = Optional.of(basis);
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
