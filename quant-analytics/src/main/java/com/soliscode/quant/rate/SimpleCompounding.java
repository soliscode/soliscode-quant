/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

/**
 * This class implements the "simple" compounding formula, which does <i>not</i>
 * compound the interest. It applies the annual rate linearly over the specified time period.
 */
public class SimpleCompounding implements Compounding {

    /**
     * Creates a new {@code SimpleCompounding}.
     */
    public SimpleCompounding() {
    }

    /**
     * {@inheritDoc}
     * The name that is returned will be "Simple".
     */
    @Override
    public String name() {
        return "Simple";
    }

    /**
     * Converts the compounding method as a string. The string will be the same as the return value
     * of the {@link Compounding#name} method.
     */
    @Override
    public String toString() {
        return name();
    }

    /**
     * {@inheritDoc}
     * <p>The simple compounding formula does not compound interest over time. It applies the
     * annual rate linearly over the specified time period.</p>
     * <p>The formula is:</p>
     * \( C = r t \)
     * <p>Where:</p>
     * <ul>
     * <li> C = The compounding factor </li>
     * <li> r = The annual interest rate</li>
     * <li> t = The time in years </li>
     * </ul>
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        return 1.0 + annualRate * years;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The simple compounding formula does not compound interest over time. It applies the annual rate linearly over the
     * specified time period.
     * </p>
     * <p>
     * The formula is:/p>
     * <p>
     * C = r t
     * </p>
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>C = The compounding factor</li>
     * <li>r = The annual interest rate</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.add(alg.multiply(annualRate, years), 1.0);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For simple compounding the interest accrued is exactly r&middot;t, the annual rate times the time in years,
     * rather than (1 + r&middot;t) &minus; 1, which differs from it in the last places (F-006 design section 10.1).
     * </p>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double accrualFactor(final double annualRate, final double years, final Frequency frequency) {
        return annualRate * years;
    }

    /**
     * {@inheritDoc}
     * <p>
     * For simple compounding the interest accrued is exactly r&middot;t, the annual rate times the time in years,
     * rather than (1 + r&middot;t) &minus; 1 (F-006 design section 10.1).
     * </p>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public <N> N accrualFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.multiply(annualRate, years);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For simple compounding, the discount factor formula is:
     * </p>
     * \(D=1/r t\)
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>D = The discount factor</li>
     * <li>r = The annual interest rate</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double discountFactor(final double annualRate, final double years, final Frequency frequency) {
        // This method is only defined to provide class-specific java doc
        return Compounding.super.discountFactor(annualRate, years, frequency);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For simple compounding, the discount factor formula is:
     * </p>
     * <p>
     * D = 1 / r t
     * </p>
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>D = The discount factor</li>
     * <li>r = The annual interest rate</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public <N> N discountFactor(final N annualRate, final double years, final Frequency frequency) {
        // This method is only defined to provide class-specific javadoc
        return Compounding.super.discountFactor(annualRate, years, frequency);
    }

    /**
     * {@inheritDoc}
     * <p>The discount factor is 1/(1 + r t), so its derivative is -t/(1 + r t)<sup>2</sup>.</p>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        final double factor = 1.0 + annualRate * years;
        return -years / (factor * factor);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For simple compounding, the implied rate formula is:
     * </p>
     * <p>
     * R = (C - 1)/t
     * </p>
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>R = The implied rate</li>
     * <li>C = The compounding factor</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     * @throws IllegalArgumentException If the number of years is equal to zero (0.0)
     */
    @Override
    public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        if (years == 0.0) {
            throw new IllegalArgumentException("Must provide a non-zero number of years.");
        }
        return (compoundFactor - 1.0) / years;
    }

    /**
     * {@inheritDoc}
     * The domain is 1 + r&middot;t &gt; 0 over the time t given; a shorter time keeps it positive.
     */
    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        return Double.isFinite(annualRate) && 1.0 + annualRate * Math.max(years, 0.0) > 0.0
                && Compounding.finiteDiscount(this, annualRate, years, frequency);
    }
}
