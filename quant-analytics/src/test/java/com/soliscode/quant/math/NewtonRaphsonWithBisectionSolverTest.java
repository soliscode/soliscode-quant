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

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;

import static com.soliscode.quant.math.solver.SolverFailures.notAnInterval;
import static com.soliscode.quant.math.solver.SolverFailures.notBracketing;
import static com.soliscode.quant.math.solver.SolverFailures.notFinite;
import static com.soliscode.quant.math.solver.SolverFailures.tooManyEvaluations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [NewtonRaphsonWithBisectionSolver] (F-001 requirements R-27 and R-28, design section 12). Every expected
/// root is known in closed form.
class NewtonRaphsonWithBisectionSolverTest {

    private static final double TOLERANCE = 0.0001;

    /// A function given by its value and its derivative, recording each point it is evaluated at.
    private static final class Function implements DifferentiableFunction {

        private final DoubleUnaryOperator valueFunction;
        private final DoubleUnaryOperator derivativeFunction;
        private final List<Double> points = new ArrayList<>();

        Function(final DoubleUnaryOperator valueFunctionArg, final DoubleUnaryOperator derivativeFunctionArg) {
            this.valueFunction = valueFunctionArg;
            this.derivativeFunction = derivativeFunctionArg;
        }

        @Override
        public double value(final double x) {
            points.add(x);
            return valueFunction.applyAsDouble(x);
        }

        @Override
        public double valueAndDerivative(final double x, final double[] derivative) {
            points.add(x);
            derivative[0] = derivativeFunction.applyAsDouble(x);
            return valueFunction.applyAsDouble(x);
        }

        List<Double> points() {
            return points;
        }
    }

    /// `x² - c`, with the root `√c` for `x > 0`.
    private static Function squareMinus(final double c) {
        return new Function(x -> x * x - c, x -> 2.0 * x);
    }

    /// `1 - x²`, decreasing for `x > 0`, with the root 1.
    private static Function oneMinusSquare() {
        return new Function(x -> 1.0 - x * x, x -> -2.0 * x);
    }

    /// A configuration with an accuracy, the most evaluations, and no residual test.
    private static SolverConfig config(final double accuracy, final int maxEvals) {
        return new SolverConfig(accuracy, maxEvals);
    }

    private static double solve(final Function f, final double accuracy, final int maxEvals, final double min,
            final double max, final double start) {
        return NewtonRaphsonWithBisectionSolver.solve("x", f, config(accuracy, maxEvals), min, max, start);
    }

    /// Bisection over the whole range of doubles toward a root above `Double.MAX_VALUE / 2`: the midpoint of two
    /// bounds that large must not overflow to infinity. An accuracy of 1e300 rules out Newton steps (the derivative
    /// is 1), and the second bisection lands on the root, `0.25 · MAX + 0.5 · MAX`, exactly.
    @Test
    @DisplayName("The bisection's midpoint does not overflow near Double.MAX_VALUE")
    void bisectionMidpointDoesNotOverflowNearMaxValue() {
        final double root = 0.75 * Double.MAX_VALUE;
        final Function f = new Function(x -> x - root, x -> 1.0);
        final double y = solve(f, 1e300, 50, -Double.MAX_VALUE, Double.MAX_VALUE, 0.0);
        assertEquals(root, y, 1e300);
        assertTrue(f.points().stream().allMatch(Double::isFinite), () -> "evaluated " + f.points());
    }

    @Test
    @DisplayName("A start below the root of an increasing function converges")
    void guessOnLeftSideOfRootForIncreasingFunction() {
        final Function f = squareMinus(1.0);
        assertEquals(1.0, solve(f, TOLERANCE, 50, 0.0, 2.5, 0.5), TOLERANCE);
        assertTrue(f.points().size() <= 10, () -> f.points().size() + " evaluations");
    }

    @Test
    @DisplayName("A start above the root of an increasing function converges")
    void guessOnRightSideOfRootForIncreasingFunction() {
        final Function f = squareMinus(1.0);
        assertEquals(1.0, solve(f, TOLERANCE, 50, -0.5, 3.5, 2.0), TOLERANCE);
        assertTrue(f.points().size() <= 10, () -> f.points().size() + " evaluations");
    }

    @Test
    @DisplayName("A decreasing function converges")
    void decreasingFunction() {
        assertEquals(1.0, solve(oneMinusSquare(), TOLERANCE, 20, 0.0, 3.0, 2.0), TOLERANCE);
    }

    /// The derivative of `x³ - 0.125` is zero at the start value 0, inside `[-1, 4]`, so the first step bisects the
    /// bracket `[0, 4]` at 2. The root, 0.5, is in the lower half, which the bisection must keep.
    @Test
    @DisplayName("A bisection keeps the half that holds the root")
    void bisectionKeepsTheHalfThatHoldsTheRoot() {
        final Function f = new Function(x -> x * x * x - 0.125, x -> 3.0 * x * x);
        assertEquals(0.5, solve(f, TOLERANCE, 50, -1.0, 4.0, 0.0), TOLERANCE);
        assertEquals(List.of(-1.0, 4.0, 0.0, 2.0), f.points().subList(0, 4));
    }

    /// `1e-200 (x - 1)` has values whose product underflows to zero, so the side of each point must be found from
    /// its sign alone.
    @Test
    @DisplayName("Tiny values keep their signs")
    void tinyValuesKeepTheirSigns() {
        final Function f = new Function(x -> 1e-200 * (x - 1.0), x -> 1e-200);
        assertEquals(1.0, solve(f, TOLERANCE, 100, 0.0, 3.0, 2.5), TOLERANCE);
    }

    /// `ln x` is NaN at -1, an end of `[-1, 2]`, whose sign cannot say which side of the root -1 is on.
    @Test
    @DisplayName("NaN at an end is refused as NOT_FINITE")
    void nanAtAnEndIsRefused() {
        final Function f = new Function(Math::log, x -> 1.0 / x);
        notFinite(assertThrows(SolverException.class, () -> solve(f, TOLERANCE, 50, -1.0, 2.0, 0.5)));
    }

    /// `x - 3`, but NaN on `(1.5, 2.5)`, where the start value 2 is.
    @Test
    @DisplayName("NaN inside the interval is refused as NOT_FINITE")
    void nanInsideTheIntervalIsRefused() {
        final Function f = new Function(x -> x > 1.5 && x < 2.5 ? Double.NaN : x - 3.0, x -> 1.0);
        final SolverException e = assertThrows(SolverException.class, () -> solve(f, TOLERANCE, 50, 0.0, 4.0, 2.0));
        notFinite(e);
        assertEquals("x", e.getVariable());
        assertEquals(0.0, e.getLower(), 0.0);
        assertEquals(4.0, e.getUpper(), 0.0);
        assertEquals(3, e.getEvaluations());
    }

    /// `1/x - 1` is infinite at 0. At the end 0 it gives its sign, +∞ above the root 1, so `[0, 2]` brackets it; at
    /// the start 0, inside `[-1, 2]`, it is refused.
    @Test
    @DisplayName("An infinite value gives its sign at an end, and is refused inside the interval")
    void infiniteValues() {
        final Function f = new Function(x -> 1.0 / x - 1.0, x -> -1.0 / (x * x));
        assertEquals(1.0, solve(f, 1e-10, 100, 0.0, 2.0, 1.5), 1e-10);
        final Function g = new Function(x -> x == 0.0 ? Double.POSITIVE_INFINITY : x - 1.0, x -> 1.0);
        notFinite(assertThrows(SolverException.class, () -> solve(g, TOLERANCE, 50, -1.0, 2.0, 0.0)));
    }

    /// From 0.5, Newton's step on `x² - 1` overshoots the root 1 to 1.25, where the function is positive. 1.25 must
    /// become the upper bound of the bracket, not the lower: the lower bound stays at a point where the function is
    /// negative.
    @Test
    @DisplayName("A Newton step moves the end on the side of its own value")
    void newtonStepMovesTheBoundOnTheSideOfItsOwnValue() {
        assertEquals(1.0, solve(squareMinus(1.0), TOLERANCE, 50, 0.0, 10.0, 0.5), TOLERANCE);
    }

    @Test
    @DisplayName("Every evaluation is inside the interval")
    void everyEvaluationIsInsideTheInterval() {
        final Function f = squareMinus(2.0);
        assertEquals(Math.sqrt(2.0), solve(f, 1e-10, 100, 0.0, 100.0, 0.001), 1e-10);
        assertTrue(f.points().stream().allMatch(x -> x >= 0.0 && x <= 100.0), () -> "evaluated at " + f.points());
    }

    @Test
    @DisplayName("A start value outside the interval starts from its midpoint")
    void startValueOutsideTheIntervalStartsFromTheMidpoint() {
        final Function f = squareMinus(1.0);
        assertEquals(1.0, solve(f, TOLERANCE, 50, 0.0, 4.0, 7.0), TOLERANCE);
        assertEquals(2.0, f.points().get(2), 0.0);
        assertTrue(f.points().stream().allMatch(x -> x >= 0.0 && x <= 4.0), () -> "evaluated at " + f.points());
    }

    @Test
    @DisplayName("A root at an end of the interval is returned exactly")
    void rootAtAnEndOfTheInterval() {
        assertEquals(1.0, solve(squareMinus(1.0), TOLERANCE, 10, 1.0, 3.0, 2.0), 0.0);
        assertEquals(3.0, solve(squareMinus(9.0), TOLERANCE, 10, 1.0, 3.0, 2.0), 0.0);
    }

    /// `x² - 1` is positive at both ends of `[-1.5, 2.5]`: the interval does not bracket a root, though it holds two,
    /// and the solver does not widen or split it.
    @Test
    @DisplayName("An interval without a sign change is refused as NO_BRACKET")
    void intervalWithoutSignChangeIsRefused() {
        final Function f = squareMinus(1.0);
        final SolverException e = assertThrows(SolverException.class, () -> solve(f, TOLERANCE, 50, -1.5, 2.5, 0.5));
        notBracketing(e);
        assertEquals(-1.5, e.getLower(), 0.0);
        assertEquals(2.5, e.getUpper(), 0.0);
        assertEquals(2, e.getEvaluations());
        assertEquals(List.of(-1.5, 2.5), f.points());
        notBracketing(assertThrows(SolverException.class, () -> solve(squareMinus(-1.0), TOLERANCE, 50, 0.0, 2.0,
                1.0)));
    }

    @Test
    @DisplayName("An empty interval is refused as an argument")
    void emptyIntervalIsRefused() {
        notAnInterval(assertThrows(IllegalArgumentException.class,
                () -> solve(squareMinus(1.0), TOLERANCE, 50, 2.0, 0.0, 1.0)));
        notAnInterval(assertThrows(IllegalArgumentException.class,
                () -> solve(squareMinus(1.0), TOLERANCE, 50, Double.NaN, 2.0, 1.0)));
    }

    /// A solve that needs n evaluations converges with n allowed, and fails with one fewer, its last bracket the one
    /// it held then.
    @Test
    @DisplayName("One evaluation too few gives MAX_EVALUATIONS")
    void oneEvaluationTooFew() {
        final Function counted = squareMinus(2.0);
        solve(counted, 1e-12, 100, 0.0, 100.0, 0.001);
        final int needed = counted.points().size();
        assertEquals(Math.sqrt(2.0), solve(squareMinus(2.0), 1e-12, needed, 0.0, 100.0, 0.001), 1e-12);
        final SolverException e = assertThrows(SolverException.class,
                () -> solve(squareMinus(2.0), 1e-12, needed - 1, 0.0, 100.0, 0.001));
        tooManyEvaluations(e);
        assertEquals(needed - 1, e.getEvaluations());
        assertTrue(e.getLower() < Math.sqrt(2.0) && Math.sqrt(2.0) < e.getUpper(), e::getMessage);
        assertTrue(e.getUpper() - e.getLower() < 100.0, e::getMessage);
    }

    /// `1000 (x - 1)`, given a derivative ten times too large, so that each Newton step covers a tenth of the way to
    /// the root: from 0.5 the first step is 0.05, within an accuracy of 0.1, but the residual there, 450, is not
    /// within 1e-3. The solve goes on to a point whose residual is, within 1e-6 of the root. Without a residual
    /// test the same step is accepted.
    @Test
    @DisplayName("A root located by its step but not by its residual is not accepted")
    void stepWithoutResidualIsNotAccepted() {
        final Function f = new Function(x -> 1000.0 * (x - 1.0), x -> 10_000.0);
        final double root = NewtonRaphsonWithBisectionSolver.solve("x", f,
                new SolverConfig(0.1, 1e-3, 200, 0.0, 3.0), 0.5);
        assertEquals(1.0, root, 1e-6);
        assertTrue(f.points().size() > 4, () -> "evaluated at " + f.points());
        final double early = NewtonRaphsonWithBisectionSolver.solve("x",
                new Function(x -> 1000.0 * (x - 1.0), x -> 10_000.0), new SolverConfig(0.1, 200, 0.0, 3.0), 0.5);
        assertEquals(0.55, early, 1e-12);
    }

    /// `(x - 0.3)³` is flat at its root: at 0.31 its residual is 1e-6, within a function accuracy of 1e-5, though the
    /// point is 0.01 from the root. With an accuracy of 1e-9 on the variable the solve goes on to the root.
    @Test
    @DisplayName("A small residual far from a flat root is not accepted")
    void residualWithoutLocationIsNotAccepted() {
        final Function f = new Function(x -> Math.pow(x - 0.3, 3), x -> 3.0 * Math.pow(x - 0.3, 2));
        final double root = NewtonRaphsonWithBisectionSolver.solve("x", f,
                new SolverConfig(1e-9, 1e-5, 200, 0.0, 1.0), 0.31);
        // Each Newton step on a cubic covers a third of the way, so a last step within 1e-9 leaves the point within
        // twice that of the root.
        assertEquals(0.3, root, 2e-9 + 1e-15);
    }

    @Test
    @DisplayName("The configuration's bounds are the bracket")
    void configurationBoundsAreTheBracket() {
        final Function f = squareMinus(2.0);
        assertEquals(Math.sqrt(2.0), NewtonRaphsonWithBisectionSolver.solve("x", f,
                new SolverConfig(1e-12, 1e-12, 100, 1.0, 2.0), 1.5), 1e-12);
        assertTrue(f.points().stream().allMatch(x -> x >= 1.0 && x <= 2.0), () -> "evaluated at " + f.points());
    }

    /// Bounds that are adjacent doubles, `f(1) = -1` and `f(nextUp(1)) = 0.01`: the bracket is within an accuracy of
    /// one spacing, so the upper end, whose residual is within 0.1, is accepted, though the midpoint rounds onto the
    /// lower end and is evaluated there (Codex's review).
    @Test
    @DisplayName("A narrow bracket's other end is accepted when its residual is within tolerance")
    void narrowBracketAcceptsTheOtherEnd() {
        final double upper = Math.nextUp(1.0);
        final Function f = new Function(x -> x == 1.0 ? -1.0 : 0.01, x -> 0.0);
        assertEquals(upper, NewtonRaphsonWithBisectionSolver.solve("x", f,
                new SolverConfig(Math.ulp(1.0), 0.1, 10, 1.0, upper), 1.0), 0.0);
    }

    /// `x - 0.5` on `[0, 1]`, with an accuracy of 1 and a residual of 0.5: the two ends already locate the root and
    /// meet the residual, so the solve needs no third evaluation (Codex's review).
    @Test
    @DisplayName("Ends that already meet both tests are accepted within two evaluations")
    void endsAlreadyConverged() {
        final Function f = new Function(x -> x - 0.5, x -> 1.0);
        assertEquals(0.0, NewtonRaphsonWithBisectionSolver.solve("x", f, new SolverConfig(1.0, 0.5, 2, 0.0, 1.0),
                0.5), 0.0);
        assertEquals(List.of(0.0, 1.0), f.points());
    }

    /// An interval within the accuracy, f infinite at 0 and -1e-9 at 1e-6, with no residual test: both ends are
    /// located, and the one with the smaller residual is returned (the stand-in's review).
    @Test
    @DisplayName("Of two ends that both pass, the one with the smaller residual is returned")
    void smallerResidualEndFirst() {
        final Function f = new Function(x -> x == 0.0 ? Double.POSITIVE_INFINITY : -1e-9, x -> 0.0);
        assertEquals(1e-6, NewtonRaphsonWithBisectionSolver.solve("x", f, new SolverConfig(1e-5, 10, 0.0, 1e-6),
                0.0), 0.0);
        assertEquals(1e-6, BrentRootSolver.solve("x", x -> x == 0.0 ? Double.POSITIVE_INFINITY : -1e-9,
                new SolverConfig(1e-5, 10, 0.0, 1e-6), 0.0), 0.0);
    }
}
