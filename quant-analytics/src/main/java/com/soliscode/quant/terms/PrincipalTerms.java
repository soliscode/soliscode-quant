/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.List;

import com.soliscode.quant.cashflows.PrincipalPayment;

/// How a leg's notional is repaid (F-002 requirements R-03 and R-17).
///
/// A caller may implement it for a pattern the library does not have, and use it in the library's own leg. It should
/// be an immutable value with an `equals` of its own, as the library's records are.
///
/// The [CashflowGenerator] refuses payments that do not repay the notional: each must be certain, scheduled and paid
/// on the dates [PrincipalPeriods] gives for a coupon's date or the maturity, redeem no more than what is left, and
/// pay a finite amount, and nothing may be left after the last. The last may come before the maturity, and a coupon
/// after it is then on a notional of 0.
///
/// @see BulletPrincipal
/// @see ScheduledPrincipal
/// @see EqualInstalments
/// @see LevelPayments
/// @see SinkingFund
/// @see NotionalOnly
public interface PrincipalTerms {

    /// Makes the payments.
    ///
    /// @param periods the leg's notional and dates.
    /// @return the payments, in any order.
    /// @throws IllegalArgumentException if the pattern does not fit the dates, naming the part.
    List<PrincipalPayment> payments(PrincipalPeriods periods);

    /// Whether the notional is repaid; by default it is. A notional that is never paid, and only sets the interest,
    /// has no payments.
    ///
    /// @return `true` if it is.
    default boolean repaysNotional() {
        return true;
    }

    /// Whether the notional is repaid at the maturity alone, so that a leg with no maturity never repays it. By
    /// default it is not said to be, and such a leg refuses a principal that is repaid otherwise.
    ///
    /// @return `true` if it is.
    default boolean repaysOnlyAtMaturity() {
        return false;
    }

    /// Whether the repayments depend on what the coupons pay, as those of [LevelPayments] do. A swap's par rate is
    /// then solved for, and not taken from a formula, since the repayments change with the rate. By default they are
    /// said to.
    ///
    /// @return `false` if they are the same whatever the coupons are.
    default boolean dependsOnCoupons() {
        return true;
    }
}
