/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// What an index-linked leg still pays when the index has fallen below its base (F-002 requirements R-25).
public enum DeflationFloor {

    /// No floor: every payment falls with the index.
    NONE,

    /// The principal is not less than its original amount. A coupon paid with it still falls (31 CFR 356.30(b)).
    PRINCIPAL,

    /// Neither the principal nor a coupon is less than without the index, and each coupon is measured from the highest
    /// reference used before it, as on Italy's BTP Italia. Each coupon reads the references of all before it, so the
    /// work grows with the square of their number: it is for bonds of tens of coupons, not of thousands.
    PRINCIPAL_AND_COUPONS_RATCHET
}
