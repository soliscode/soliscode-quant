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

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;

import static com.soliscode.quant.math.solver.SolverFailures.notAnInterval;
import static com.soliscode.quant.math.solver.SolverFailures.notBracketing;
import static com.soliscode.quant.math.solver.SolverFailures.notFinite;
import static com.soliscode.quant.math.solver.SolverFailures.tooManyEvaluations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [BrentRootSolver], the wrapper of Hipparchus's `BrentSolver` that keeps R-27's contract (F-001
/// requirements R-27 and R-28, design sections 12.3 and 18). Every expected root is known in closed form.
class BrentRootSolverTest {

    /// A function recording each point it is evaluated at.
    private static final class Recorded implements DoubleUnaryOperator {

        private final DoubleUnaryOperator function;
        private final List<Double> points = new ArrayList<>();

        Recorded(final DoubleUnaryOperator functionArg) {
            this.function = functionArg;
        }

        @Override
        public double applyAsDouble(final double x) {
            points.add(x);
            return function.applyAsDouble(x);
        }

        List<Double> points() {
            return points;
        }
    }

    @Test
    @DisplayName("A smooth function converges within the accuracy and the residual")
    void smoothFunctionConverges() {
        final Recorded f = new Recorded(x -> x * x - 2.0);
        final double root = BrentRootSolver.solve("x", f, new SolverConfig(1e-12, 1e-12, 100, 0.0, 3.0), 1.0);
        assertEquals(Math.sqrt(2.0), root, 1e-12);
        assertTrue(f.points().stream().allMatch(x -> x >= 0.0 && x <= 3.0), () -> "evaluated at " + f.points());
    }

    /// Codex's case (design section 12.3), with an exactly representable root: `x - 0.25` over `[0, 1]` from 0.5.
    /// The ends and the start are three evaluations. `BrentSolver`'s next point, a bisection of `[0, 0.5]` since its
    /// two residuals are equal in size, lands on 0.25 exactly: a step of 0.25, far longer than the accuracy of 0.01,
    /// with the fourth and last evaluation. A zero is located, so it is accepted.
    @Test
    @DisplayName("An exact root reached on a long step is accepted")
    void exactRootOnALongStepIsAccepted() {
        final Recorded f = new Recorded(x -> x - 0.25);
        final double root = BrentRootSolver.solve("x", f, new SolverConfig(0.01, 1e-12, 4, 0.0, 1.0), 0.5);
        assertEquals(0.25, root, 0.0);
        assertEquals(List.of(0.0, 1.0, 0.5, 0.25), f.points());
    }

    /// `(x - 0.3)³` is flat at its root: anywhere within 0.01 of it the residual is within 1e-6. With an accuracy of
    /// 1e-9 on the variable, a point with a residual within tolerance but a long last step and no tight bracket is
    /// refused, and the solve goes on to the root.
    @Test
    @DisplayName("A small residual far from a flat root is refused and solved further")
    void flatRootIsSolvedFurther() {
        final Recorded f = new Recorded(x -> Math.pow(x - 0.3, 3));
        final double root = BrentRootSolver.solve("x", f, new SolverConfig(1e-9, 1e-6, 200, 0.0, 1.0), 0.9);
        // The location test bounds the last step or the pair by the accuracy; on a flat root a last step of 1e-9
        // can leave the point a few times that from the root, so the root is asserted to 1e-8.
        assertEquals(0.3, root, 1e-8);
        assertTrue(f.points().stream()
                        .anyMatch(x -> Math.abs(x - 0.3) > 1e-8 && Math.abs(Math.pow(x - 0.3, 3)) <= 1e-6),
                () -> "no point far from the root had a small residual: " + f.points());
    }

    /// `1e-200 (x - 1)` has values whose product underflows to zero, which hides the sign change from `BrentSolver`.
    /// The wrapper, which compares signs, bisects within the ends instead.
    @Test
    @DisplayName("Tiny values keep their signs, by bisection")
    void tinyValuesKeepTheirSigns() {
        final double root = BrentRootSolver.solve("x", x -> 1e-200 * (x - 1.0),
                new SolverConfig(1e-4, 100, 0.0, 3.0), 2.5);
        assertEquals(1.0, root, 1e-4);
    }

    @Test
    @DisplayName("A root at an end is returned exactly")
    void rootAtAnEnd() {
        assertEquals(1.0, BrentRootSolver.solve("x", x -> x * x - 1.0, new SolverConfig(1e-6, 10, 1.0, 3.0), 2.0),
                0.0);
        assertEquals(3.0, BrentRootSolver.solve("x", x -> x * x - 9.0, new SolverConfig(1e-6, 10, 1.0, 3.0), 2.0),
                0.0);
    }

    @Test
    @DisplayName("An interval without a sign change is refused as NO_BRACKET, after its two ends")
    void noBracket() {
        final Recorded f = new Recorded(x -> x * x - 1.0);
        final SolverException e = assertThrows(SolverException.class,
                () -> BrentRootSolver.solve("OAS", f, new SolverConfig(1e-6, 100, -1.5, 2.5), 0.5));
        notBracketing(e);
        assertEquals("OAS", e.getVariable());
        assertEquals(2, e.getEvaluations());
        assertEquals(List.of(-1.5, 2.5), f.points());
    }

    @Test
    @DisplayName("NaN, and an infinite value inside the interval, are refused as NOT_FINITE")
    void notFiniteValues() {
        notFinite(assertThrows(SolverException.class,
                () -> BrentRootSolver.solve("x", Math::log, new SolverConfig(1e-6, 100, -1.0, 2.0), 0.5)));
        notFinite(assertThrows(SolverException.class, () -> BrentRootSolver.solve("x",
                x -> x > 1.5 && x < 2.5 ? Double.NaN : x - 3.0, new SolverConfig(1e-6, 100, 0.0, 4.0), 2.0)));
        notFinite(assertThrows(SolverException.class, () -> BrentRootSolver.solve("x",
                x -> x == 0.5 ? Double.POSITIVE_INFINITY : x - 1.0, new SolverConfig(1e-6, 100, -1.0, 2.0), 0.5)));
        // At an end an infinite value gives its sign: 1/x - 1 is +∞ at 0, above its root 1.
        assertEquals(1.0, BrentRootSolver.solve("x", x -> 1.0 / x - 1.0, new SolverConfig(1e-10, 100, 0.0, 2.0),
                1.5), 1e-10);
    }

    /// A solve that needs n evaluations converges with n allowed, and fails with one fewer.
    @Test
    @DisplayName("One evaluation too few gives MAX_EVALUATIONS")
    void oneEvaluationTooFew() {
        final DoubleUnaryOperator g = x -> Math.exp(x) - 2.0;
        final Recorded counted = new Recorded(g);
        BrentRootSolver.solve("x", counted, new SolverConfig(1e-12, 1e-12, 100, -1.0, 3.0), 0.0);
        final int needed = counted.points().size();
        assertEquals(Math.log(2.0), BrentRootSolver.solve("x", g, new SolverConfig(1e-12, 1e-12, needed, -1.0, 3.0),
                0.0), 1e-12);
        final SolverException e = assertThrows(SolverException.class,
                () -> BrentRootSolver.solve("x", g, new SolverConfig(1e-12, 1e-12, needed - 1, -1.0, 3.0), 0.0));
        tooManyEvaluations(e);
        assertEquals(needed - 1, e.getEvaluations());
        assertTrue(e.getLower() <= Math.log(2.0) && Math.log(2.0) <= e.getUpper(), e::getMessage);
    }

    @Test
    @DisplayName("An empty interval is refused as an argument")
    void emptyInterval() {
        notAnInterval(assertThrows(IllegalArgumentException.class,
                () -> BrentRootSolver.solve("x", x -> x, new SolverConfig(1e-6, 100, 1.0, 1.0), 1.0)));
    }

    @Test
    @DisplayName("Without a residual test, the location test alone stops the solve")
    void infiniteFunctionAccuracy() {
        final double root = BrentRootSolver.solve("x", x -> x * x * x - 0.125, new SolverConfig(1e-10, 100, 0.0, 1.0),
                0.9);
        assertEquals(0.5, root, 1e-10);
        assertFalse(Double.isNaN(root));
    }

    /// A root within a double of a bound, with a residual that cannot be met: the bisection's pair narrows to the bound
    /// and its neighbour, whose midpoint rounds onto one of them. Each such point is counted, so the evaluations run
    /// out, at either end, rather than the solve looping.
    @Test
    @Timeout(10)
    @DisplayName("A pair of adjacent doubles at a bound runs out of evaluations rather than looping")
    void adjacentDoublesAtABoundRunOut() {
        final SolverConfig config = new SolverConfig(SolverMethod.BRENT, 1e-20, 1e-20, 100, 1.0, 2.0);
        tooManyEvaluations(assertThrows(SolverException.class,
                () -> BrentRootSolver.solve("x", x -> (x - 1.0) - 1e-17, config, 1.5)));
        final double belowMax = Math.nextDown(2.0);
        tooManyEvaluations(assertThrows(SolverException.class,
                () -> BrentRootSolver.solve("x", x -> x > belowMax ? 1.0 : -1.0 - (belowMax - x), config, 1.5)));
    }

    /// Bounds with no double between them leave `BrentSolver` no interval. The bisection takes them: the pair, one
    /// spacing of doubles wide, is within the accuracy, so the lower end is accepted.
    @Test
    @Timeout(10)
    @DisplayName("Bounds that are adjacent doubles are solved without Hipparchus's exception")
    void adjacentBounds() {
        final double root = BrentRootSolver.solve("x", x -> x == 1.0 ? -1.0 : 1.0,
                new SolverConfig(1e-10, 100, 1.0, Math.nextUp(1.0)), 1.0);
        assertTrue(root == 1.0 || root == Math.nextUp(1.0), () -> "root " + root);
    }

    /// As for Newton: bounds that are adjacent doubles, the upper end within the residual's tolerance (Codex's
    /// review).
    @Test
    @Timeout(10)
    @DisplayName("A narrow pair's other end is accepted when its residual is within tolerance")
    void narrowPairAcceptsTheOtherEnd() {
        final double upper = Math.nextUp(1.0);
        assertEquals(upper, BrentRootSolver.solve("x", x -> x == 1.0 ? -1.0 : 0.01,
                new SolverConfig(Math.ulp(1.0), 0.1, 10, 1.0, upper), 1.0), 0.0);
    }

    /// As for Newton: ends that already meet both tests need no third evaluation (Codex's review).
    @Test
    @DisplayName("Ends that already meet both tests are accepted within two evaluations")
    void endsAlreadyConverged() {
        final Recorded f = new Recorded(x -> x - 0.5);
        assertEquals(0.0, BrentRootSolver.solve("x", f, new SolverConfig(1.0, 0.5, 2, 0.0, 1.0), 0.5), 0.0);
        assertEquals(List.of(0.0, 1.0), f.points());
    }

    /// `x` over every finite double from `Double.MAX_VALUE / 2`: `BrentSolver` takes the pair from the lower bound
    /// to the start, whose midpoint, the ends subtracted before halving, overflows. The wrapper goes on by its own
    /// bisection, which does not (Codex's review).
    @Test
    @Timeout(10)
    @DisplayName("A point BrentSolver asks for outside the interval leaves the solve to the bisection")
    void overflowingMidpointFallsBack() {
        final double root = BrentRootSolver.solve("x", x -> x,
                new SolverConfig(1e-10, SolverConfig.DEFAULT_MAX_EVALS, -Double.MAX_VALUE, Double.MAX_VALUE),
                Double.MAX_VALUE / 2.0);
        assertEquals(0.0, root, 1e-10);
    }
}
