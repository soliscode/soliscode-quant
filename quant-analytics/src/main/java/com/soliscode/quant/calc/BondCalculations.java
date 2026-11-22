/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;

/// The `BondCalculations` utility class contains methods and constants used in bond calculations.
public final class BondCalculations {

    /// The accuracy on the residual of the default yield, z-spread and OAS solves: 1e-6 of present value per 100 of
    /// face, a hundredth of a cent per 100 (F-001 design section 12.4). A 30-year bond's dP/dy is near 1,500, so it
    /// holds the yield to about 1e-9.
    public static final double DEFAULT_FUNCTION_ACCURACY = 1e-6;

    /// Default configuration for using a solver to calculate yield, and the yield to worst:
    /// [SolverMethod#NEWTON_BISECTION], an accuracy of 1e-5 on the yield and [#DEFAULT_FUNCTION_ACCURACY] on the
    /// present value, at most 20 evaluations, for yields from -10% to 20% (F-001 design section 12.4).
    public static final SolverConfig DEFAULT_YIELD_SOLVER_CONFIG = new SolverConfig(SolverMethod.NEWTON_BISECTION,
            0.00001, DEFAULT_FUNCTION_ACCURACY, 20, -0.10, 0.20);

    /// Default configuration for using a solver to calculate the z-spread: [SolverMethod#NEWTON_BISECTION], an
    /// accuracy of 1e-5 on the spread and [#DEFAULT_FUNCTION_ACCURACY] on the present value, at most 20 evaluations,
    /// for spreads from -10% to 20% (F-001 design section 12.4).
    public static final SolverConfig DEFAULT_SPREAD_SOLVER_CONFIG = new SolverConfig(SolverMethod.NEWTON_BISECTION,
            0.00001, DEFAULT_FUNCTION_ACCURACY, 20, -0.10, 0.20);

    /// Default configuration for using a solver to calculate an OAS on a rate lattice: [SolverMethod#BRENT], whose
    /// walk's exercise decisions make the function kinked and whose derivative costs a second walk, an accuracy of
    /// 1e-5 on the spread and [#DEFAULT_FUNCTION_ACCURACY] on the present value, at most 100 evaluations, since Brent
    /// needs more than Newton, for spreads from -10% to 20%, within those that keep every node's rate in its basis's
    /// domain (F-001 requirements R-26, design section 12.4; F-007 R-13a).
    public static final SolverConfig DEFAULT_OAS_SOLVER_CONFIG = new SolverConfig(SolverMethod.BRENT, 0.00001,
            DEFAULT_FUNCTION_ACCURACY, 100, -0.10, 0.20);

    /// The initial guess to use for the yield ({@value}).
    public static final double INITIAL_YIELD_GUESS = 0.03;

    private BondCalculations() {
    }
}
