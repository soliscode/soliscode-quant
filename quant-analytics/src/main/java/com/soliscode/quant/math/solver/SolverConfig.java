package com.soliscode.quant.math.solver;

import com.soliscode.common.core.util.Preconditions;

/**
 * Configuration for a numerical solver.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class SolverConfig {

    /**
     * The maximum number of evaluations that {@link #SolverConfig(double)} sets: 10,000.
     *
     * <p>A bisection over the widest bounds, {@code -Double.MAX_VALUE} to {@code Double.MAX_VALUE}, halves a bracket
     * just under 2<sup>1025</sup> wide down to the spacing of doubles near zero, {@code Double.MIN_VALUE} =
     * 2<sup>-1074</sup>: about 2,100 halvings, each one evaluation. The default allows that and leaves room for the
     * Newton steps of {@link NewtonRaphsonWithBisectionSolver}, which may shrink the bracket by less than half. An
     * accuracy the solver cannot meet, one below the spacing of doubles near the root, then ends in a
     * {@code MathIllegalStateException} (specifier {@code MAX_COUNT_EXCEEDED}) after 10,000 evaluations rather than
     * about 2<sup>31</sup>, as the constitution's bound on iterative methods requires.
     */
    public static final int DEFAULT_MAX_EVALS = 10_000;

    private final double accuracy;
    private final int maxEvals;
    private final double minValue;
    private final double maxValue;

    /**
     * Creates a configuration with a specified accuracy, at most {@link #DEFAULT_MAX_EVALS} (10,000) evaluations, and
     * no limit on the value of the result: the bounds are {@code -Double.MAX_VALUE} and {@code Double.MAX_VALUE}, so
     * a negative result is allowed. The default is enough for a bisection over those bounds to converge, and bounds a
     * solve whose accuracy cannot be met; {@link #DEFAULT_MAX_EVALS} says why. The solvers evaluate the function at
     * both bounds, so it must not be NaN there; a function that is, such as a yield's discount factor
     * {@code (1 + y)^-t}, needs explicit bounds.
     *
     * @param accuracyArg the required accuracy for the result.
     */
    public SolverConfig(final double accuracyArg) {
        this(accuracyArg, DEFAULT_MAX_EVALS, -Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /**
     * Creates a configuration with a specified accuracy and max evaluations, but no limit on the value of the result:
     * the bounds are {@code -Double.MAX_VALUE} and {@code Double.MAX_VALUE}, so a negative result is allowed. The
     * solvers evaluate the function at both bounds, so it must not be NaN there; a function that is, such as a
     * yield's discount factor {@code (1 + y)^-t}, needs explicit bounds.
     *
     * @param accuracyArg the required accuracy for the result.
     * @param maxEvalsArg the maximum number of evaluation to perform before failing to solve.
     */
    public SolverConfig(final double accuracyArg, final int maxEvalsArg) {
        this(accuracyArg, maxEvalsArg, -Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /**
     * Creates a configuration with a specified accuracy and max evaluations and a range limit for the result.
     *
     * @param accuracyArg the required accuracy for the result.
     * @param maxEvalsArg the maximum number of evaluation to perform before failing to solve.
     * @param minValueArg the minimum value for the result.
     * @param maxValueArg the maximum value for the result.
     */
    public SolverConfig(final double accuracyArg, final int maxEvalsArg, final double minValueArg,
        final double maxValueArg) {
        Preconditions.notNegative(maxEvalsArg);
        this.accuracy = Math.abs(accuracyArg);
        this.maxEvals = maxEvalsArg;
        this.minValue = minValueArg;
        this.maxValue = maxValueArg;
    }

    /**
     * Gets the accuracy for the configuration.
     *
     * @return the accuracy.
     */
    public final double getAccuracy() {
        return accuracy;
    }

    /**
     * Gets the maximum allowed evaluations for the configuration.
     *
     * @return the maximum evaluations.
     */
    public final int getMaxEvals() {
        return maxEvals;
    }

    /**
     * Gets the minimum allowed value for the configuration.
     *
     * @return the minimum value for the result.
     */
    public final double getMinValue() {
        return minValue;
    }

    /**
     * Gets the maximum allowed value for the configuration.
     *
     * @return the maximum value for the result.
     */
    public final double getMaxValue() {
        return maxValue;
    }
}
