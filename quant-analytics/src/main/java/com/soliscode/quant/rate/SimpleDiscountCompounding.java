/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.rate;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

/// Simple discount: a rate d is applied linearly to the amount at the end of the period, so the discount factor is
/// 1 &minus; d&middot;t and the compound factor its inverse, 1 / (1 &minus; d&middot;t) (F-006 design section 3.6). The
/// frequency plays no part.
///
/// Sources:
/// - 31 CFR Part 356, Appendix B, Section VI.A, the Treasury bill purchase price from the discount rate:
///   "P = 100 (1 &minus; dr / 360)", r the days remaining to maturity; and VI.C, the discount rate from the price,
///   "d = \[(100 &minus; P)/100 &times; 360/r\]". With t = r/360 (Actual/360) these are the discount factor and the
///   implied rate.
/// - MSRB Rule G-33(c)(i)(A), discounted securities: P = \[RV\] &minus; \[DR &middot; RV &middot; DSM/B\], DSM
///   "the number of days from the settlement date of the transaction to the maturity date" and B "the number of days
///   in the year", both by G-33(e).
///
/// Instances have no state; use [CompoundingMethod#SIMPLE_DISCOUNT].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class SimpleDiscountCompounding implements Compounding {

    /// Creates the compounding. [CompoundingMethod#SIMPLE_DISCOUNT] is the shared instance.
    public SimpleDiscountCompounding() {
    }

    /// {@inheritDoc}
    /// The name is "Simple discount".
    @Override
    public String name() {
        return "Simple discount";
    }

    /// The name.
    ///
    /// @return the name
    @Override
    public String toString() {
        return name();
    }

    /// Instances have no state, so all are equal.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is a `SimpleDiscountCompounding`
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof SimpleDiscountCompounding;
    }

    /// The hash code of the class.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return SimpleDiscountCompounding.class.hashCode();
    }

    /// {@inheritDoc}
    /// The factor is 1 / (1 &minus; d&middot;t); the frequency is not used.
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        return 1.0 / discountFactor(annualRate, years, frequency);
    }

    /// {@inheritDoc}
    /// The factor is 1 / (1 &minus; d&middot;t); the frequency is not used.
    @Override
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.reciprocal(discountFactor(annualRate, years, frequency));
    }

    /// {@inheritDoc}
    /// The factor is 1 &minus; d&middot;t; the frequency is not used.
    @Override
    public double discountFactor(final double annualRate, final double years, final Frequency frequency) {
        return 1.0 - annualRate * years;
    }

    /// {@inheritDoc}
    /// The factor is 1 &minus; d&middot;t; the frequency is not used.
    @Override
    public <N> N discountFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.subtract(1.0, alg.multiply(annualRate, years));
    }

    /// {@inheritDoc}
    /// The discount factor is 1 &minus; d&middot;t, so its derivative is &minus;t; the frequency is not used.
    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        return -years;
    }

    /// {@inheritDoc}
    /// The rate is d = (1 &minus; 1/C)/t, VI.C's "\[(100 &minus; P)/100 &times; 360/r\]" with C = 100/P; the
    /// frequency is not used.
    ///
    /// @throws IllegalArgumentException if `years` is zero
    @Override
    public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        if (years == 0.0) {
            throw new IllegalArgumentException("years must not be zero");
        }
        return (1.0 - 1.0 / compoundFactor) / years;
    }

    /// {@inheritDoc}
    /// The domain is 1 &minus; d&middot;t &gt; 0 over the time t given; a shorter time keeps it positive.
    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        return Double.isFinite(annualRate) && 1.0 - annualRate * Math.max(years, 0.0) > 0.0
                && Compounding.finiteDiscount(this, annualRate, years, frequency);
    }
}
