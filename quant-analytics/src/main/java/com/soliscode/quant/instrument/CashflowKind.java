/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

/// What a cash flow of an instrument is.
public enum CashflowKind {

    /// Interest.
    INTEREST,

    /// A repayment of principal.
    PRINCIPAL,

    /// What an index adds to principal, or takes from it: with a repayment, or with a coupon where the terms pay it so.
    /// It follows the cash flow it is paid with.
    INDEX_UPLIFT
}
