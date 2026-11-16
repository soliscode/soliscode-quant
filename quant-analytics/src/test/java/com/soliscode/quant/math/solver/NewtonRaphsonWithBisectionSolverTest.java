package com.soliscode.quant.math.solver;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.exception.MathIllegalArgumentException;
import org.hipparchus.exception.MathIllegalStateException;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.DerivativeStructureFunction;

import static com.soliscode.quant.math.solver.SolverFailures.notAnInterval;
import static com.soliscode.quant.math.solver.SolverFailures.notBracketing;
import static com.soliscode.quant.math.solver.SolverFailures.notFinite;
import static com.soliscode.quant.math.solver.SolverFailures.tooManyEvaluations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [NewtonRaphsonWithBisectionSolver]. Every expected root is known in closed form.
public class NewtonRaphsonWithBisectionSolverTest {

    private static final double TOLERANCE = 0.0001;

    /// A function given by its value and its derivative structure, recording each point it is evaluated at.
    private static final class Function extends DerivativeStructureFunction {

        private final DoubleUnaryOperator valueFunction;
        private final UnaryOperator<DerivativeStructure> structureFunction;
        private final List<Double> points = new ArrayList<>();

        Function(final DoubleUnaryOperator valueFunctionArg,
                final UnaryOperator<DerivativeStructure> structureFunctionArg) {
            this.valueFunction = valueFunctionArg;
            this.structureFunction = structureFunctionArg;
        }

        @Override
        public double value(final double x) {
            points.add(x);
            return valueFunction.applyAsDouble(x);
        }

        @Override
        protected DerivativeStructure valueOfVariable(final DerivativeStructure x) {
            points.add(x.getValue());
            return structureFunction.apply(x);
        }

        List<Double> points() {
            return points;
        }
    }

    /// `x² - c`, with the root `√c` for `x > 0`.
    private static Function squareMinus(final double c) {
        return new Function(x -> x * x - c, x -> x.pow(2).subtract(c));
    }

    /// `1 - x²`, decreasing for `x > 0`, with the root 1.
    private static Function oneMinusSquare() {
        return new Function(x -> 1.0 - x * x, x -> x.pow(2).negate().add(1.0));
    }

    /// Bisection over the whole range of doubles toward a root above `Double.MAX_VALUE / 2`: the midpoint of two
    /// bounds that large must not overflow to infinity. An accuracy of 1e300 rules out Newton steps (the derivative
    /// is 1), and the second bisection lands on the root, `0.25 · MAX + 0.5 · MAX`, exactly.
    @Test
    public void testBisectionMidpointDoesNotOverflowNearMaxValue() {
        double root = 0.75 * Double.MAX_VALUE;
        Function f = new Function(x -> x - root, x -> x.subtract(root));
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(1e300);
        double y = solver.solve(50, f, -Double.MAX_VALUE, Double.MAX_VALUE, 0.0);
        assertEquals(root, y, 1e300);
        assertTrue(f.points().stream().allMatch(Double::isFinite), () -> "evaluated " + f.points());
    }

    @Test
    public void testDefaultConstructor() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver();
        assertEquals(1e-6, solver.getAbsoluteAccuracy());
    }

    @Test
    public void testGuessOnLeftSideOfRootForIncreasingFunction() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(50, squareMinus(1.0), 0.0, 2.5, 0.5);
        assertEquals(1.0, y, TOLERANCE);
        assertTrue(solver.getEvaluations() <= 10, () -> solver.getEvaluations() + " evaluations");
    }

    @Test
    public void testGuessOnRightSideOfRootForIncreasingFunction() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(50, squareMinus(1.0), -0.5, 3.5, 2.0);
        assertEquals(1.0, y, TOLERANCE);
        assertTrue(solver.getEvaluations() <= 10, () -> solver.getEvaluations() + " evaluations");
    }

    @Test
    public void testDecreasingFunction() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(20, oneMinusSquare(), 0.0, 3.0, 2.0);
        assertEquals(1.0, y, TOLERANCE);
    }

    /// The derivative of `x³ - 0.125` is zero at the start value 0, inside `[-1, 4]`, so the first step bisects the
    /// bracket `[0, 4]` at 2. The root, 0.5, is in the lower half, which the bisection must keep.
    @Test
    public void testBisectionKeepsTheHalfThatHoldsTheRoot() {
        Function f = new Function(x -> x * x * x - 0.125, x -> x.pow(3).subtract(0.125));
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(50, f, -1.0, 4.0, 0.0);
        assertEquals(0.5, y, TOLERANCE);
        assertEquals(List.of(-1.0, 4.0, 0.0, 2.0), f.points().subList(0, 4));
    }

    /// `1e-200 (x - 1)` has values whose product underflows to zero, so the side of each point must be found from
    /// its sign alone.
    @Test
    public void testTinyValuesKeepTheirSigns() {
        Function f = new Function(x -> 1e-200 * (x - 1.0), x -> x.subtract(1.0).multiply(1e-200));
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        assertEquals(1.0, solver.solve(100, f, 0.0, 3.0, 2.5), TOLERANCE);
    }

    /// `ln x` is NaN at -1, an end of `[-1, 2]`, whose sign cannot say which side of the root -1 is on.
    @Test
    public void testNaNAtAnEndIsRefused() {
        Function f = new Function(Math::log, DerivativeStructure::log);
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        notFinite(assertThrows(MathIllegalArgumentException.class,
                () -> solver.solve(50, f, -1.0, 2.0, 0.5)));
    }

    /// `x - 3`, but NaN on `(1.5, 2.5)`, where the start value 2 is.
    @Test
    public void testNaNInsideTheIntervalIsRefused() {
        Function f = new Function(x -> x > 1.5 && x < 2.5 ? Double.NaN : x - 3.0,
                x -> x.getValue() > 1.5 && x.getValue() < 2.5 ? x.getFactory().constant(Double.NaN) : x.subtract(3.0));
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        notFinite(assertThrows(MathIllegalArgumentException.class,
                () -> solver.solve(50, f, 0.0, 4.0, 2.0)));
    }

    /// From 0.5, Newton's step on `x² - 1` overshoots the root 1 to 1.25, where the function is positive. 1.25 must
    /// become the upper bound of the bracket, not the lower: the lower bound stays at a point where the function is
    /// negative.
    @Test
    public void testNewtonStepMovesTheBoundOnTheSideOfItsOwnValue() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(50, squareMinus(1.0), 0.0, 10.0, 0.5);
        assertEquals(1.0, y, TOLERANCE);
    }

    @Test
    public void testEveryEvaluationIsInsideTheInterval() {
        Function f = squareMinus(2.0);
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(1e-10);
        double y = solver.solve(100, f, 0.0, 100.0, 0.001);
        assertEquals(Math.sqrt(2.0), y, 1e-10);
        assertTrue(f.points().stream().allMatch(x -> x >= 0.0 && x <= 100.0), () -> "evaluated at " + f.points());
    }

    @Test
    public void testStartValueOutsideTheIntervalStartsFromTheMidpoint() {
        Function f = squareMinus(1.0);
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(50, f, 0.0, 4.0, 7.0);
        assertEquals(1.0, y, TOLERANCE);
        assertTrue(f.points().stream().allMatch(x -> x >= 0.0 && x <= 4.0), () -> "evaluated at " + f.points());
    }

    @Test
    public void testRootAtAnEndOfTheInterval() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        assertEquals(1.0, solver.solve(10, squareMinus(1.0), 1.0, 3.0, 2.0), 0.0);
        assertEquals(3.0, solver.solve(10, squareMinus(9.0), 1.0, 3.0, 2.0), 0.0);
    }

    /// `x² - 1` is positive at both ends of `[-1.5, 2.5]`: the interval does not bracket a root.
    @Test
    public void testIntervalWithoutSignChangeIsRefused() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        notBracketing(assertThrows(MathIllegalArgumentException.class,
                () -> solver.solve(50, squareMinus(1.0), -1.5, 2.5, 0.5)));
        notBracketing(assertThrows(MathIllegalArgumentException.class,
                () -> solver.solve(50, squareMinus(-1.0), 0.0, 2.0, 1.0)));
    }

    @Test
    public void testEmptyIntervalIsRefused() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        notAnInterval(assertThrows(MathIllegalArgumentException.class,
                () -> solver.solve(50, squareMinus(1.0), 2.0, 0.0, 1.0)));
    }

    @Test
    public void testTooManyEvaluationsThrows() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(1e-12);
        tooManyEvaluations(assertThrows(MathIllegalStateException.class,
                () -> solver.solve(4, squareMinus(2.0), 0.0, 100.0, 0.001)));
    }
}
