/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.solver;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.util.Preconditions;

/**
 * Configuration for a numerical solver (F-001 requirements R-26, design section 12.1).
 *
 * <p>A configuration sets:
 * <ul>
 *   <li>the accuracy on the variable, {@link #getAccuracy()};</li>
 *   <li>the accuracy on the residual, {@link #getFunctionAccuracy()}, in the units of the function solved;</li>
 *   <li>the most evaluations, {@link #getMaxEvals()};</li>
 *   <li>the bounds, {@link #getMinValue()} and {@link #getMaxValue()}, which are the bracket: the function must have
 *       opposite signs at them, or be zero at one, and the solve does not widen them;</li>
 *   <li>the method, {@link #getMethod()}, or none, which leaves the choice to the variable solved for.</li>
 * </ul>
 *
 * <p>A solve converges when the root is located within the accuracy on the variable and the residual is within the
 * accuracy on the function, both at once (R-27). A configuration made without a function accuracy has
 * {@code Double.POSITIVE_INFINITY}, which is no residual test.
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
     * Newton steps of {@link SolverMethod#NEWTON_BISECTION}, which may shrink the bracket by less than half. An
     * accuracy the solver cannot meet, one below the spacing of doubles near the root, then ends in a
     * {@link SolverException} ({@link SolverException.Reason#MAX_EVALUATIONS}) after 10,000 evaluations rather than
     * about 2<sup>31</sup>, as the constitution's bound on iterative methods requires.
     */
    public static final int DEFAULT_MAX_EVALS = 10_000;

    private final @Nullable SolverMethod method;
    private final double accuracy;
    private final double functionAccuracy;
    private final int maxEvals;
    private final double minValue;
    private final double maxValue;

    /**
     * Creates a configuration with a specified accuracy, at most {@link #DEFAULT_MAX_EVALS} (10,000) evaluations, and
     * no limit on the value of the result: the bounds are {@code -Double.MAX_VALUE} and {@code Double.MAX_VALUE}, so
     * a negative result is allowed. The default is enough for a bisection over those bounds to converge, and bounds a
     * solve whose accuracy cannot be met; {@link #DEFAULT_MAX_EVALS} says why. The solvers evaluate the function at
     * both bounds, so it must not be NaN there; a function that is, such as a yield's discount factor
     * {@code (1 + y)^-t}, needs explicit bounds. It has no function accuracy and no method.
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
     * yield's discount factor {@code (1 + y)^-t}, needs explicit bounds. It has no function accuracy and no method.
     *
     * @param accuracyArg the required accuracy for the result.
     * @param maxEvalsArg the maximum number of evaluation to perform before failing to solve.
     */
    public SolverConfig(final double accuracyArg, final int maxEvalsArg) {
        this(accuracyArg, maxEvalsArg, -Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /**
     * Creates a configuration with a specified accuracy and max evaluations and a range limit for the result. It has
     * no function accuracy and no method.
     *
     * @param accuracyArg the required accuracy for the result.
     * @param maxEvalsArg the maximum number of evaluation to perform before failing to solve.
     * @param minValueArg the minimum value for the result.
     * @param maxValueArg the maximum value for the result.
     */
    public SolverConfig(final double accuracyArg, final int maxEvalsArg, final double minValueArg,
        final double maxValueArg) {
        this(accuracyArg, Double.POSITIVE_INFINITY, maxEvalsArg, minValueArg, maxValueArg, null);
    }

    /**
     * Creates a configuration with an accuracy on the variable and on the residual, max evaluations and a range limit
     * for the result, and no method, which leaves the choice to the variable solved for.
     *
     * @param accuracyArg         the required accuracy for the result.
     * @param functionAccuracyArg the required accuracy on the residual, positive; {@code Double.POSITIVE_INFINITY}
     *                            is no residual test.
     * @param maxEvalsArg         the maximum number of evaluation to perform before failing to solve.
     * @param minValueArg         the minimum value for the result.
     * @param maxValueArg         the maximum value for the result.
     * @throws IllegalArgumentException if {@code accuracyArg} is NaN, {@code functionAccuracyArg} is not positive, or
     *     {@code maxEvalsArg} is negative.
     */
    public SolverConfig(final double accuracyArg, final double functionAccuracyArg, final int maxEvalsArg,
        final double minValueArg, final double maxValueArg) {
        this(accuracyArg, functionAccuracyArg, maxEvalsArg, minValueArg, maxValueArg, null);
    }

    /**
     * Creates a configuration with a method, an accuracy on the variable and on the residual, max evaluations and a
     * range limit for the result.
     *
     * @param methodArg           the method of the solve.
     * @param accuracyArg         the required accuracy for the result.
     * @param functionAccuracyArg the required accuracy on the residual, positive; {@code Double.POSITIVE_INFINITY}
     *                            is no residual test.
     * @param maxEvalsArg         the maximum number of evaluation to perform before failing to solve.
     * @param minValueArg         the minimum value for the result.
     * @param maxValueArg         the maximum value for the result.
     * @throws NullPointerException     if {@code methodArg} is null.
     * @throws IllegalArgumentException if {@code accuracyArg} is NaN, {@code functionAccuracyArg} is not positive, or
     *     {@code maxEvalsArg} is negative.
     */
    public SolverConfig(final SolverMethod methodArg, final double accuracyArg, final double functionAccuracyArg,
        final int maxEvalsArg, final double minValueArg, final double maxValueArg) {
        this(accuracyArg, functionAccuracyArg, maxEvalsArg, minValueArg, maxValueArg,
            Objects.requireNonNull(methodArg, "method"));
    }

    private SolverConfig(final double accuracyArg, final double functionAccuracyArg, final int maxEvalsArg,
        final double minValueArg, final double maxValueArg, final @Nullable SolverMethod methodArg) {
        Preconditions.notNegative(maxEvalsArg, "maxEvals");
        if (Double.isNaN(accuracyArg)) {
            throw new IllegalArgumentException("accuracy must not be NaN");
        }
        if (!(functionAccuracyArg > 0.0)) {
            throw new IllegalArgumentException("functionAccuracy must be positive: " + functionAccuracyArg);
        }
        this.method = methodArg;
        this.accuracy = Math.abs(accuracyArg);
        this.functionAccuracy = functionAccuracyArg;
        this.maxEvals = maxEvalsArg;
        this.minValue = minValueArg;
        this.maxValue = maxValueArg;
    }

    /**
     * Gets the method of the solve, if the configuration sets one. Empty leaves the choice to the variable solved for
     * (F-001 design section 12.4).
     *
     * @return the method, or empty.
     */
    public final Optional<SolverMethod> getMethod() {
        return Optional.ofNullable(method);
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
     * Gets the accuracy on the residual: a solve converges only where the function's value is no larger than this in
     * magnitude. It is in the units of the function solved, such as a present value per 100 of face for a yield.
     *
     * @return the function accuracy; {@code Double.POSITIVE_INFINITY} is no residual test.
     */
    public final double getFunctionAccuracy() {
        return functionAccuracy;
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

    /**
     * Returns a configuration like this one with the residual's accuracy given. The method, the accuracy on the
     * variable, the evaluations and the bounds are this one's.
     *
     * @param functionAccuracyArg the required accuracy on the residual, positive.
     * @return the configuration.
     * @throws IllegalArgumentException if {@code functionAccuracyArg} is not positive.
     */
    public final SolverConfig withFunctionAccuracy(final double functionAccuracyArg) {
        return new SolverConfig(accuracy, functionAccuracyArg, maxEvals, minValue, maxValue, method);
    }
}
