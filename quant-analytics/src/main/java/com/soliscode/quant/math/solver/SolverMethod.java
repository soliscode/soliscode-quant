/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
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
