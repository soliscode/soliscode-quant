/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * Represent a constant rate as a rate path.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ConstantRatePath implements RatePath {

    private final FixedRate rate;
    private final InterestRateBasis basis;
    private final double tenor;

    /**
     * Fields constructor for a {@code ConstantRatePath} object.
     * @param rateArg the constant rate value.
     * @param basisArg the interest rate basis for the rate.
     * @param tenorArg the tenor of the rate.
     * @throws NullPointerException if the {@code basis} argument is null.
     * @throws IllegalArgumentException if the {@code rate} or {@code tenor} arguments are not valid double values.
     */
    public ConstantRatePath(final double rateArg, final InterestRateBasis basisArg, final double tenorArg) {
        Preconditions.notNull(basisArg, "basis");
        Preconditions.isValid(rateArg, "rate");
        Preconditions.isValid(tenorArg, "tenor");
        this.rate = new FixedRate(rateArg, basisArg);
        this.basis = basisArg;
        this.tenor = tenorArg;
    }

    /**
     * Gets the date value at a date. Since the rate is constant, this will always return the
     * same value.
     *
     * @param date the date to get the rate for. This parameter is not used.
     * @return the constant rate value.
     */
    @Override
    public Double getAtDate(final LocalDate date) {
        return rate.getAnnualRate();
    }

    /**
     * {@inheritDoc}
     * @return {@code true}.
     */
    @Override
    public boolean isConstant() {
        return true;
    }

    /**
     * {@inheritDoc}
     * This will always return the same, constant rate.
     */
    @Override
    public FixedRate getRateAtDate(final LocalDate date) {
        return rate;
    }

    /**
     * {@inheritDoc}
     * This will always return the same, constant rate.
     */
    @Override
    public FixedRate getRateAtYears(final double years) {
        return rate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public InterestRateBasis getBasis() {
        return basis;
    }

    /**
     * Returns the tenor for the rate.
     * @return the tenor for the rate.
     */
    public double getTenor() {
        return tenor;
    }
 }
