/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Optional;

import com.soliscode.quant.pricing.YieldView;

/// How a bond is quoted (F-002 requirements R-30): what its price is for and which cash flows its yield discounts.
///
/// A caller may implement it for a quotation the library does not have. It should be an immutable value with an
/// `equals` of its own.
///
/// @see Quotations
public interface Quotation {

    /// Returns the view of a bond that its quotes are of.
    ///
    /// @param terms     the bond's terms.
    /// @param cashflows the cash flows of its leg.
    /// @return the view, or empty where a price is for the bond's cash flows themselves.
    /// @throws IllegalArgumentException if the bond cannot be quoted so, naming the part of its terms.
    Optional<YieldView> view(BondTerms terms, LegCashflows cashflows);
}
