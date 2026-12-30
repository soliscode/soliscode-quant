/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// How the daily rates of a period make one (F-002 requirements R-10).
public enum Averaging {

    /// Compounded: [Π(1 + r·n/B) − 1]·B/d.
    COMPOUNDED,

    /// The sum of the days' interest: Σ(r·n/B)·B/d.
    SIMPLE
}
