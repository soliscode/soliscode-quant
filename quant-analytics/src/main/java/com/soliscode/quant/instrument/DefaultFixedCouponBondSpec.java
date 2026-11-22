/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;

/// The fixed coupon bond specification that takes its defaults from the default bond market
/// ([Markets#defaultBondMarket()]).
public class DefaultFixedCouponBondSpec extends FixedCouponBondSpec {

    private static final FixedCouponBondSpec INSTANCE = new DefaultFixedCouponBondSpec();

    /// Creates a new `DefaultFixedCouponBondSpec`.
    public DefaultFixedCouponBondSpec() {
    }

    /// Returns the shared instance of this specification.
    ///
    /// @return The shared instance.
    public static FixedCouponBondSpec getInstance() {
        return INSTANCE;
    }

    @Override
    public void setDefaults(final FixedCouponBond.Builder builder) {
        BondMarket market = Markets.defaultBondMarket();
        setDefaultsFromMarket(builder, market);
    }

    /// Returns a new fixed coupon bond builder that uses the shared instance of this specification.
    ///
    /// @return A new builder.
    public static FixedCouponBond.Builder builder() {
        return new FixedCouponBond.Builder(getInstance());
    }
}
