/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// Whether the holder of an instrument receives a leg's payments or makes them. A bond's leg is received: its terms
/// say what the holder gets.
public enum Side {

    /// The holder receives the payments.
    RECEIVE,

    /// The holder makes the payments.
    PAY
}
