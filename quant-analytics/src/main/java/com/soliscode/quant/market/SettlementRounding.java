/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Objects;

/// How a market rounds the amounts of a trade's settlement (F-002 requirements R-37, design section 5): a step apart
/// from the calculations, which return unrounded values and never read it.
///
/// @param price   how the price is rounded.
/// @param accrued how the accrued interest is rounded.
/// @param amount  how the settlement amount is rounded.
/// @param perFace the face amount that the price and the accrued interest are rounded per, such as 100.
/// @see BondMarket#getSettlementRounding()
public record SettlementRounding(Rounding price, Rounding accrued, Rounding amount, double perFace) {

    /// Checks the rule.
    ///
    /// @param price   how the price is rounded.
    /// @param accrued how the accrued interest is rounded.
    /// @param amount  how the settlement amount is rounded.
    /// @param perFace the face amount that the price and the accrued interest are rounded per.
    /// @throws NullPointerException if a rounding is `null`.
    /// @throws IllegalArgumentException naming `perFace` if it is not positive and finite.
    public SettlementRounding {
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(accrued, "accrued");
        Objects.requireNonNull(amount, "amount");
        if (!(perFace > 0.0) || Double.isInfinite(perFace)) {
            throw new IllegalArgumentException("perFace must be positive and finite: " + perFace);
        }
    }
}
