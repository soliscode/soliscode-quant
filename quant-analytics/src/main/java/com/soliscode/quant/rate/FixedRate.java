/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

/// Represents a fixed rate of interest.
///
/// @author evanbergstrom
/// @since 1.0.0

public final class FixedRate extends InterestRate {

    private final double annualRate;

    ///
    /// Fields constructor for `FixedRate` objects.
    ///
    /// @param annualRateArg the annual rate of interest accrual.
    /// @param basis the interest rate basis.
    /// @throws NullPointerException if the `basis` argument is null.

    public FixedRate(final double annualRateArg, final InterestRateBasis basis) {
        super(basis);
        this.annualRate = annualRateArg;
    }

    ///
    /// Copy constructor for `FixedRate` objects.
    ///
    /// @param other the fixed rate object to copy.

    public FixedRate(final FixedRate other) {
        super(other.getBasis());
        this.annualRate = other.annualRate;
    }

    /// Computes a hash code based upon the basis and annual rate.
    ///
    /// @return the hash code.

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = prime * super.hashCode() + Double.hashCode(annualRate);
        return result;
    }

    ///
    /// The equality comparison for all instances of `FixedRate` will be based on the basis and annual rate.
    ///
    /// @return `true` if the arguments are equal to each other and `false` otherwise.

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof FixedRate other)) {
            return false;
        }
        return Double.doubleToLongBits(annualRate) == Double.doubleToLongBits(other.annualRate);
    }

    ///
    /// Gets a string representation of a `FixedRate` object.
    /// @return a string representation of the object.

    @Override
    public String toString() {
        return FixedRate.class.getSimpleName() + " [basis=" + getBasis() + ", annualRate=" + annualRate + "]";
    }

    /// Returns the annual interest accrual rate.
    /// @return the annual rate.

    public double getAnnualRate() {
        return annualRate;
    }

    /// Calculates an accrual factor for time period expressed in years.
    ///
    /// @param years the number of years of accrual.
    /// @return the accrual factor.

    public double accrualFactor(final double years) {
        return getBasis().accrualFactor(annualRate, years);
    }
}
