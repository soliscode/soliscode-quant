/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/// All the interest of a fixed rate in one payment at the end (F-002 requirements R-09), simple or compounded as the
/// basis says. The schedule's period is not used, and may be `Period.ZERO`.
///
/// @param rate  the annual rate, as a decimal: 0.05 is 5%.
/// @param basis the basis the interest accrues on.
public record InterestAtMaturityTerms(double rate, InterestRateBasis basis) implements CouponTerms {

    /// Checks the parts.
    ///
    /// @param rate  the annual rate.
    /// @param basis the basis the interest accrues on.
    /// @throws NullPointerException if `basis` is `null`.
    /// @throws IllegalArgumentException naming `rate` if it is not finite, or `basis` if it compounds periodically and
    ///         its frequency is no times a year.
    public InterestAtMaturityTerms {
        Objects.requireNonNull(basis, "basis");
        if (!Double.isFinite(rate)) {
            throw new IllegalArgumentException("rate must be finite: " + rate);
        }
        Measured.checkFrequency("basis", basis);
    }

    @Override
    public CouponTiming timing() {
        return CouponTiming.AT_MATURITY;
    }

    @Override
    public Optional<InterestRateBasis> rateBasis() {
        return Optional.of(basis);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `basis` if its day count cannot measure the period, or `rate` if it is
    ///         so far below zero that, simple or compounded, it leaves nothing of the notional within the period.
    @Override
    public InterestPayment coupon(final CouponPeriod period) {
        Measured.checkCompounds("rate", rate, basis, period.accrual());
        return Measured.by("basis", period.accrual(), () -> new FixedCoupon(new FixedRate(rate, basis),
                period.accrual(), period.exCouponDate(), FixedCoupon.AmountRule.COMPOUNDED));
    }

    @Override
    public Optional<CouponTerms> withRate(final double newRate) {
        return Optional.of(new InterestAtMaturityTerms(newRate, basis));
    }

    /// {@inheritDoc}
    /// It is for a basis of simple interest.
    @Override
    public boolean isLinearInRate() {
        return Measured.isSimple(basis);
    }
}
