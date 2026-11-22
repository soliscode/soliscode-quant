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
        Objects.requireNonNull(variable, "variable");
        Objects.requireNonNull(function, "function");
        Objects.requireNonNull(config, "config");
        if (!(min < max)) {
            throw new IllegalArgumentException("min must be below max: [" + min + ", " + max + "]");
        }
        final double accuracy = config.getAccuracy();
        final double functionAccuracy = config.getFunctionAccuracy();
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
        final boolean negativeAtMin = yMin < 0.0;
        if (negativeAtMin == (yMax < 0.0)) {
            throw new SolverException(Reason.NO_BRACKET, variable, min, max, evaluations,
                    "f(" + min + ") = " + yMin + " and f(" + max + ") = " + yMax + " have the same sign");
        }

        // The ends may already locate the root, the interval being no wider than the accuracy: the one with the
        // smaller residual is tried first.
        final boolean minFirst = Math.abs(yMin) <= Math.abs(yMax);
        final double first = minFirst ? min : max;
        final double second = minFirst ? max : min;
        if (Convergence.accepted(first, Double.NaN, minFirst ? yMin : yMax, min, max, accuracy, functionAccuracy)) {
            return first;
        }
        if (Convergence.accepted(second, Double.NaN, minFirst ? yMax : yMin, min, max, accuracy, functionAccuracy)) {
            return second;
        }
        double lower = min;
        double upper = max;
        double atLower = yMin;
        double atUpper = yMax;
        double x = start > min && start < max ? start : Convergence.midpoint(min, max);
        double previous = Double.NaN;
        double previousResidual = Double.POSITIVE_INFINITY;
        final double[] derivative = new double[1];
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
            // Once the bracket is within the accuracy it locates its other end too, evaluated before it shrank.
            final double other = x == lower ? upper : lower;
            final double atOther = x == lower ? atUpper : atLower;
            if (Convergence.accepted(other, Double.NaN, atOther, lower, upper, accuracy, functionAccuracy)) {
                return other;
            }

            final double residual = Math.abs(value);
            final double slope = derivative[0];
            final double newton = x - value / slope;
            final boolean converging = residual <= 0.5 * previousResidual;
            previous = x;
            previousResidual = residual;
            if (Math.abs(slope) >= accuracy && newton > lower && newton < upper && converging) {
                x = newton;
            } else {
                x = Convergence.midpoint(lower, upper);
            }
        }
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
