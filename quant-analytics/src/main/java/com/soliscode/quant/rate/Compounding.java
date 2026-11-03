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
/// Each method has a version that operates on `double` arguments and a second version that takes any numeric type
/// supported by the [Algebra] classes.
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
    /// interest accumulated at a future time). This version of the function accepts the rate as any numeric type
    /// supported by the [Algebra] class.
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
    /// the function accepts the rate as any numeric type supported by the [Algebra] class.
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
    /// rate as any numeric type supported by the [Algebra] class.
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
}
