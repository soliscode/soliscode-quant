/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

import static java.lang.Math.log;

/// This class implements the continuous compounding formula. Continuous compounding is a
/// method of calculating interest where interest is calculated and reinvested into an
/// account’s balance over an infinite number of periods. In practice, this is not possible,
/// but it can be used as a benchmark for comparing different investment options.
///
/// @author evanbergstrom
/// @since 1.0.0

public class ContinuousCompounding implements Compounding {

    /// Creates an instance of the continuous compounding formula.
    public ContinuousCompounding() {
    }

    ///
    /// {@inheritDoc}
    /// The name that is returned will be "Continuous".

    @Override
    public String name() {
        return "Continuous";
    }

    /// Converts the compounding method as a string. The string will be the same as the return value
    /// of the [Compounding#name] method.
    @Override
    public String toString() {
        return name();
    }

    /**
     * {@inheritDoc}
     * <p> The continuous compounding formula computes interest over and infinite number of periods. </p>
     * <p> The formula is: </p>
     * <p> C = e^(r t) </p>
     * <p> Where: </p>
     * <ul>
     * <li> C = The compounding factor </li>
     * <li> e = Euler's number (2.71828...) </li>
     * <li> r = The annual interest rate </li>
     * <li> t = The time in years </li>
     * </ul>
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        return Math.exp(annualRate * years);
    }

    /**
     * {@inheritDoc}
     * <p>
     * The continuous compounding formula computes interest over and infinite number of periods.
     * </p>
     * <p>
     * The formula is:
     * </p>
     * <p>
     * C = e^(r t)
     * </p>
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>C = The compounding factor</li>
     * <li>e = Euler's number (2.71828...)</li>
     * <li>r = The annual interest rate</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.exp(alg.multiply(annualRate, years));
    }

    /**
     * {@inheritDoc}
     * <p>
     * For continuous compounding, the discount factor formula is:
     * </p>
     * <p>
     * D = 1 / e^(r t)
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>D = The discount factor</li>
     * <li>e = Euler's number (2.71828...)</li>
     * <li>r = The annual interest rate</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double discountFactor(final double annualRate, final double years, final Frequency frequency) {
        // This method is only defined to provide class-specific javadoc
        return Compounding.super.discountFactor(annualRate, years, frequency);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For continuous compounding, the discount factor formula is:
     * </p>
     * <p>
     * D = 1 / e^(r t)
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>D = The discount factor</li>
     * <li>e = Euler's number (2.71828...)</li>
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
     * <p>
     * For continuous compounding, D = e^(-r t), so dD/dr = -t e^(-r t).
     * </p>
     *
     * @param frequency The frequency parameter is not used.
     */
    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        return -years * Math.exp(-annualRate * years);
    }

    /**
     * {@inheritDoc}
     * <p>
     * For continuous compounding, the implied rate formula is:
     * </p>
     * <p>
     * R = log(C) / t
     * <p>
     * Where:
     * </p>
     * <ul>
     * <li>R = The implied rate</li>
     * <li>C = The compound factor</li>
     * <li>r = The annual interest rate</li>
     * <li>t = The time in years</li>
     * </ul>
     *
     * @param frequency The frequency parameter is not used.
     * @throws IllegalArgumentException If the number of years is equal to zero (0.0)
     */
    @Override
    public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        return log(compoundFactor) / years;
    }

    /**
     * {@inheritDoc}
     * Every finite rate is in the domain whose discount factor over the time does not overflow; a factor that
     * underflows to 0 is allowed.
     */
    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        return Compounding.finiteDiscount(this, annualRate, years, frequency);
    }

    /// {@inheritDoc}
    /// It is, for this class itself. A subclass may change the factor, so it answers for itself.
    @Override
    public boolean isGeometric() {
        return getClass() == ContinuousCompounding.class;
    }
}
