package com.soliscode.quant.model;

import java.time.LocalDate;
import java.util.Comparator;

import com.soliscode.common.collection.series.Series;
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

    private final Series<LocalDate, T> factorSeries;

    /**
     * Constructs a factor path on a dated series of values.
     * @param factorSeriesArg the dates value series.
     * @throws NullPointerException if the {@code factorSeriesArg} argument is null.
     * @throws IllegalArgumentException if the series is not in ascending date order (a descending view, or a
     *         series with a comparator other than the natural order).
     */
    public DiscreteFactorPath(final Series<LocalDate, T> factorSeriesArg) {
        Preconditions.notNull(factorSeriesArg);
        if (!inDateOrder(factorSeriesArg)) {
            throw new IllegalArgumentException("factorSeriesArg: the series must be in ascending date order");
        }
        this.factorSeries = factorSeriesArg;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The value is the one sampled at the latest date on or before {@code date}.
     *
     * @throws IllegalArgumentException if the path is empty or {@code date} is before its first date.
     */
    @Override
    public T getAtDate(final LocalDate date) {
        final T value = factorSeries.valueAsOf(date);
        if (value == null) {
            throw new IllegalArgumentException(
                "date: " + date + " is before the first value of the path, or the path is empty");
        }
        return value;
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

    /**
     * Whether a series is in ascending date order: its comparator is {@code null} (the natural order) or the natural
     * order. A descending view, or a series in another order, gives a wrong as-of lookup, so the paths refuse it.
     */
    static boolean inDateOrder(final Series<LocalDate, ?> series) {
        return series.comparator() == null || Comparator.naturalOrder().equals(series.comparator());
    }
}
