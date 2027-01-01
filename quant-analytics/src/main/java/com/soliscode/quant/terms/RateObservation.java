/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;

import com.soliscode.quant.rate.BenchmarkRates;
import com.soliscode.quant.rate.InterestRateBasis;

/// How a floating coupon observes its index over a period (F-002 requirements R-10): once, or each day. A caller may
/// implement it for a way the library does not have. It should be an immutable value with an `equals` of its own, and
/// apply the coupon's limits with [IndexedRate#limited(double)] and [IndexedRate#rate(double)].
///
/// @see TermRateObservation
/// @see OvernightObservation
/// @see ResetAverageObservation
public interface RateObservation {

    /// Returns the annual rate of a period.
    ///
    /// @param index  the index's rate on each date.
    /// @param rate   the coupon's multiplier, spread and limits.
    /// @param basis  the coupon's basis, whose day count weights the days.
    /// @param period the period.
    /// @return the rate.
    /// @throws com.soliscode.quant.model.MissingFactorException if the index has no rate for a date that is observed.
    double periodRate(BenchmarkRates index, IndexedRate rate, InterestRateBasis basis, CouponPeriod period);

    /// Returns the annual rate that applies from a period's start to a settlement inside it, which the coupon
    /// multiplies by the time elapsed. By default it is the period's.
    ///
    /// @param index      the index's rate on each date.
    /// @param rate       the coupon's multiplier, spread and limits.
    /// @param basis      the coupon's basis, whose day count weights the days.
    /// @param period     the period.
    /// @param settleDate the settlement date.
    /// @return the rate.
    /// @throws com.soliscode.quant.model.MissingFactorException if the index has no rate for a date that is observed.
    default double accruedRate(final BenchmarkRates index, final IndexedRate rate, final InterestRateBasis basis,
            final CouponPeriod period, final LocalDate settleDate) {
        return periodRate(index, rate, basis, period);
    }

    /// Returns the date whose rate an observation that starts on a settlement date reads first: the current index, at
    /// which a discount margin holds the rates to come ([Quotations#discountMargin()]). By default it is the
    /// settlement date.
    ///
    /// @param settleDate the settlement date.
    /// @return the date.
    default LocalDate observedFor(final LocalDate settleDate) {
        return settleDate;
    }

    /// Returns the last date whose own rate a discount margin reads; every later one has the rate of
    /// [#observedFor(LocalDate)]. By default it is the settlement date, so that a rate fixed by then stays as it was
    /// fixed.
    ///
    /// @param settleDate the settlement date.
    /// @return the date.
    default LocalDate lastObserved(final LocalDate settleDate) {
        return settleDate;
    }

    /// Returns whether a period's rate is a part that does not depend on the spread, plus the spread, where the rate
    /// has no cap or floor. A swap's par spread is then found from a formula. By default it is not said to be, and the
    /// par spread is solved for: an observation that compounds the spread with the index must not say that it is.
    ///
    /// @return `true` if it is.
    default boolean isLinearInSpread() {
        return false;
    }
}
