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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [Convergence], R-27's two-part stop (F-001 design sections 12.2, 12.3 and 18), on the cases section 18
/// names.
class ConvergenceTest {

    private static final double ACCURACY = 0.1;

    /// A last step of 1.8 times the accuracy, with a nonzero residual within tolerance, held by a sign-change pair
    /// 1.8 times the accuracy wide: neither the step nor the pair locates the point, so it is refused.
    @Test
    @DisplayName("A long last step and a wide pair are refused, whatever the residual")
    void longStepAndWidePairAreRefused() {
        final double x = 0.5;
        final double previous = x - 1.8 * ACCURACY;
        assertFalse(Convergence.accepted(x, previous, 1e-9, previous, x, ACCURACY, 1e-6));
        assertFalse(Convergence.accepted(x, previous, 1e-9, previous, x, ACCURACY, Double.POSITIVE_INFINITY));
    }

    /// f(x) = x - 0.18, accuracy 0.1, evaluated at 0 then 0.18: the step of 0.18 is long, but f is exactly zero, so
    /// the point is located; with an infinite function accuracy it is accepted. At 0.17, on the same long step, the
    /// location test still applies and refuses it.
    @Test
    @DisplayName("An exact zero on a long step is accepted, and the location test applies without a residual test")
    void exactZeroOnALongStep() {
        assertTrue(Convergence.accepted(0.18, 0.0, 0.18 - 0.18, Double.NaN, Double.NaN, ACCURACY,
                Double.POSITIVE_INFINITY));
        assertFalse(Convergence.accepted(0.17, 0.0, 0.17 - 0.18, Double.NaN, Double.NaN, ACCURACY,
                Double.POSITIVE_INFINITY));
    }

    @Test
    @DisplayName("A short step or a tight pair locates a point, and the residual must hold too")
    void bothPartsAreNeeded() {
        // A step of 0.05 locates the point; its residual of 1e-3 is outside 1e-6, and within 1e-2.
        assertFalse(Convergence.accepted(0.5, 0.45, 1e-3, Double.NaN, Double.NaN, ACCURACY, 1e-6));
        assertTrue(Convergence.accepted(0.5, 0.45, 1e-3, Double.NaN, Double.NaN, ACCURACY, 1e-2));
        // A pair 0.05 wide holding the point locates it, after a long step.
        assertTrue(Convergence.accepted(0.5, 0.0, 1e-9, 0.45, 0.5, ACCURACY, 1e-6));
        // A tight pair that does not hold the point does not.
        assertFalse(Convergence.accepted(0.5, 0.0, 1e-9, 0.6, 0.65, ACCURACY, 1e-6));
        // No previous point: only a zero or a pair locates.
        assertFalse(Convergence.accepted(0.5, Double.NaN, 1e-9, Double.NaN, Double.NaN, ACCURACY, 1e-6));
    }

    @Test
    @DisplayName("The midpoint does not overflow")
    void midpoint() {
        assertEquals(Double.MAX_VALUE, Convergence.midpoint(Double.MAX_VALUE, Double.MAX_VALUE), 0.0);
        assertEquals(0.0, Convergence.midpoint(-Double.MAX_VALUE, Double.MAX_VALUE), 0.0);
    }
}
