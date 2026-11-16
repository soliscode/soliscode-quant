package com.soliscode.quant.math.solver;

import org.hipparchus.analysis.differentiation.Derivative;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;
import org.hipparchus.exception.MathIllegalStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.soliscode.quant.math.solver.SolverFailures.tooManyEvaluations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
            public <T extends Derivative<T>> T value(final T x) {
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

    /// A step function, -1 at and below `x` and 1 above, so the solver's root lies between `x` and the next double
    /// above it. Its derivative is zero, so the solver bisects at every step. It counts its evaluations and fails the
    /// test after `limit`, so a solve with no bound on its evaluations ends.
    private static final class Step implements UnivariateDifferentiableFunction {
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
        public <T extends Derivative<T>> T value(final T at) {
            return at.compose(count(at.getValue()), 0.0);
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
        tooManyEvaluations(assertThrows(MathIllegalStateException.class, () -> solve(new SolverConfig(1e-20), f)));
        assertEquals(SolverConfig.DEFAULT_MAX_EVALS, f.evaluations);
    }

    @Test
    @DisplayName("The default limit lets bisection over every finite double converge to the spacing near zero")
    public void testDefaultLimitAllowsWidestBisection() {
        // From the start of zero the bracket is [0, Double.MAX_VALUE], just under 2^1024 wide. Halving it to the
        // spacing of the subnormals, Double.MIN_VALUE = 2^-1074, takes 1024 + 1074 = 2098 bisections, each one
        // evaluation, after the two ends and the start: 2101 evaluations, within the default.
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
}
