/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Objects;
import java.util.OptionalDouble;

/// What a bond was first sold at.
///
/// @param price the price, for the original notional.
/// @param yield the yield, as a decimal, if it is known.
public record Offering(double price, OptionalDouble yield) {

    /// Checks the offering.
    ///
    /// @param price the price, for the original notional.
    /// @param yield the yield, if it is known.
    /// @throws NullPointerException if `yield` is `null`.
    /// @throws IllegalArgumentException naming `price` or `yield` if it is not finite.
    public Offering {
        Objects.requireNonNull(yield, "yield");
        if (!Double.isFinite(price)) {
            throw new IllegalArgumentException("price must be finite: " + price);
        }
        if (yield.isPresent() && !Double.isFinite(yield.getAsDouble())) {
            throw new IllegalArgumentException("yield must be finite: " + yield.getAsDouble());
        }
    }
}
