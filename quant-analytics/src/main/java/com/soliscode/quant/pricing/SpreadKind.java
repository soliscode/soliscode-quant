/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// What a [ValuationModel]'s spread is added to (F-001 requirements R-08).
public enum SpreadKind {

    /// A z-spread, added to the discount curve's zero rates.
    Z_SPREAD,

    /// An option-adjusted spread, added to a lattice's short rates.
    OAS
}
