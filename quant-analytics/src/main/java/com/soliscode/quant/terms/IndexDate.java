/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// The date of a payment that its index ratio is taken on (F-002 requirements R-22).
public enum IndexDate {

    /// The scheduled date. A payment moved to a business day earns no more (31 CFR 356.30).
    SCHEDULED,

    /// The payment date, for a unit of account that is converted on the day it is paid.
    PAYMENT
}
