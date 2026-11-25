/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// How a measure's value was reached, where the design allows a choice (F-001 requirements R-30).
public enum MeasureNote {

    /// A solve the value took fell back from Newton with bisection to Brent's method, since the discounting has no
    /// closed-form derivative: a caller's own `Compounding` without `discountFactorDerivative`, say (design section
    /// 12.3).
    SOLVER_FALLBACK,

    /// Vega is the forward difference V(σ + Δσ) − V(σ), not the central one, since σ − Δσ would be negative at a
    /// date the model reads, which F-007 R-08a refuses (F-001 requirements R-23, D-9).
    FORWARD_DIFFERENCE
}
