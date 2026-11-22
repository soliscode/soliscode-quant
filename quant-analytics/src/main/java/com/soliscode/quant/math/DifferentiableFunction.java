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
package com.soliscode.quant.math;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;

/// A function of one `double` variable with its first derivative, on primitives, for the solvers
/// ([NewtonRaphsonWithBisectionSolver], [RootSolvers]).
///
/// [#valueAndDerivative(double, double[])] gives both at once, so that an implementation can compute them in one
/// pass; the solver calls it once per Newton step. [#value(double)] gives the value alone, where the solver needs no
/// derivative: at the bounds, and for [com.soliscode.quant.math.solver.SolverMethod#BRENT].
public interface DifferentiableFunction {

    /// Returns the function's value at a point.
    ///
    /// @param x the point.
    /// @return f(x).
    double value(double x);

    /// Returns the function's value at a point, and puts its first derivative there in `derivative[0]`.
    ///
    /// @param x          the point.
    /// @param derivative an array of at least one element, whose first element is set to f'(x).
    /// @return f(x).
    double valueAndDerivative(double x, double[] derivative);

    /// Returns `f(x) - target` for a Hipparchus function `f`, its derivative from `DerivativeStructure`
    /// arithmetic of order 1: the calculations' functions, which run over `Algebra<DerivativeStructure>`.
    ///
    /// @param function the function.
    /// @param target   the value at which the result is zero.
    /// @return the function less the target.
    static DifferentiableFunction lessTarget(final UnivariateDifferentiableFunction function, final double target) {
        final DSFactory factory = new DSFactory(1, 1);
        return new DifferentiableFunction() {
            @Override
            public double value(final double x) {
                return function.value(x) - target;
            }

            @Override
            public double valueAndDerivative(final double x, final double[] derivative) {
                final DerivativeStructure y = function.value(factory.variable(0, x));
                derivative[0] = y.getPartialDerivative(1);
                return y.getValue() - target;
            }
        };
    }
}
