/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.rate.InterestRateBasis;

/// What a leg pays as interest (F-002 requirements R-03 and R-08 to R-13): it makes the coupon of each period.
///
/// A caller may implement it for a coupon the library does not have, and use it in the library's own leg. It should be
/// an immutable value with an `equals` of its own, as the library's records are, since the terms that hold it are
/// compared by value.
///
/// @see FixedCouponTerms
/// @see InterestAtMaturityTerms
/// @see NoCoupon
public interface CouponTerms {

    /// Makes the coupon of a period. It accrues over [CouponPeriod#accrual()], is scheduled on the end of it, is paid
    /// on [CouponPeriod#paymentDate()], and goes ex-coupon on [CouponPeriod#exCouponDate()]; the generator refuses one
    /// that does not, except that a coupon at the start of the leg may accrue from an earlier date, as a full first
    /// coupon does. Its amount may depend on the scenario it is later asked with; one that is certain must be finite.
    /// The generator checks it on the leg's notional. The coupon must also give a finite amount on any other from 0 to
    /// that, since repayments and a partial call change what is outstanding.
    ///
    /// @param period the period.
    /// @return the coupon.
    /// @throws IllegalArgumentException if there is no coupon for the period, naming the part of the terms that does
    ///         not fit it.
    InterestPayment coupon(CouponPeriod period);

    /// Returns which periods the coupon is paid for; by default each period of the schedule.
    ///
    /// @return the timing.
    default CouponTiming timing() {
        return CouponTiming.PERIODIC;
    }

    /// Returns the basis of the coupon's rate, whose day count and frequency the bond's yield follows where the
    /// market's convention says so. By default there is none, and the yield takes the market's default coupon basis.
    ///
    /// @return the basis, or empty for a coupon with none.
    default Optional<InterestRateBasis> rateBasis() {
        return Optional.empty();
    }

    /// Returns the date from which the coupon's terms no longer change, which a leg with no maturity needs of its last
    /// segment: the last cycle of its payments is then repeated without end (F-002 design section 6). By default the
    /// coupon does not say, and such a leg refuses it.
    ///
    /// @return the date, `LocalDate.MIN` for terms that never change, or empty where the coupon does not repeat or does
    ///         not say.
    default Optional<LocalDate> repeatsFrom() {
        return Optional.empty();
    }

    /// Checks that the coupon can be paid on a schedule, whatever dates it has; by default it can. A
    /// [CouponSegment] calls it when it is built.
    ///
    /// @param schedule the schedule.
    /// @throws IllegalArgumentException if it cannot, naming the part of the terms.
    default void checkSchedule(final ScheduleTerms schedule) {
    }

    /// Returns the same coupon at another rate, for a swap's par rate (F-002 design section 8.2): a fixed coupon at one
    /// rate for every period, in place of any steps, or a floating one with another spread. By default the coupon has
    /// no rate that can be changed.
    ///
    /// @param rate the annual rate, or the spread, as a decimal.
    /// @return the coupon, or empty if it has no such rate.
    default Optional<CouponTerms> withRate(final double rate) {
        return Optional.empty();
    }

    /// Returns whether what the coupon pays is linear in the rate of [#withRate(double)]. By default it is not said to
    /// be, and a par rate is then solved for.
    ///
    /// @return `true` if it is.
    default boolean isLinearInRate() {
        return false;
    }
}
