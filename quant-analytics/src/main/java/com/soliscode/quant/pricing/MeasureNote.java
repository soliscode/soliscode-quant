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
    FORWARD_DIFFERENCE,

    /// A cash flow that the value counts has a limit in its terms, a cap or a floor on its rate or a floor on what it
    /// repays (`Cashflow.isLimited`), and the limit was applied at the amount projected. What the limit may be worth
    /// at other rates is not in the value (F-002 requirements R-54). For a value found on a yield view's cash flows it
    /// is one of those that has the limit: a real yield counts no deflation floor.
    INTRINSIC_LIMITS,

    /// The value is a lattice's, or was solved from one, and coupons in it depend on rates or an index but were
    /// projected from the scenario, the same at every node, rather than from the lattice's rates (F-002 requirements
    /// R-54).
    PROJECTED_COUPONS
}
