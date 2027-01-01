/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.List;

import com.soliscode.quant.cashflows.PrincipalPayment;

/// The payments that a sinking fund must make, and the balance at the maturity.
///
/// What the mandatory payments leave is repaid at par at the maturity. For a balance at another price, give it as the
/// payment of the maturity's date: the list is then the whole notional.
///
/// The issuer's two rights in a fund are options of the bond, and not here: to deliver bonds for a payment
/// ([com.soliscode.quant.option.EmbeddedDeliveryOption]), and to pay more than is due
/// ([com.soliscode.quant.option.EmbeddedSinkingOption]).
///
/// @param mandatory the mandatory payments, in order of date, one for each date.
public record SinkingFund(List<Repayment> mandatory) implements PrincipalTerms {

    /// Checks the order, and copies the list.
    ///
    /// @param mandatory the mandatory payments, in order of date, one for each date.
    /// @throws NullPointerException if `mandatory` or one of them is `null`.
    /// @throws IllegalArgumentException naming `mandatory` if there is none, or they are not in order of date.
    public SinkingFund {
        mandatory = Repayments.copy("mandatory", mandatory);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `principal` if the amounts are more than the notional, or less with a
    ///         payment at the maturity, or a date is neither a coupon's nor the maturity.
    @Override
    public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
        final double balance = Repayments.left(mandatory, periods);
        if (balance == 0.0) {
            return Repayments.whole(mandatory, periods);
        }
        if (balance < 0.0 || mandatory.getLast().date().equals(periods.maturityDate())) {
            throw Repayments.notTheNotional(mandatory, periods);
        }
        final List<PrincipalPayment> payments = Repayments.partial(mandatory, periods);
        payments.add(Repayments.full(periods.maturityDate(), periods));
        return payments;
    }

    @Override
    public boolean dependsOnCoupons() {
        return false;
    }
}
