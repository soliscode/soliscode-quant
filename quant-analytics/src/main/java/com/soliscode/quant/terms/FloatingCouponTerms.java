/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.rate.InterestRateBasis;

/// A coupon each period at a rate that follows an index (F-002 requirements R-10, R-11). It reads the index's path from
/// the scenario, under the symbol of its rate, when it is asked for its amount. A
/// [com.soliscode.quant.model.ForwardRatePath] is a path of fixings and then of forwards.
///
/// A rate observed that takes the notional to nothing or beyond over the coupon, compounded or simple, or over one day
/// of a compounded overnight coupon, is refused with an `IllegalArgumentException` naming `rate` when the coupon is
/// asked for its amount or its accrued interest.
///
/// @param rate        the index, and the multiplier, the spread and the limits.
/// @param basis       the basis the interest accrues on.
/// @param observation how the index is observed over a period.
public record FloatingCouponTerms(IndexedRate rate, InterestRateBasis basis, RateObservation observation)
        implements CouponTerms {

    /// Checks the parts.
    ///
    /// @param rate        the index, and the multiplier, the spread and the limits.
    /// @param basis       the basis the interest accrues on.
    /// @param observation how the index is observed over a period.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `basis` if it compounds periodically and its frequency is no times a
    ///         year.
    public FloatingCouponTerms {
        Objects.requireNonNull(rate, "rate");
        Objects.requireNonNull(basis, "basis");
        Objects.requireNonNull(observation, "observation");
        Measured.checkFrequency("basis", basis);
    }

    @Override
    public Optional<InterestRateBasis> rateBasis() {
        return Optional.of(basis);
    }

    /// {@inheritDoc}
    /// They never change. What a leg with no maturity repeats is the last cycle's coupons as the index's path projects
    /// them: what the path says of later years is not used. An observation that counts business days reads its own
    /// calendar over the whole of that leg, to the year 2190 or later. Where the calendar ends before then, the caller
    /// gives it through [com.soliscode.quant.time.calendar.WeekendsBeyondCoverage].
    @Override
    public Optional<LocalDate> repeatsFrom() {
        return Optional.of(LocalDate.MIN);
    }

    @Override
    public InterestPayment coupon(final CouponPeriod period) {
        return new ObservedCoupon(this, period, Measured.years("basis", period.accrual(), basis.getDayCount()));
    }

    /// Returns this coupon with another spread.
    ///
    /// @param spread what is added to the index, as a decimal.
    /// @return the coupon.
    @Override
    public Optional<CouponTerms> withRate(final double spread) {
        return Optional.of(new FloatingCouponTerms(rate.withSpread(spread), basis, observation));
    }

    /// {@inheritDoc}
    /// It is for a basis of simple interest, with no cap or floor, where the observation adds the spread to the index
    /// ([RateObservation#isLinearInSpread()]).
    @Override
    public boolean isLinearInRate() {
        return Measured.isSimple(basis) && !rate.isLimited() && observation.isLinearInSpread();
    }
}
