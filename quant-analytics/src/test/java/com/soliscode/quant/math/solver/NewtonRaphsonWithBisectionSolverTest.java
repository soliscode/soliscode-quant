package com.soliscode.quant.math.solver;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class NewtonRaphsonWithBisectionSolverTest {

    private static final double TOLERANCE = 0.0001;

    public class IncreasingFunction implements UnivariateDifferentiableFunction {

        @Override
        public double value(final double x) {
            return Math.pow(x, 2.0) - 1.0;
        }

        @Override
        public DerivativeStructure value(final DerivativeStructure x) throws DimensionMismatchException {
            return x.pow(2).subtract(1.0);
        }
    }

    public class DecreasingFunction implements UnivariateDifferentiableFunction {

        @Override
        public double value(final double x) {
            return 1.0 - Math.pow(x, 2.0);
        }

        @Override
        public DerivativeStructure value(final DerivativeStructure x) throws DimensionMismatchException {
            return x.pow(2).negate().add(1.0);
        }
    }

    @Test
    public void testDefaultConstructor() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver();
        assertEquals(1e-6, solver.getAbsoluteAccuracy());
    }

    @Test
    public void testGuessOnLeftSideOfRootForIncreasingFunction() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(10, new IncreasingFunction(), -1.5, 2.5, 0.5);
        System.out.println("Total Evals: " + solver.getEvaluations());
        assertEquals(1.0, y, TOLERANCE);
        assertTrue(solver.getEvaluations() <= 10);
    }

    @Test
    public void testGuessOnRightSideOfRootForIncreasingFunction() {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(TOLERANCE);
        double y = solver.solve(20, new IncreasingFunction(), -0.5, 3.5, 2.0);
        assertEquals(1.0, y, TOLERANCE);
        assertTrue(solver.getEvaluations() <= 10);
    }
}
