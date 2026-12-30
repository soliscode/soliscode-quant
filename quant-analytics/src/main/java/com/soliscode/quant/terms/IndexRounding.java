/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Objects;

import com.soliscode.quant.market.Rounding;

/// How an index-linked leg rounds (F-002 requirements R-24).
///
/// @param level how the reference level of a day is rounded.
/// @param ratio how the ratio of that level to the base is.
public record IndexRounding(Rounding level, Rounding ratio) {

    /// No rounding of either.
    public static final IndexRounding NONE = new IndexRounding(Rounding.NONE, Rounding.NONE);

    /// Checks the parts.
    ///
    /// @param level how the reference level of a day is rounded.
    /// @param ratio how the ratio of that level to the base is.
    /// @throws NullPointerException if an argument is `null`.
    public IndexRounding {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(ratio, "ratio");
    }
}
