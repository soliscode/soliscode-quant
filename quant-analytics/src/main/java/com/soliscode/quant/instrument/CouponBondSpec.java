/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import com.soliscode.quant.market.BondMarket;

/// The base class for coupon bond specifications.
///
/// @param <B> The type of the bond builder.
/// @param <I> The type of the bond.
public abstract class CouponBondSpec <B extends CouponBond.Builder<B, I>, I extends CouponBond>
    extends BondSpec<B, I> {

    /// Creates a new `CouponBondSpec`.
    public CouponBondSpec() {
    }

    /// Sets the bond defaults (see [BondSpec]) and the market's default roll convention and date adjustment in the
    /// builder. The coupon frequency, compounding and day count are the market's default coupon rate basis, which the
    /// builder's `setMarket` sets as the market's, not the caller's, so that a bond paying on month ends can take its
    /// market's month-end day count for its coupon periods (F-006 design section 3.1).
    ///
    /// @param builder The builder to set the values in.
    /// @param market  The market to take the values from.
    @Override
    protected void setDefaultsFromMarket(final B builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setRollConvention(market.getDefaultRollConvention());
        builder.setDateAdjustment(market.getDefaultDateAdjustment());
    }
}
