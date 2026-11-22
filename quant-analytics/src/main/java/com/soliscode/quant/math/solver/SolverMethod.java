/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.solver;

/// The method a solve uses to find a root within its bracket (F-001 requirements R-26, design section 12.3).
///
/// Both methods keep to the bracket between the [SolverConfig]'s bounds, and stop by the same two-part test
/// (R-27): the root is located within the accuracy on the variable, and the residual is within the accuracy on the
/// function. They fail with a [SolverException].
///
/// @author evanbergstrom
/// @since 0.1.1
public enum SolverMethod {

    /// Newton's method kept inside the bracket, bisecting where a Newton step would leave it or would not converge
    /// fast enough: `rtsafe`, W. H. Press et al., *Numerical Recipes*, 3rd ed., Cambridge University Press, 2007,
    /// section 9.4. It needs the function's first derivative.
    NEWTON_BISECTION,

    /// Brent's method, which needs no derivative: R. P. Brent, *Algorithms for Minimization without Derivatives*,
    /// Prentice-Hall, 1973, chapter 4, as Hipparchus's `BrentSolver` implements it, with the stop of R-27 applied to
    /// the points it evaluates.
    BRENT
}
