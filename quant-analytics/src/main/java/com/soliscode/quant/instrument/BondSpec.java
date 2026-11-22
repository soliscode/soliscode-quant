/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import com.soliscode.quant.market.BondMarket;

/// The base class for bond specifications.
///
/// @param <B> The type of the bond builder.
/// @param <I> The type of the bond.
public abstract class BondSpec<B extends Bond.Builder<B, I>, I extends Bond>
        extends InstrumentSpec<B, BondMarket, I> {

    /// The original notional that [#setDefaultsFromMarket(Bond.Builder, BondMarket)] sets in the builder.
    protected static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

    /// Creates a new `BondSpec`.
    public BondSpec() {
    }

    /// Sets the market and its defaults in the builder: the holiday calendar, the yield basis and the price
    /// convention. The yield basis is the market's default, which the builder's `setMarket` sets as the market's, not
    /// the caller's, so that the bond takes its yield basis from its market's convention (F-006 design section 4). It
    /// also sets the original notional to [#DEFAULT_ORIGINAL_NOTIONAL]. It sets no first settlement date: the bond's
    /// builder refuses to build without one.
    ///
    /// @param builder The builder to set the values in.
    /// @param market  The market to take the values from.
    @Override
    protected void setDefaultsFromMarket(final B builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setOriginalNotional(DEFAULT_ORIGINAL_NOTIONAL);
        builder.setPriceConvention(market.getDefaultPriceConvention());
    }
}
