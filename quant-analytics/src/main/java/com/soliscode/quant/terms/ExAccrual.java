/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// The accrued interest of a bond from a coupon's ex-coupon date to the coupon's date, when the buyer no longer gets
/// the coupon.
public enum ExAccrual {

    /// The interest accrued less the whole coupon, a negative amount that the seller pays the buyer (UK Debt
    /// Management Office, *Formulae for Calculating Gilt Prices from Yields*, 4th edition, section 3).
    NEGATIVE,

    /// Nothing.
    ZERO
}
