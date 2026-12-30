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

    /// What an index adds to a repayment of principal.
    INDEX_UPLIFT
}
