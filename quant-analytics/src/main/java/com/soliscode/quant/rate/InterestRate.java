/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.util.Objects;

import com.soliscode.common.core.util.Preconditions;

/// Base class for classes that represent interest or accrual rates. They will include the information
/// necessary for determining the rate, as well as the interest rate basis for computing the interest
/// payments or accrual.
///
/// The class is sealed: a rate is a [FixedRate] or a [FloatingRate], each final.
///
/// @author evanbergstrom
/// @since 1.0.0

public abstract sealed class InterestRate permits FixedRate, FloatingRate {

    private final InterestRateBasis basis;

    /// Fields constructor for `InterestRate`. This should be called by subclasses.
    /// @param basisArg the rate basis for the rate.
    /// @throws NullPointerException if the `basis` argument is null.

    protected InterestRate(final InterestRateBasis basisArg) {
        Preconditions.notNull(basisArg, "basis");
        this.basis = basisArg;
    }

    /// Copy constructor for `InterestRate`. This should be called by subclasses.
    ///
    /// @param other the interest rate to copy.

    protected InterestRate(final InterestRate other) {
        this.basis = other.basis;
    }

    /// Computes a hash code based upon the basis. This is used by subclasses to help calculate
    /// the hash code.
    /// @return the hash code.

    @Override
    public int hashCode() {
        return Objects.hashCode(basis);
    }

    /// The equality comparison for all instances of `InterestRate` will be based on the basis.
    /// This is used by subclasses to help test for equality.
    ///
    /// @return `true` if the arguments are equal to each other and `false` otherwise.

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof InterestRate other)) {
            return false;
        }
        return Objects.equals(basis, other.basis);
    }

    /// Gets the interest rate basis used to compute the interest accrual.
    ///
    /// @return The interest rate basis.
    public InterestRateBasis getBasis() {
        return basis;
    }
}
