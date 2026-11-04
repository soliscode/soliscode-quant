package com.soliscode.quant.math.solver;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for SolverConfig")
public class SolverConfigTest {

    @Test
    @DisplayName("Test constructor with accuracy value")
    public void testAccuracyConstructor() {
        SolverConfig config = new SolverConfig(5.0);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(Integer.MAX_VALUE, config.getMaxEvals());
        assertEquals(-Double.MAX_VALUE, config.getMinValue());
        assertEquals(Double.MAX_VALUE, config.getMaxValue());
    }

    @Test
    @DisplayName("Test constructor with accuracy and max evals value")
    public void testAccuracyAndMaxEvalConstructor() {
        SolverConfig config = new SolverConfig(5.0, 100);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(100, config.getMaxEvals());
        assertEquals(-Double.MAX_VALUE, config.getMinValue());
        assertEquals(Double.MAX_VALUE, config.getMaxValue());
    }

    /// Solves `f` with the solver the analytics use, over the configuration's bounds, from a start of zero.
    private static double solve(final SolverConfig config, final UnivariateDifferentiableFunction f) {
        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(config.getAccuracy());
        return solver.solve(config.getMaxEvals(), f, config.getMinValue(), config.getMaxValue(), 0.0);
    }

    /// `e^x - 1/2`, whose root is `ln(1/2)`, about -0.693, and which is finite at both ends of the doubles.
    private static UnivariateDifferentiableFunction expMinusHalf() {
        return new UnivariateDifferentiableFunction() {
            @Override
            public double value(final double x) {
                return Math.exp(x) - 0.5;
            }

            @Override
            public DerivativeStructure value(final DerivativeStructure x) {
                return x.exp().subtract(0.5);
            }
        };
    }

    @Test
    @DisplayName("The accuracy constructor's bounds admit a negative root")
    public void testAccuracyConstructorSolvesNegativeRoot() {
        assertEquals(Math.log(0.5), solve(new SolverConfig(1e-10), expMinusHalf()), 1e-9);
    }

    @Test
    @DisplayName("The accuracy and max evals constructor's bounds admit a negative root")
    public void testAccuracyAndMaxEvalConstructorSolvesNegativeRoot() {
        assertEquals(Math.log(0.5), solve(new SolverConfig(1e-10, 100), expMinusHalf()), 1e-9);
    }

    @Test
    @DisplayName("Test fields constructor")
    public void testFieldsConstructor() {
        SolverConfig config = new SolverConfig(5.0, 100, 0.5, 6.0);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(100, config.getMaxEvals());
        assertEquals(0.5, config.getMinValue());
        assertEquals(6.0, config.getMaxValue());
    }

    @Test
    @DisplayName("Test fields constructor throws on negative max evals")
    public void testFieldsConstructorThrowsOnNegativeEvals() {
        assertThrows(IllegalArgumentException.class, () -> {
            new SolverConfig(5.0, -100, 0.5, 6.0);
        });
    }
}
