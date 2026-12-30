/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// When a rate that is observed once for a period is fixed.
public enum FixingTime {

    /// Before the period starts, as a term rate such as EURIBOR is.
    IN_ADVANCE,

    /// Before the period ends.
    IN_ARREARS
}
