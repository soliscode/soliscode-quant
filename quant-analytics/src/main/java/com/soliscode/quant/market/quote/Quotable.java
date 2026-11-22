/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import com.soliscode.quant.market.Market;

/// Anything a quote can be made for, with the market that sets the quote's defaults. Every
/// `com.soliscode.quant.instrument.Instrument` is one.
///
/// The quotes' builders for an instrument (`PriceQuote.builder`, `YieldQuote.builder` and `ZSpreadQuote.builder`)
/// take this interface, not `Instrument`, so that `market.quote` does not depend on `instrument`, which uses the
/// quotes (architecture.md section 3, #78).
public interface Quotable {

    /// Gets the market whose conventions a quote made for this takes.
    ///
    /// @return the market.
    Market getMarket();
}
