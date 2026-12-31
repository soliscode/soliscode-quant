/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

import static java.lang.Math.pow;

/// This class implements the periodic compounding formula. This formula calculates how much an
/// investment will grow over time  when interest is compounded. The more frequently interest is
/// compounded, the faster an investment will grow.
///
/// An amount invested for \\( t \\) years at an annual rate \\( r \\) compounded \\( n \\) times a year
/// grows by the factor \\( (1 + r/n)^{n t} \\): J. C. Hull, *Options, Futures, and Other Derivatives*, 10th
/// edition, Pearson, 2018, section 4.2, "Measuring Interest Rates". The derivatives with respect to the rate given
/// below follow from it by the power and chain rules. The compound and discount factors have one case outside the
/// formula: when \\( 1 + r/n \\) is negative and the time is less than one compounding period, which has no real
/// root, simple compounding is used instead ([CompoundingMethod#SIMPLE]). That case, and only that case, gives a
/// negative factor within one period, so [#impliedRate(double, double, Frequency)] uses the simple rate for a
/// negative factor within one period and the periodic rate otherwise: it is the inverse of the compound factor
/// wherever that is periodic.
///
/// Instances of `PeriodicCompounding` are immutable, so instead of instantiating a new
/// instance, the constant defined in [CompoundingMethod] should be used (see
/// [CompoundingMethod#PERIODIC]).
///
/// @author evanbergstrom
/// @since 1.0.0
public class PeriodicCompounding implements Compounding {

    /// Creates a new `PeriodicCompounding`.
    public PeriodicCompounding() {
    }



    /// {@inheritDoc}
    /// The name that is returned will be "Periodic".
    @Override
    public String name() {
        return "Periodic";
    }

    /// Converts the compounding method as a string. The string will be the same as the return value
    /// of the [Compounding#name] method.
    @Override
    public String toString() {
        return name();
    }

    /// {@inheritDoc}
    /// The formula for the compound factor is:
    ///
    /// \\[ C = \\left(1 + \\dfrac{r}{n}\\right)^{n t} \\]
    ///
    /// - \\( C \\) = The compounding factor
    /// - \\( r \\) = The annual interest rate
    /// - \\( n \\) = The number of times that interest is compounded per year
    /// - \\( t \\) = The time in years
    ///
    /// For example, to calculate the compound factor for a rate of 5% compounded semiannually over 3 years:
    /// ```java
    ///     Compounding compounding = CompoundingMethod.PERIODIC;
    ///     double rate = 0.05;
    ///     double years = 3.0;
    ///     double c = compounding.compoundFactor(rate, years, Frequency.SEMIANNUAL);
    /// ```
    /// Then, to compute the value of $100 in three years based upon the interest accrual above:
    /// ```java
    ///     double currentValue = 100.0;
    ///     double futureValue = currentValue * c;
    /// ```
    /// @throws NullPointerException if the `frequency` argument is null.
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        double periodRate = 1.0 + (annualRate / frequency.getTimesPerYear());
        double periods = years * frequency.getTimesPerYear();

        if (periodRate < 0.0 && periods > 0.0 && periods < 1.0) {
            // Avoid taking root of a negative number, use simple compounding for negative rates and small time values
            return CompoundingMethod.SIMPLE.compoundFactor(annualRate, years, frequency);
        } else {
            double cf = pow(periodRate, periods);
            return cf;
       }
    }

    /**
     * {@inheritDoc}
     *
     * The formula for the compound factor and its first two derivative are:
     *
     * \\[ C = \\left(1 + \\dfrac{r}{n}\\right)^{n t} \\]
     * \\[ C' = \\frac{dC}{d r} = t\\left(1 + \\dfrac{r}{n}\\right)^{n t - 1} \\]
     * \\[ C'' = \\frac{d^2 C}{d r^2}
     *     = \\dfrac{t\\left(n t - 1\\right)}{n}\\left(1 + \\dfrac{r}{n}\\right)^{n t - 2} \\]
     *
     * - \\( C \\) = The compounding factor
     * - \\( r \\) = The annual interest rate
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     *
     * For example, to calculate the compound factor and its first two derivatives for a rate of 5% compounded
     * semiannually over 3 years:
     * ```java
     *      Compounding compounding = CompoundingMethod.PERIODIC;
     *      DerivativeStructure rate = new DSFactory(1, 2).variable(0, 0.05);
     *      double years = 3.0;
     *      DerivativeStructure cd = compounding.compoundFactor(rate, years, Frequency.SEMIANNUAL);
     *      double c = cd.getValue();
     *      double dCdr = cd.getPartialDerivative(1);
     *      double dC2dr2 = cd.getPartialDerivative(2);
     * ```
     * @throws NullPointerException if the {@code annualRate} or {@code frequency} arguments are null.
     */

    @Override
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        Algebra<N> alg = Algebras.of(annualRate);

        N periodRate = alg.add(alg.divide(annualRate, frequency.getTimesPerYear()), 1.0);
        double periods = years * frequency.getTimesPerYear();

        if (alg.asDouble(periodRate) < 0 && periods > 0 && periods < 1.0) {
            // Avoid taking root of a negative number, use simple compounding for negative rates and small time values
            return CompoundingMethod.SIMPLE.compoundFactor(annualRate, years, frequency);
        } else {
            return alg.pow(periodRate, periods);
        }
    }

    /**
     * {@inheritDoc}
     * For periodic compounding, the discount factor formula is:
     *
     * \\[ D = \\frac{1}{(1 + \\frac{r}{n})^{n t}} \\]
     *
     * - \\( D \\) = The discount factor
     * - \\( r \\) = The annual interest rate
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     *
     * For example, to calculate the discount factor for a rate of 5% compounded semiannually over 3 years:
     * ```java
     *      Compounding compounding = CompoundingMethod.PERIODIC;
     *      double rate = 0.05;
     *      double years = 3.0;
     *      double d = compounding.discountFactor(rate, years, Frequency.SEMIANNUAL);
     * ```
     * Then, to compute the value of a $100 cashflow  thee years in the future based upon the accrual rate above:
     * ```java
     *      double futureValue = 100.0;
     *      double currentValue = futureValue * d;
     * ```
     * @throws NullPointerException if the {@code frequency} argument is null.
     */
    @Override
    public double discountFactor(final double annualRate, final double years, final Frequency frequency) {
        // This method is only defined to provide class-specific javadoc
        return Compounding.super.discountFactor(annualRate, years, frequency);
    }

    /**
     * {@inheritDoc}
     * The formula for the discount factor and its first two derivative are:
     *
     * \\[ D = \\frac{1}{(1 + \\frac{r}{n})^{n t}} \\]
     * \\[ D' = \\frac{d D}{d r} = -t\\left(1 + \\dfrac{r}{n}\\right)^{-n t - 1} \\]
     * \\[ D'' = \\frac{d^2 D}{d r^2}
     *     = \\dfrac{t\\left(n t + 1\\right)}{n}\\left(1 + \\dfrac{r}{n}\\right)^{-n t - 2} \\]
     *
     * Where:
     * - \\( D \\) = The discount factor
     * - \\( r \\) = The annual interest rate
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     *
     * For example, to calculate the discount factor and its first two derivatives for a rate of 5% compounded
     * semiannually over 3 years:
     * ```java
     *      Compounding compounding = CompoundingMethod.PERIODIC;
     *      DerivativeStructure rate = new DSFactory(1, 2).variable(0, 0.05);
     *      double years = 3.0;
     *      DerivativeStructure dd = compounding.discountFactor(rate, years, Frequency.SEMIANNUAL);
     *      double d = dd.getValue();
     *      double dDdr = dd.getPartialDerivative(1);
     *      double dD2dr2 = dd.getPartialDerivative(2);
     * ```
     * @throws NullPointerException if the {@code annualRate} or {@code frequency} arguments are null.
     */
    @Override
    public <N> N discountFactor(final N annualRate, final double years, final Frequency frequency) {
        // This method is only defined to provide class-specific javadoc
        return Compounding.super.discountFactor(annualRate, years, frequency);
    }

    /**
     * {@inheritDoc}
     * The derivative is \\( D' = -t\\left(1 + \\dfrac{r}{n}\\right)^{-n t - 1} \\), as for
     * {@link #discountFactor(Object, double, Frequency)}; where {@link #compoundFactor(double, double, Frequency)}
     * compounds simply (\\( 1 + r/n &lt; 0 \\) within one period), it is the simple factor's,
     * \\( -t/(1 + r t)^2 \\).
     */
    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        final double periodRate = 1.0 + (annualRate / frequency.getTimesPerYear());
        final double periods = years * frequency.getTimesPerYear();
        if (periodRate < 0.0 && periods > 0.0 && periods < 1.0) {
            return CompoundingMethod.SIMPLE.discountFactorDerivative(annualRate, years, frequency);
        }
        return -years * pow(periodRate, -periods - 1.0);
    }

    /**
     * {@inheritDoc}
     * The formula for the implied rate is:
     *
     * \\[ r = n\\left(C^{1/(n t)} - 1\\right) \\]
     *
     * - \\( r \\) = The implied annual interest rate
     * - \\( C \\) = The compounding factor
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     *
     * It is the inverse of {@link #compoundFactor(double, double, Frequency)} wherever that compounds periodically.
     * When the compound factor is negative and the time is less than one compounding period
     * (\\( 0 &lt; n t &lt; 1 \\)), which has no real root, the simple rate \\( (C - 1)/t \\) is returned instead:
     * within one period only {@code compoundFactor}'s simple case, where \\( 1 + r/n \\) is negative, gives such a
     * factor, so that is its inverse too. A factor \\( 0 \\le C &lt; 1 - n t \\) can come from either case; the
     * periodic rate, the one with \\( 1 + r/n \\ge 0 \\), is returned for it.
     */
    @Override
    public final double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        double periods = frequency.getTimesPerYear() * years;
        if (compoundFactor < 0.0 && periods > 0.0 && periods < 1.0) {
            // Within one period only compoundFactor's simple case gives a negative factor, which has no real root
            return CompoundingMethod.SIMPLE.impliedRate(compoundFactor, years, frequency);
        } else {
            return (pow(compoundFactor, 1.0 / periods) - 1.0) * frequency.getTimesPerYear();
        }
    }

    /// {@inheritDoc}
    /// The domain is 1 + r/n &gt; 0, whatever the time: a factor (1 + r/n)^{nt} with a negative base is not a
    /// discount, even where an even number of periods makes it positive.
    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        return Double.isFinite(annualRate) && 1.0 + annualRate / frequency.getTimesPerYear() > 0.0
                && Compounding.finiteDiscount(this, annualRate, years, frequency);
    }

    /// {@inheritDoc}
    /// It is, for this class itself. A subclass may change the factor, so it answers for itself.
    @Override
    public boolean isGeometric() {
        return getClass() == PeriodicCompounding.class;
    }
}
