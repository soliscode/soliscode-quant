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
import org.hipparchus.analysis.differentiation.Gradient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Tests for [DerivativeStructureFunction], on f(x) = x³, whose derivatives are f'(x) = 3x² and f''(x) = 6x. The
/// expected figures are worked by hand from those, and from the chain rule for a composed argument.
class DerivativeStructureFunctionTest {

    /// The exact figures below are sums and products of small integers, which doubles hold exactly.
    private static final double TOLERANCE = 0.0;

    private static final DerivativeStructureFunction CUBE = new DerivativeStructureFunction() {
        @Override
        public double value(final double x) {
            return x * x * x;
        }

        @Override
        protected DerivativeStructure valueOfVariable(final DerivativeStructure x) {
            return x.multiply(x).multiply(x);
        }
    };

    @Test
    @DisplayName("a variable of one free parameter gets the function's own value and derivatives")
    void variableOfOneParameter() {
        // At x = 2: f = 8, f' = 12, f'' = 12.
        final DerivativeStructure y = CUBE.value(new DSFactory(1, 2).variable(0, 2.0));
        assertEquals(8.0, y.getValue(), TOLERANCE);
        assertEquals(12.0, y.getPartialDerivative(1), TOLERANCE);
        assertEquals(12.0, y.getPartialDerivative(2), TOLERANCE);
    }

    @Test
    @DisplayName("a composed argument gets the chain rule's derivatives")
    void composedArgument() {
        // x = 3t at t = 2, so x = 6: f = 216; df/dt = 3x² · 3 = 324; d²f/dt² = 6x · 3² = 324.
        final DerivativeStructure t = new DSFactory(1, 2).variable(0, 2.0);
        final DerivativeStructure y = CUBE.value(t.multiply(3.0));
        assertEquals(216.0, y.getValue(), TOLERANCE);
        assertEquals(324.0, y.getPartialDerivative(1), TOLERANCE);
        assertEquals(324.0, y.getPartialDerivative(2), TOLERANCE);
    }

    @Test
    @DisplayName("a Gradient of two free parameters gets each partial derivative")
    void gradientOfTwoParameters() {
        // x = a + 2b at a = 1, b = 1, so x = 3: f = 27; df/da = 3x² = 27; df/db = 3x² · 2 = 54.
        final Gradient a = Gradient.variable(2, 0, 1.0);
        final Gradient b = Gradient.variable(2, 1, 1.0);
        final Gradient y = CUBE.value(a.add(b.multiply(2.0)));
        assertEquals(27.0, y.getValue(), TOLERANCE);
        assertEquals(27.0, y.getPartialDerivative(0), TOLERANCE);
        assertEquals(54.0, y.getPartialDerivative(1), TOLERANCE);
    }
}
