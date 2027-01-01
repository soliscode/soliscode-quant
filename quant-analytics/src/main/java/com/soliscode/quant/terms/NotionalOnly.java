/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.List;

import com.soliscode.quant.cashflows.PrincipalPayment;

/// A notional that is never paid, and only sets the interest, as that of a swap's leg is (F-002 requirements R-17).
public record NotionalOnly() implements PrincipalTerms {

    /// Makes no payment.
    @Override
    public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
        return List.of();
    }

    @Override
    public boolean repaysNotional() {
        return false;
    }

    @Override
    public boolean dependsOnCoupons() {
        return false;
    }
}
