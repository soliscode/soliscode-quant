/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.List;

import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;

/// The whole notional repaid at maturity.
///
/// @param redemptionPrice the price it is repaid at, per 100 of the notional.
public record BulletPrincipal(double redemptionPrice) implements PrincipalTerms {

    /// The whole notional repaid at par.
    public static final BulletPrincipal AT_PAR = new BulletPrincipal(100.0);

    private static final double PAR = 100.0;

    /// Checks the price.
    ///
    /// @param redemptionPrice the price the notional is repaid at, per 100 of it.
    /// @throws IllegalArgumentException naming `redemptionPrice` if it is not positive and finite.
    public BulletPrincipal {
        if (!(redemptionPrice > 0.0) || Double.isInfinite(redemptionPrice)) {
            throw new IllegalArgumentException("redemptionPrice must be positive and finite: " + redemptionPrice);
        }
    }

    /// Returns `true`: a leg with no maturity repays nothing.
    ///
    /// @return `true`.
    @Override
    public boolean repaysOnlyAtMaturity() {
        return true;
    }

    @Override
    public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
        return List.of(new FullPrincipalPayment(periods.redemptionPaymentDate(), periods.redemptionDate(),
                redemptionPrice, PAR));
    }

    @Override
    public boolean dependsOnCoupons() {
        return false;
    }
}
