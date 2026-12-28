/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.time.series.DateSeries;
import com.soliscode.quant.time.series.DoubleDateSeries;

/**
 * A time series of values for a factor sampled at discrete time points. This class does not do any interpolation of
 * the factor values. Each value is considered valid and constant until the next sampled value.
 * <p>
 * The values are held in an immutable {@link DateSeries}, so the path is as immutable as the values themselves. A
 * path of {@code double} values is better made with {@link #ofDoubles(DoubleDateSeries)}, which holds them as
 * primitives.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @param <T> the value type for the factor.
 */
public class DiscreteFactorPath<T> implements FactorPath<T> {

    private final DateSeries<T> factorSeries;

    /**
     * Constructs a factor path on a dated series of values.
     * @param factorSeriesArg the dated value series.
     * @throws NullPointerException if the {@code factorSeriesArg} argument is null.
     */
    public DiscreteFactorPath(final DateSeries<T> factorSeriesArg) {
        Preconditions.notNull(factorSeriesArg, "factorSeries");
        this.factorSeries = factorSeriesArg;
    }

    /**
     * Constructs a factor path of {@code double} values, held as primitives. Each value holds until the next.
     *
     * @param factorSeries the dated value series.
     * @return the factor path.
     * @throws NullPointerException if the {@code factorSeries} argument is null.
     */
    public static FactorPath<Double> ofDoubles(final DoubleDateSeries factorSeries) {
        Preconditions.notNull(factorSeries, "factorSeries");
        return new DoublePath(factorSeries);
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
        final int index = factorSeries.floorIndex(date);
        if (index < 0) {
            throw beforeFirst(date);
        }
        return factorSeries.valueAt(index);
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
     * Gets the series of values that the path holds.
     *
     * @return the series.
     */
    public DateSeries<T> getSeries() {
        return factorSeries;
    }

    private static IllegalArgumentException beforeFirst(final LocalDate date) {
        return new IllegalArgumentException(
            "date: " + date + " is before the first value of the path, or the path is empty");
    }

    /** A factor path of {@code double} values held as primitives, each holding until the next. */
    private static final class DoublePath implements FactorPath<Double> {

        private final DoubleDateSeries series;

        DoublePath(final DoubleDateSeries seriesArg) {
            this.series = seriesArg;
        }

        @Override
        public Double getAtDate(final LocalDate date) {
            final int index = series.floorIndex(date);
            if (index < 0) {
                throw beforeFirst(date);
            }
            return series.valueAt(index);
        }

        @Override
        public boolean isConstant() {
            return series.size() <= 1;
        }
    }
}
