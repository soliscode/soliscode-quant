/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.option.OptionConvention;

/// The key of a compile step (F-001 requirements R-36, design section 14.1): every input it reads. The form says
/// which walk is compiled, the yield's or the z-spread's; the basis is the yield basis for the yield's form, and the
/// curve's identity for the z-spread's; the scenario's identity is in it where the terms' cash flows depend on the
/// scenario or the terms have options, which read it. #71's cache uses it.
///
/// @param form             which walk is compiled.
/// @param instrument       the instrument's identity.
/// @param tradeDate        the trade date.
/// @param settleDate       the settlement date.
/// @param optionConvention the option convention.
/// @param basis            the yield basis with its class ([BasisKey]), or the curve's identity, or `null` for terms
///                         with no yield basis.
/// @param scenario         the scenario's identity, or `null` where neither the cash flows nor options read it.
record CompileKey(Form form, IdentityKey instrument, LocalDate tradeDate, LocalDate settleDate,
        OptionConvention optionConvention, @Nullable Object basis, @Nullable IdentityKey scenario) {

    /// The walks compiled.
    enum Form {
        /// The yield's: the terms' discount-to function and time measure, life on the yield basis's day count.
        YIELD,
        /// The z-spread's: payment dates, life on the curve's day count.
        Z_SPREAD
    }
}
