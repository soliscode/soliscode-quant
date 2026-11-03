package com.soliscode.quant.rate;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

import static java.lang.Math.pow;

/// This class implements the periodic compounding formula. This formula calculates how much an
/// investment will grow over time  when interest is compounded. The more frequently interest is
/// compounded, the faster an investment will grow.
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
    /// \\[ C = 1 + \\left(\\dfrac{r}{n}\\right)^{n t} \\]
    ///
    /// - \\( C \\) = The compounding factor
    /// - \\( r \\) = The annual interest rate
    /// - \\( n \\) = The number of times that interest is compounded per year
    /// - \\( t \\) = The time in years
    ///
    /// For example, to calculate the compound factor for a rate of 5% compounded semiannually over 3 years:
    /// ```java
    ///     Compounding compounding = CompoundingMethods.PERIODIC;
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
     * \\[ C = 1 + \\left(\\dfrac{r}{n}\\right)^{n t} \\]
     * \\[ C' = \\frac{dC}{d r} = \\dfrac{n t\\cdot\\left(\\frac{r}{n}\\right)^{n t}}{r} \\]
     * \\[ C'' = \\frac{d^2 C}{d r^2}
     *     = \\dfrac{n t\\cdot\\left(n t-1\\right)\\cdot\\left(\\frac{r}{n}\\right)^{n t}}{r^2} \\]
     *
     * - \\( C \\) = The compounding factor
     * - \\( r \\) = The annual interest rate
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     *
     * For example, to calculate the compound factor ands the first two derivatives for a rate of 5% compounded
     * semiannually over 3 years:
     * ```java
     *      Compounding compounding = CompoundingMethods.PERIODIC;
     *      DerivativeStructure rate = new DerivativeStructure(1, 2, 0, 0.05)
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
     *      Compounding compounding = CompoundingMethods.PERIODIC;
     *      double rate = 0.05;
     *      double years = 3.0;
     *      double d = compounding.discountFactor(rate, years, Frequency.SEMIANNUAL);
     * ```
     * Then, to compute the value of a $100 cashflow  thee years in the future based upon the accrual rate above:
     * ```java
     *      double futureValue = 100.0;
     *      double currentValue = currentValue * c;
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
     * \\[ D' = \\frac{d D}{d r}
     *     = -\\dfrac{n t\\cdot\\left(\\frac{r}{n}\\right)^{n t}}
     *       {r\\cdot\\left(\\left(\\frac{r}{n}\\right)^{n t}+1\\right)^2} \\]
     * \\[ D' = \\frac{d^2 D}{d r^2}
     *     = \\dfrac{n t\\cdot\\left(\\frac{r}{n}\\right)^{n t}\\,
     *       \\left(\\left(n t+1\\right)\\cdot\\left(\\frac{}{n}\\right)^{n t}-n t+1\\right)}
     *       {r^2\\cdot\\left(\\left(\\frac{r}{n}\\right)^{n t}+1\\right)^3} \\]
     *
     * Where:
     * - \\( D \\) = The discount factor
     * - \\( r \\) = The annual interest rate
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     *
     * For example, to calculate the compound factor ands the first two derivatives for a rate of 5% compounded
     * semiannually over 3 years:
     * ```java
     *      Compounding compounding = CompoundingMethods.PERIODIC;
     *      DerivativeStructure rate = new DerivativeStructure(1, 2, 0, 0.05)
     *      double years = 3.0;
     *      DerivativeStructure cd = compounding.compoundFactor(rate, years, Frequency.SEMIANNUAL);
     *      double c = cd.getValue();
     *      double dCdr = cd.getPartialDerivative(1);
     *      double dC2dr2 = cd.getPartialDerivative(2);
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
     * The formula for the implied rate is:
     *
     * \\[ r = (C^{1/{n t}} - 1) t \\]
     *
     * - \\( r \\) = The implied annual interest rate
     * - \\( C \\) = The compounding factor
     * - \\( n \\) = The number of times that interest is compounded per year
     * - \\( t \\) = The time in years
     */
    @Override
    public final double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        double periods = frequency.getTimesPerYear() * years;
        double periodRate = pow(compoundFactor, 1.0 / periods) - 1.0;
        if (periodRate < 0 && periods > 0 && periods < 1.0) {
            return CompoundingMethod.SIMPLE.impliedRate(compoundFactor, years, frequency);
        } else {
            return (pow(compoundFactor, 1.0 / periods) - 1.0) * frequency.getTimesPerYear();
        }
    }
}
