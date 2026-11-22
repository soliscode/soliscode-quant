/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;

/// Solves with the method a [SolverConfig] names, or the variable's default where it names none (F-001 design
/// sections 12.3 and 12.4): [SolverMethod#NEWTON_BISECTION] by [NewtonRaphsonWithBisectionSolver], and
/// [SolverMethod#BRENT] by [BrentRootSolver]. Every solve the library makes goes through here (R-28a).
public final class RootSolvers {

    private RootSolvers() {
    }

    /// Solves `f(x) = 0` within the configuration's bounds.
    ///
    /// @param variable      the name of the variable solved for, for a failure's message.
    /// @param function      the function, with its derivative.
    /// @param config        the method, the accuracies and the most evaluations; its bounds are the bracket.
    /// @param defaultMethod the variable's method, where the configuration names none.
    /// @param start         the first point inside the bracket to evaluate.
    /// @return the root.
    /// @throws IllegalArgumentException if the bounds are not an interval, `min < max`.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public static double solve(final String variable, final DifferentiableFunction function,
            final SolverConfig config, final SolverMethod defaultMethod, final double start) {
        return solve(variable, function, config, defaultMethod, config.getMinValue(), config.getMaxValue(), start);
    }

    /// Solves `f(x) = 0` within a bracket given in place of the configuration's bounds.
    ///
    /// @param variable      the name of the variable solved for, for a failure's message.
    /// @param function      the function, with its derivative.
    /// @param config        the method, the accuracies and the most evaluations; its bounds are not used.
    /// @param defaultMethod the variable's method, where the configuration names none.
    /// @param min           the lower end of the bracket.
    /// @param max           the upper end of the bracket.
    /// @param start         the first point inside the bracket to evaluate.
    /// @return the root.
    /// @throws IllegalArgumentException if `min < max` does not hold.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public static double solve(final String variable, final DifferentiableFunction function,
            final SolverConfig config, final SolverMethod defaultMethod, final double min, final double max,
            final double start) {
        return switch (config.getMethod().orElse(defaultMethod)) {
            case NEWTON_BISECTION -> NewtonRaphsonWithBisectionSolver.solve(variable, function, config, min, max,
                    start);
            case BRENT -> BrentRootSolver.solve(variable, function::value, config, min, max, start);
        };
    }
}
