package com.soliscode.quant.calc;

import com.soliscode.quant.math.solver.SolverConfig;

/// The `BondCalculations` utility class contains methods and constants used in bond calculations.
public final class BondCalculations {

    private BondCalculations() {
    }

    /// Default configuration for using a solver to calculate yield.
    public static final SolverConfig DEFAULT_YIELD_SOLVER_CONFIG = new SolverConfig(0.00001, 20, -0.10, 0.20);

    /// Default configuration for using a solver to calculate spread.
    public static final SolverConfig DEFAULT_SPREAD_SOLVER_CONFIG = new SolverConfig(0.00001, 20, -0.10, 0.20);

    /// The initial guess to use for the yield ({@value}).
    public static final double INITIAL_YIELD_GUESS = 0.03;
}
