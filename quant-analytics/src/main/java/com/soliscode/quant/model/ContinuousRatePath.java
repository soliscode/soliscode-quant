/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.util.function.Function;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * A continuous set of rates over time.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ContinuousRatePath implements RatePath {

    private final Function<Double, Double> rates;
    private final InterestRateBasis basis;
    private final LocalDate baseDate;

    /**
     * Constructor for {@code ContinuousRatePath} objects using an underlying function.
     *
     * @param ratesArg the underlying function that represents the rates.
     * @param baseDateArg the base date for the rate path.
     * @param basisArg the interest rate basis for the rates.
     * @throws NullPointerException if the {@code rates}, {@code baseDate}, or {@code basis} arguments are null.
     */
    public ContinuousRatePath(final Curve ratesArg, final LocalDate baseDateArg, final InterestRateBasis basisArg) {
        Preconditions.notNull(ratesArg, "rates");
        Preconditions.notNull(baseDateArg, "baseDate");
        Preconditions.notNull(basisArg, "basis");
        this.rates = ratesArg.asFunction();
        this.baseDate = baseDateArg;
        this.basis = basisArg;
    }

    /**
     * Constructor for {@code ContinuousRatePath} objects using an underlying curve.
     *
     * @param ratesArg the underlying curve that represents the rates.
     * @param baseDateArg the base date for the rate path.
     * @param basisArg the interest rate basis for the rates.
     * @throws NullPointerException if the {@code rates}, {@code baseDate}, or {@code basis} arguments are null.
     */
    public ContinuousRatePath(final Function<Double, Double> ratesArg, final LocalDate baseDateArg,
            final InterestRateBasis basisArg) {
        Preconditions.notNull(ratesArg, "rates");
        Preconditions.notNull(baseDateArg, "baseDate");
        Preconditions.notNull(basisArg, "basis");
        this.rates = ratesArg;
        this.baseDate = baseDateArg;
        this.basis = basisArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        double years = basis.getDayCount().yearFraction(baseDate, date);
        return rates.apply(years);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isConstant() {
        return false;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedRate getRateAtDate(final LocalDate date) {
        double years = basis.getDayCount().yearFraction(baseDate, date);
        return new FixedRate(rates.apply(years), basis);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public FixedRate getRateAtYears(final double years) {
        return new FixedRate(rates.apply(years), basis);
    }

    /**
     * Gets the underlying rate values.
     *
     * @return the underlying rates.
     */
    public Function<Double, Double> getRates() {
        return rates;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getBasis() {
        return basis;
    }
}
