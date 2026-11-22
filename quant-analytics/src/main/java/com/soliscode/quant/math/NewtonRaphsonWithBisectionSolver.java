/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math;

import java.util.Objects;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverException.Reason;

/// [com.soliscode.quant.math.solver.SolverMethod#NEWTON_BISECTION]: Newton's method kept inside a bracket,
/// bisecting where a Newton step would leave it or would not converge fast enough, on primitives (F-001 design section
/// 12.3). This is the method of `rtsafe` in W. H. Press et al., *Numerical Recipes*, 3rd ed., Cambridge University
/// Press, 2007, section 9.4.
///
/// The interval `[min, max]` is the bracket: the function must have opposite signs at its two ends, or be zero at
/// one of them. The solver does not widen it. Each point the solver evaluates becomes the lower or upper end of the
/// bracket, by the sign of the function there, so the bracket always holds a root and only shrinks (#8). From each
/// point the solver takes the Newton step when:
/// - the derivative's magnitude is at least the accuracy on the variable;
/// - the step lands strictly inside the bracket;
/// - and the point's residual is no more than half the previous point's, so that Newton is converging;
///
/// and bisects the bracket otherwise. A start value not strictly inside the interval is replaced by its midpoint. The
/// midpoint is computed as `0.5 * a + 0.5 * b`, which does not overflow for any finite bounds, so the interval may span
/// every finite double.
///
/// The solver stops at the first point it evaluates that is accepted by R-27's two-part test: the root is located
/// within the accuracy (the step to the point is within it, or the function is exactly zero there, or the bracket is
/// no wider than it), and the residual |f(x)| is within the configuration's function accuracy. It returns that point,
/// an end of the interval where the function is zero there. Once the bracket is no wider than the accuracy, its other
/// end, evaluated earlier, is accepted too if its residual is within the function accuracy.
///
/// Each evaluation counts toward the configuration's most evaluations: the two ends, and each point with its
/// derivative. When it does not converge it throws a [SolverException], and never returns an estimate:
/// - [Reason#NO_BRACKET] when the function has the same sign at both ends;
/// - [Reason#NOT_FINITE] when the function is NaN at a point, an end included, or infinite inside the interval. An
///   infinite value at an end still gives its sign;
/// - [Reason#MAX_EVALUATIONS] when the evaluations run out before it converges. An accuracy below the spacing of
///   doubles near the root, with a residual that cannot be met, ends here.
///
/// The solver holds no state; it is safe to use from several threads.
public final class NewtonRaphsonWithBisectionSolver {

    private NewtonRaphsonWithBisectionSolver() {
    }

    /// Solves `f(x) = 0` within the configuration's bounds.
    ///
    /// @param variable the name of the variable solved for, for a failure's message.
    /// @param function the function, with its derivative.
    /// @param config   the accuracies and the most evaluations; its bounds are the bracket.
    /// @param start    the first point inside the bracket to evaluate.
    /// @return the root.
    /// @throws IllegalArgumentException if the bounds are not an interval, `min < max`.
    /// @throws SolverException          if the solve does not converge.
    public static double solve(final String variable, final DifferentiableFunction function,
            final SolverConfig config, final double start) {
        return solve(variable, function, config, config.getMinValue(), config.getMaxValue(), start);
    }

    /// Solves `f(x) = 0` within a bracket given in place of the configuration's bounds.
    ///
    /// @param variable the name of the variable solved for, for a failure's message.
    /// @param function the function, with its derivative.
    /// @param config   the accuracies and the most evaluations; its bounds are not used.
    /// @param min      the lower end of the bracket.
    /// @param max      the upper end of the bracket.
    /// @param start    the first point inside the bracket to evaluate.
    /// @return the root.
    /// @throws IllegalArgumentException if `min < max` does not hold.
    /// @throws SolverException          if the solve does not converge.
    public static double solve(final String variable, final DifferentiableFunction function,
            final SolverConfig config, final double min, final double max, final double start) {
        return solve(variable, function, config, min, max, start, new double[1]);
    }

    /// Solves `f(x) = 0` within a bracket given in place of the configuration's bounds, with an array of the caller's
    /// for the derivative, so that a solve allocates nothing (F-001 design section 14.1). The solver writes the
    /// derivative at each point into its first element; the caller must not share the array with another solve that
    /// runs at the same time.
    ///
    /// @param variable   the name of the variable solved for, for a failure's message.
    /// @param function   the function, with its derivative.
    /// @param config     the accuracies and the most evaluations; its bounds are not used.
    /// @param min        the lower end of the bracket.
    /// @param max        the upper end of the bracket.
    /// @param start      the first point inside the bracket to evaluate.
    /// @param derivative an array of at least one element, for the derivative at each point.
    /// @return the root.
    /// @throws IllegalArgumentException if `min < max` does not hold, or `derivative` is empty.
    /// @throws SolverException          if the solve does not converge.
    public static double solve(final String variable, final DifferentiableFunction function,
            final SolverConfig config, final double min, final double max, final double start,
            final double[] derivative) {
        Objects.requireNonNull(variable, "variable");
        Objects.requireNonNull(function, "function");
        Objects.requireNonNull(config, "config");
        if (!(min < max)) {
            throw new IllegalArgumentException("min must be below max: [" + min + ", " + max + "]");
        }
        if (Objects.requireNonNull(derivative, "derivative").length < 1) {
            throw new IllegalArgumentException("derivative must have at least one element");
        }
        final int maxEvals = config.getMaxEvals();
        int evaluations = 0;
        requireEvaluation(variable, min, max, evaluations, maxEvals);
        final double yMin = atBound(variable, function.value(min), min, max, ++evaluations);
        if (yMin == 0.0) {
            return min;
        }
        requireEvaluation(variable, min, max, evaluations, maxEvals);
        final double yMax = atBound(variable, function.value(max), min, max, ++evaluations);
        if (yMax == 0.0) {
            return max;
        }
        // Signs are compared, not multiplied: a product of two tiny values can underflow to zero.
        if ((yMin < 0.0) == (yMax < 0.0)) {
            throw new SolverException(Reason.NO_BRACKET, variable, min, max, evaluations,
                    "f(" + min + ") = " + yMin + " and f(" + max + ") = " + yMax + " have the same sign");
        }

        // The ends may already locate the root, the interval being no wider than the accuracy.
        final double end = Convergence.acceptedEnd(min, yMin, max, yMax, config.getAccuracy(),
                config.getFunctionAccuracy());
        if (!Double.isNaN(end)) {
            return end;
        }
        return iterate(variable, function, config, evaluations, min, yMin, max, yMax,
                Convergence.start(start, min, max), derivative);
    }

    /// The iteration from a first point inside a bracket whose ends have opposite signs and are not accepted.
    private static double iterate(final String variable, final DifferentiableFunction function,
            final SolverConfig config, final int endEvaluations, final double min, final double yMin,
            final double max, final double yMax, final double first, final double[] derivative) {
        final double accuracy = config.getAccuracy();
        final double functionAccuracy = config.getFunctionAccuracy();
        final int maxEvals = config.getMaxEvals();
        final boolean negativeAtMin = yMin < 0.0;
        int evaluations = endEvaluations;
        double lower = min;
        double upper = max;
        double atLower = yMin;
        double atUpper = yMax;
        double x = first;
        double previous = Double.NaN;
        double previousResidual = Double.POSITIVE_INFINITY;
        while (true) {
            requireEvaluation(variable, lower, upper, evaluations, maxEvals);
            final double value = function.valueAndDerivative(x, derivative);
            evaluations++;
            if (!Double.isFinite(value)) {
                throw new SolverException(Reason.NOT_FINITE, variable, lower, upper, evaluations,
                        "f(" + x + ") = " + value);
            }
            if (value == 0.0) {
                return x;
            }
            // The point just evaluated becomes the end on its own side of the root.
            if ((value < 0.0) == negativeAtMin) {
                lower = x;
                atLower = value;
            } else {
                upper = x;
                atUpper = value;
            }
            if (Convergence.accepted(x, previous, value, lower, upper, accuracy, functionAccuracy)) {
                return x;
            }
            // Once the bracket is within the accuracy it locates its other end too, evaluated before it shrank. x, one
            // of the two ends, was not accepted with its step tested, so it is not accepted without it either.
            final double other = Convergence.firstAccepted(lower, atLower, upper, atUpper, lower, upper, accuracy,
                    functionAccuracy);
            if (!Double.isNaN(other)) {
                return other;
            }

            final double residual = Math.abs(value);
            final boolean converging = residual <= 0.5 * previousResidual;
            previous = x;
            previousResidual = residual;
            x = next(x, value, derivative[0], lower, upper, accuracy, converging);
        }
    }

    /// Returns the next point: the Newton step from x when the slope is at least the accuracy, the step lands strictly
    /// inside the bracket and Newton is converging, else the bracket's midpoint.
    private static double next(final double x, final double value, final double slope, final double lower,
            final double upper, final double accuracy, final boolean converging) {
        final double newton = x - value / slope;
        if (Math.abs(slope) >= accuracy && newton > lower && newton < upper && converging) {
            return newton;
        }
        return Convergence.midpoint(lower, upper);
    }

    /// Returns a value at an end of the interval, refusing NaN, whose sign cannot place the end on either side of the
    /// root. An infinite value gives its sign.
    private static double atBound(final String variable, final double value, final double min, final double max,
            final int evaluations) {
        if (Double.isNaN(value)) {
            throw new SolverException(Reason.NOT_FINITE, variable, min, max, evaluations,
                    "the function is NaN at an end of the interval");
        }
        return value;
    }

    /// Refuses another evaluation once the most allowed have been made.
    private static void requireEvaluation(final String variable, final double lower, final double upper,
            final int evaluations, final int maxEvals) {
        if (evaluations >= maxEvals) {
            throw new SolverException(Reason.MAX_EVALUATIONS, variable, lower, upper, evaluations,
                    "the evaluations ran out at " + maxEvals);
        }
    }
}
