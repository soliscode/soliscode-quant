/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

/// The interface for classes that implement formulae that calculate the interest earned on an investment over
/// time. The formula shows how much an investment will grow over time when interest is compounded.
///
/// In addition, these classes can be used to calculate the discount factor, the inverse of the compounding factor. The
/// discount factor is a factor that calculates the present worth of future cash flows. It is used to calculate the
/// present value of future cash flows by adjusting them for the time value of money.
///
/// ## Using Other Numeric Types
/// Each method has a version that operates on `double` arguments and a second version that takes the rate as a
/// `Double` or as a Hipparchus `DerivativeStructure`, which carries the result's derivatives with respect to the
/// rate. Another numeric type is refused with `UnsupportedOperationException`.
///
/// An implementation of this interface implements the generic `compoundFactor` for a `DerivativeStructure`, which the
/// pricing engine's durations and convexities pass, with Hipparchus's own arithmetic or by delegating to one of the
/// library's compoundings ([CompoundingMethod]).
///
/// @author evanbergstrom
/// @since 1.0.0

public interface Compounding {

    /**
     * Provides the name of the compounding method.
     *
     * @return The name of the compounding method.
     */
    String name();

    /// Returns a factor that can be used to find the future value (*i.e* the sum of the principal amount and the
    /// interest accumulated at a future time).
    ///
    /// @param annualRate The annual interest rate at which interest is accruing.
    /// @param years      The number of years the interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return The future value (*i.e.* The amount of money accumulated, including interest)

    double compoundFactor(double annualRate, double years, Frequency frequency);

    /// Returns a factor that can be used to find the future value (*i.e.* the sum of the principal amount and the
    /// interest accumulated at a future time). This version of the function accepts the rate as a `Double` or a
    /// `DerivativeStructure` (the interface's description says more).
    ///
    /// @param <N>        The numeric type  for the annual rate and the result.
    /// @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
    ///                   determine the order of the return value.
    /// @param years      The number of years the interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return The future value and the first n derivatives with respect to the annual rate.

    <N> N compoundFactor(N annualRate, double years, Frequency frequency);


    /// Returns a factor that can be used to find the interest that has accumulated at a future time).
    ///
    /// @param annualRate The annual interest rate at which interest is accruing.
    /// @param years      The number of years the interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return The interest that has accrued.

    default double accrualFactor(final double annualRate, final double years, final Frequency frequency) {
        return compoundFactor(annualRate, years, frequency) - 1.0;
    }

    /// Returns a factor that can be used to find the interest that has accumulated at a future time. This version of
    /// the function accepts the rate as a `Double` or a `DerivativeStructure` (the interface's description says more).
    ///
    /// @param <N>        The numeric type  for the annual rate and the result.
    /// @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
    ///                   determine the order of the return value.
    /// @param years      The number of years the interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return The accrual value and the first n derivatives with respect to the annual rate.

    default <N> N accrualFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.subtract(compoundFactor(annualRate, years, frequency), 1.0);
    }

    /// Returns a factor that can be used to calculates the present worth of future cash flows. This is the current
    /// principal amount that would be need to accrue interest such that the sum of the principal and interest would
    /// equal the future amount. It is the inverse of the compounding factor.
    ///
    /// @param annualRate The annual interest rate at which interest is accruing.
    /// @param years      The number of years in the future that interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return The present value (*i.e.* The current value of the future amount).

    default double discountFactor(final double annualRate, final double years, final Frequency frequency) {
        return 1.0 / compoundFactor(annualRate, years, frequency);
    }

    /// Returns a factor that can be used to calculates the present value of future cashflows. This is the current
    /// principal amount that would be need to accrue interest such that the sum of the principal and interest would
    /// equal the future amount. It is the inverse of the compounding factor. This version of the function accepts the
    /// rate as a `Double` or a `DerivativeStructure` (the interface's description says more).
    ///
    /// @param <N>        The numeric type for the annual rate and the result.
    /// @param annualRate The annual interest rate at which interest is accruing. The order of this parameter will
    ///                   determine the order of the return value.
    /// @param years      The number of years in the future that interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return The present value and the first n derivatives with respect to the annual rate.

    default <N> N discountFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.reciprocal(compoundFactor(annualRate, years, frequency));
    }

    /// Returns the derivative of the discount factor with respect to the annual rate, dD/dr, in closed form: the
    /// derivative the solvers' [com.soliscode.quant.math.solver.SolverMethod#NEWTON_BISECTION] takes on primitives
    /// (F-001 design section 12.3). Every compounding of this package overrides it with its closed form. The default
    /// throws `UnsupportedOperationException`, so a compounding of a caller's own that does not override it is
    /// solved without it.
    ///
    /// @param annualRate The annual interest rate.
    /// @param years      The number of years in the future that interest accrues over.
    /// @param frequency  The frequency at which the interest is compounded. Only used for periodic compounding
    ///                   formulae.
    /// @return dD/dr at the rate, over the time.
    /// @throws UnsupportedOperationException if the compounding has no closed form, as by default.
    default double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        throw new UnsupportedOperationException(name() + " compounding gives no closed-form derivative of its "
                + "discount factor");
    }

    /// Returns the rate that would be needed over the specified period and frequency to arrive at a compounding factor.
    /// It is used to figure out the rate implied by a current valuation of future cashflows. It is the reflexive form
    /// of the compounding formula.
    ///
    /// @param compoundFactor The compounding factor to calculate the rate for.
    /// @param years          The number of years between the current and future cashflow.
    /// @param frequency      The frequency at which the interest is compounded. Only used for periodic compounding
    ///                       formulae.
    /// @return The rate that is implied by the compounding factor.

    double impliedRate(double compoundFactor, double years, Frequency frequency);

    /// Whether a rate is in this compounding's domain over a time: whether every discount factor at the rate, over
    /// any time from zero up to `years`, is finite and positive. The rate lattice's calibration keeps to this domain,
    /// and the OAS refuses a spread that leaves it (F-007 design sections 3 and 5). The default tests the rate and
    /// the factor over `years`; the library's compoundings override it with their domains.
    ///
    /// @param annualRate The annual rate.
    /// @param years      The longest time the rate applies over, in years.
    /// @param frequency  The frequency at which the interest is compounded.
    /// @return `true` if every discount factor at the rate up to `years` is finite and positive.
    default boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        final double df = discountFactor(annualRate, years, frequency);
        return Double.isFinite(annualRate) && Double.isFinite(df) && df > 0.0;
    }

    /// Whether the discount factor over a length of time depends on that length alone, wherever the time starts:
    /// whether the factor over s + t is the product of those over s and t. The payments of a perpetual bond then add
    /// up to a geometric series, and without it their sum may have no finite value, as at simple interest (F-002
    /// design section 6). By default it is `false`, so a compounding of a caller's own says so before a perpetual bond
    /// may have a yield on it.
    ///
    /// @return `true` if it does.
    default boolean isGeometric() {
        return false;
    }

    /// Whether a compounding's discount factor at a rate over a time is finite, the rate finite. Each library
    /// compounding's [#allowsRate] tests it beside its domain, so that a rate in the domain whose factor overflows
    /// over the time is refused too. A factor that underflows to 0 is allowed: it is right to the precision of a
    /// double, the value it discounts being negligible, and the domain itself keeps the factor from being negative.
    ///
    /// @param compounding the compounding.
    /// @param annualRate  the annual rate.
    /// @param years       the time, in years.
    /// @param frequency   the frequency at which the interest is compounded.
    /// @return `true` if the rate is finite and the discount factor over the time is finite.
    static boolean finiteDiscount(final Compounding compounding, final double annualRate, final double years,
            final Frequency frequency) {
        return Double.isFinite(annualRate)
                && Double.isFinite(compounding.discountFactor(annualRate, years, frequency));
    }
}
