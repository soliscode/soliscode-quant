/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.solver;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.NewtonRaphsonWithBisectionSolver;

import static com.soliscode.quant.math.solver.SolverFailures.tooManyEvaluations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests for SolverConfig")
public class SolverConfigTest {

    @Test
    @DisplayName("Test constructor with accuracy value")
    public void testAccuracyConstructor() {
        SolverConfig config = new SolverConfig(5.0);

        assertEquals(5.0, config.getAccuracy());
        assertEquals(SolverConfig.DEFAULT_MAX_EVALS, config.getMaxEvals());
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
    private static double solve(final SolverConfig config, final DifferentiableFunction f) {
        return NewtonRaphsonWithBisectionSolver.solve("x", f, config, 0.0);
    }

    /// `e^x - 1/2`, whose root is `ln(1/2)`, about -0.693, and which is finite at both ends of the doubles.
    private static DifferentiableFunction expMinusHalf() {
        return new DifferentiableFunction() {
            @Override
            public double value(final double x) {
                return Math.exp(x) - 0.5;
            }

            @Override
            public double valueAndDerivative(final double x, final double[] derivative) {
                derivative[0] = Math.exp(x);
                return Math.exp(x) - 0.5;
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

    /// A step function, -1 at and below `x` and 1 above, so the solver's root lies between `x` and the next double
    /// above it. Its derivative is zero, so the solver bisects at every step. It counts its evaluations and fails the
    /// test after `limit`, so a solve with no bound on its evaluations ends.
    private static final class Step implements DifferentiableFunction {
        private final double x;
        private final long limit;
        private long evaluations;

        Step(final double xArg, final long limitArg) {
            this.x = xArg;
            this.limit = limitArg;
        }

        private double count(final double at) {
            evaluations++;
            if (evaluations > limit) {
                throw new AssertionError("more than " + limit + " evaluations");
            }
            return at <= x ? -1.0 : 1.0;
        }

        @Override
        public double value(final double at) {
            return count(at);
        }

        @Override
        public double valueAndDerivative(final double at, final double[] derivative) {
            derivative[0] = 0.0;
            return count(at);
        }
    }

    @Test
    @DisplayName("The accuracy constructor's default limits the evaluations")
    public void testAccuracyConstructorDefaultMaxEvals() {
        assertEquals(SolverConfig.DEFAULT_MAX_EVALS, new SolverConfig(5.0).getMaxEvals());
        assertEquals(10_000, SolverConfig.DEFAULT_MAX_EVALS);
    }

    @Test
    @DisplayName("A solve whose accuracy cannot be met stops at the default limit")
    public void testUnmetAccuracyStopsAtDefaultLimit() {
        // The doubles near 1 are 2.2e-16 apart, so a bracket around a root there never gets as narrow as 1e-20.
        Step f = new Step(1.0, 1_000_000L);
        tooManyEvaluations(assertThrows(SolverException.class, () -> solve(new SolverConfig(1e-20), f)));
        assertEquals(SolverConfig.DEFAULT_MAX_EVALS, f.evaluations);
    }

    @Test
    @DisplayName("The default limit lets bisection over every finite double converge to the spacing near zero")
    public void testDefaultLimitAllowsWidestBisection() {
        // From the start of zero the bracket is [0, Double.MAX_VALUE], just under 2^1024 wide. Halving it to the
        // spacing of the subnormals, Double.MIN_VALUE = 2^-1074, takes 1024 + 1074 = 2098 bisections, each one
        // evaluation, after the two ends and the start: 2101 evaluations, within the default. The last point
        // evaluated is accepted, the bracket then being no wider than the accuracy; the step function has no
        // residual test to meet.
        double below = 1000 * Double.MIN_VALUE;
        Step f = new Step(below, SolverConfig.DEFAULT_MAX_EVALS);
        double root = solve(new SolverConfig(Double.MIN_VALUE), f);
        assertEquals(below, root, Double.MIN_VALUE);
        assertEquals(2101, f.evaluations);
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

    @Test
    @DisplayName("The constructors without a function accuracy or a method set none")
    void defaultsOfTheOlderConstructors() {
        for (final SolverConfig config : new SolverConfig[] {new SolverConfig(1e-6), new SolverConfig(1e-6, 10),
            new SolverConfig(1e-6, 10, 0.0, 1.0)}) {
            assertEquals(Double.POSITIVE_INFINITY, config.getFunctionAccuracy());
            assertEquals(Optional.empty(), config.getMethod());
        }
    }

    @Test
    @DisplayName("The function accuracy and the method are kept, and the bounds stay the bracket")
    void functionAccuracyAndMethod() {
        SolverConfig config = new SolverConfig(SolverMethod.BRENT, 1e-5, 1e-6, 100, -0.1, 0.2);
        assertEquals(Optional.of(SolverMethod.BRENT), config.getMethod());
        assertEquals(1e-5, config.getAccuracy());
        assertEquals(1e-6, config.getFunctionAccuracy());
        assertEquals(100, config.getMaxEvals());
        assertEquals(-0.1, config.getMinValue());
        assertEquals(0.2, config.getMaxValue());

        SolverConfig noMethod = new SolverConfig(1e-5, 1e-6, 20, -0.1, 0.2);
        assertEquals(Optional.empty(), noMethod.getMethod());
        assertEquals(1e-6, noMethod.getFunctionAccuracy());

        SolverConfig tighter = config.withFunctionAccuracy(1e-9);
        assertEquals(Optional.of(SolverMethod.BRENT), tighter.getMethod());
        assertEquals(1e-9, tighter.getFunctionAccuracy());
        assertEquals(1e-5, tighter.getAccuracy());
        assertEquals(100, tighter.getMaxEvals());
        assertEquals(-0.1, tighter.getMinValue());
        assertEquals(0.2, tighter.getMaxValue());
    }

    @Test
    @DisplayName("A function accuracy that is not positive, and a null method, are refused")
    void invalidFunctionAccuracyAndMethod() {
        for (final double invalid : new double[] {0.0, -1e-6, Double.NaN}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new SolverConfig(1e-5, invalid, 20, -0.1, 0.2));
            assertTrue(e.getMessage().startsWith("functionAccuracy"), e.getMessage());
        }
        SolverConfig config = new SolverConfig(1e-5, 1e-6, 20, -0.1, 0.2);
        assertThrows(IllegalArgumentException.class, () -> config.withFunctionAccuracy(0.0));
        IllegalArgumentException nan = assertThrows(IllegalArgumentException.class,
            () -> new SolverConfig(Double.NaN, 20, -0.1, 0.2));
        assertTrue(nan.getMessage().startsWith("accuracy"), nan.getMessage());
        NullPointerException npe = assertThrows(NullPointerException.class,
            () -> new SolverConfig((SolverMethod) null, 1e-5, 1e-6, 20, -0.1, 0.2));
        assertEquals("method", npe.getMessage());
    }
}
