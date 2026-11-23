/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Currency;

import com.soliscode.quant.market.Market;

/// What the pricing engine prices (F-001 requirements R-03): an instrument's currency, its market and its
/// [PricingTerms]. The engine reads nothing else of it, so a caller's own instrument is priced by the same calculation
/// as the library's, which does not know what kind of instrument it has. Every instrument of the library is one:
/// `Instrument` extends this interface (the user's decision on #71).
public interface Priceable {

    /// Returns the market the instrument trades in, whose discount curve the engine uses where nothing else names
    /// one (F-001 requirements R-09).
    ///
    /// @return the market.
    Market getMarket();

    /// Returns the currency of the instrument's amounts and of the results the engine gives for it (F-001
    /// requirements R-30): by default its market's (D-6).
    ///
    /// @return the currency.
    default Currency getCurrency() {
        return getMarket().getCurrency();
    }

    /// Returns the terms the engine prices the instrument by.
    ///
    /// @return the terms.
    PricingTerms getPricingTerms();
}
