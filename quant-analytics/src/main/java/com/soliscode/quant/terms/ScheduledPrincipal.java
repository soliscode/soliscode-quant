/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.List;

import com.soliscode.quant.cashflows.PrincipalPayment;

/// The notional repaid in given amounts on given dates, which together are all of it.
///
/// ```java
/// new ScheduledPrincipal(List.of(Repayment.atPar(june2030, 40.0), Repayment.atPar(june2031, 60.0)))
/// ```
///
/// A leg refuses amounts that do not add up to the size of its notional, to 1e-9 of it, and a date that is neither a
/// coupon's nor the maturity.
///
/// @param repayments the repayments, in order of date, one for each date.
public record ScheduledPrincipal(List<Repayment> repayments) implements PrincipalTerms {

    /// Checks the order, and copies the list.
    ///
    /// @param repayments the repayments, in order of date, one for each date.
    /// @throws NullPointerException if `repayments` or one of them is `null`.
    /// @throws IllegalArgumentException naming `repayments` if there is none, or they are not in order of date.
    public ScheduledPrincipal {
        repayments = Repayments.copy("repayments", repayments);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `principal` if the amounts are not the notional, or a date is neither a
    ///         coupon's nor the maturity.
    @Override
    public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
        // The last payment is of all that is left, so the generator could not see that the amounts are not the
        // notional.
        if (Repayments.left(repayments, periods) != 0.0) {
            throw Repayments.notTheNotional(repayments, periods);
        }
        return Repayments.whole(repayments, periods);
    }

    @Override
    public boolean dependsOnCoupons() {
        return false;
    }
}
