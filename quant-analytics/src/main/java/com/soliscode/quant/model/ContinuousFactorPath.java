/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.util.function.Function;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * A factor path that can represent different factor value for every date.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ContinuousFactorPath implements FactorPath<Double> {

    private final Function<Double, Double> factors;
    private final LocalDate baseDate;
    private final DayCount dayCount;

    /**
     * Fields constructor for {@code ContinuousFactorPath} using an underlying function.
     *
     * @param factorsArg the underlying representation of the factors.
     * @param baseDateArg the base date for the factor path.
     * @param dayCountArg the day count convention used to convert the factor dates to time in years.
     * @throws NullPointerException if the {@code Factors}, {@code baseDate}. or {@code dayCount} arguments are null.
     */
    public ContinuousFactorPath(final Curve factorsArg, final LocalDate baseDateArg, final DayCount dayCountArg) {
        Preconditions.notNull(factorsArg, "factors");
        Preconditions.notNull(baseDateArg, "baseDate");
        Preconditions.notNull(dayCountArg, "dayCount");
        this.factors = factorsArg.asFunction();
        this.baseDate = baseDateArg;
        this.dayCount = dayCountArg;
    }

    /**
     * Fields constructor for {@code ContinuousFactorPath} using an underlying curve.
     *
     * @param factorsArg the underlying representation of the factors.
     * @param baseDateArg the base date for the factor path.
     * @param dayCountArg the day count convention used to convert the factor dates to time in years.
     * @throws NullPointerException if the {@code Factors}, {@code baseDate}. or {@code dayCount} arguments are null.
     */
    public ContinuousFactorPath(final Function<Double, Double> factorsArg, final LocalDate baseDateArg,
            final DayCount dayCountArg) {
        Preconditions.notNull(factorsArg, "factors");
        Preconditions.notNull(baseDateArg, "baseDate");
        Preconditions.notNull(dayCountArg, "dayCount");
        this.factors = factorsArg;
        this.baseDate = baseDateArg;
        this.dayCount = dayCountArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        final double years = dayCount.yearFraction(baseDate, date);
        return factors.apply(years);
    }

    /**
     * {@inheritDoc}
     * @return {@code false}.
     */
    @Override
    public boolean isConstant() {
        return false;
    }

    /**
     * Gets the underlying factor representation.
     *
     * @return the underlying factor representation.
     */
    public Function<Double, Double> getFactors() {
        return factors;
    }
}
