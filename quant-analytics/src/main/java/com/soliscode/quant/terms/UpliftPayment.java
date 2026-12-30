/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// When an index-linked leg pays the rise of its principal (F-002 requirements R-26).
public enum UpliftPayment {

    /// With the principal.
    AT_REDEMPTION,

    /// With each coupon, for the rise since the one before, as on Italy's BTP Italia.
    WITH_COUPONS
}
