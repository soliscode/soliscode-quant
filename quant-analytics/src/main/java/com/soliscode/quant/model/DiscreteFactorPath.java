package com.soliscode.quant.model;

import java.time.LocalDate;

import com.soliscode.common.collection.series.ArraySeries;
import com.soliscode.common.core.util.Preconditions;

/**
 * A time series of values for a factor sampled at discrete time points. This class does not do any interpolation of
 * the factor values. Each value is considered valid and constant until the next sampled value.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @param <T> the value type for the factor.
 */
public class DiscreteFactorPath<T> implements FactorPath<T> {

    private final ArraySeries<LocalDate, T> factorSeries;

    /**
     * Constructs a factor path on a dated series of values.
     * @param factorSeriesArg the dates value series.
     * @throws NullPointerException if the {@code factorSeriesArg} argument is null.
     */
    public DiscreteFactorPath(final ArraySeries<LocalDate, T> factorSeriesArg) {
        Preconditions.notNull(factorSeriesArg);
        this.factorSeries = factorSeriesArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public T getAtDate(final LocalDate date) {
        return factorSeries.get(date);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Each value holds until the next, so the path is constant when it has at most one value.
     */
    @Override
    public boolean isConstant() {
        return factorSeries.size() <= 1;
    }
}
