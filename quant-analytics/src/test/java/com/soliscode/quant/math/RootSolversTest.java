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

import org.hipparchus.analysis.differentiation.Derivative;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [RootSolvers], which picks the method (F-001 design sections 12.3 and 12.4), and for
/// [DifferentiableFunction#lessTarget].
class RootSolversTest {

    /// `x² - 2`, counting the calls with and without the derivative: only Newton asks for the derivative.
    private static final class Counting implements DifferentiableFunction {

        private int values;
        private int derivatives;

        @Override
        public double value(final double x) {
            values++;
            return x * x - 2.0;
        }

        @Override
        public double valueAndDerivative(final double x, final double[] derivative) {
            derivatives++;
            derivative[0] = 2.0 * x;
            return x * x - 2.0;
        }
    }

    @Test
    @DisplayName("A configuration with no method takes the variable's default")
    void defaultMethod() {
        final SolverConfig config = new SolverConfig(1e-12, 1e-12, 100, 0.0, 2.0);
        final Counting newton = new Counting();
        assertEquals(Math.sqrt(2.0), RootSolvers.solve("x", newton, config, SolverMethod.NEWTON_BISECTION, 1.0),
                1e-12);
        assertTrue(newton.derivatives > 0);
        final Counting brent = new Counting();
        assertEquals(Math.sqrt(2.0), RootSolvers.solve("x", brent, config, SolverMethod.BRENT, 1.0), 1e-12);
        assertEquals(0, brent.derivatives);
    }

    @Test
    @DisplayName("A configuration's method overrides the variable's default")
    void configuredMethod() {
        final Counting brent = new Counting();
        RootSolvers.solve("x", brent, new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-12, 100, 0.0, 2.0),
                SolverMethod.NEWTON_BISECTION, 1.0);
        assertEquals(0, brent.derivatives);
        final Counting newton = new Counting();
        RootSolvers.solve("x", newton, new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-12, 1e-12, 100, 0.0, 2.0),
                SolverMethod.BRENT, 0.0, 2.0, 1.0);
        assertTrue(newton.derivatives > 0);
    }

    @Test
    @DisplayName("lessTarget gives a Hipparchus function less its target, with its derivative")
    void lessTarget() {
        final UnivariateDifferentiableFunction exp = new UnivariateDifferentiableFunction() {
            @Override
            public double value(final double x) {
                return Math.exp(x);
            }

            @Override
            public <T extends Derivative<T>> T value(final T x) {
                return x.exp();
            }
        };
        final DifferentiableFunction f = DifferentiableFunction.lessTarget(exp, 2.0);
        final double[] derivative = new double[1];
        assertEquals(Math.exp(0.5) - 2.0, f.value(0.5), 1e-15);
        assertEquals(Math.exp(0.5) - 2.0, f.valueAndDerivative(0.5, derivative), 1e-15);
        assertEquals(Math.exp(0.5), derivative[0], 1e-15);
        assertEquals(Math.log(2.0), RootSolvers.solve("x", f, new SolverConfig(1e-12, 1e-12, 100, 0.0, 1.0),
                SolverMethod.NEWTON_BISECTION, 0.5), 1e-12);
    }
}
