/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import com.soliscode.quant.market.Market;

/// What the pricing engine prices (F-001 requirements R-03): an instrument's market and its [PricingTerms]. The
/// engine reads nothing else of it, so a caller's own instrument is priced by the same calculation as the library's,
/// which does not know what kind of instrument it has. Every bond of the library is one, through
/// `AbstractBond`.
public interface Priceable {

    /// Returns the market the instrument trades in, whose discount curve the engine uses where nothing else names
    /// one (F-001 requirements R-09).
    ///
    /// @return the market.
    Market getMarket();

    /// Returns the terms the engine prices the instrument by.
    ///
    /// @return the terms.
    PricingTerms getPricingTerms();
}
