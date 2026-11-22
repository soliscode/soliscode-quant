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

import java.io.Serial;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

import org.hipparchus.analysis.UnivariateFunction;
import org.hipparchus.analysis.solvers.BrentSolver;
import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalArgumentException;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverException.Reason;

/// [com.soliscode.quant.math.solver.SolverMethod#BRENT]: Hipparchus's `BrentSolver`, wrapped so that it keeps
/// R-27's contract (F-001 design section 12.3). Brent's method is R. P. Brent, *Algorithms for Minimization without
/// Derivatives*, Prentice-Hall, 1973, chapter 4; it needs no derivative.
///
/// The wrapper:
/// - evaluates the two ends of the interval first, and refuses them with [Reason#NO_BRACKET] when the function has
///   the same sign at both, as [NewtonRaphsonWithBisectionSolver] does; it does not widen the interval;
/// - records each point it evaluates, and keeps the tightest pair of points with a sign change, since `BrentSolver`
///   returns only a root;
/// - applies R-27's stop itself, to the points it recorded, with one predicate for its return and for its bisection
///   fallback. A point is accepted when its root is located within the accuracy (f is exactly zero there, or the
///   recorded sign-change pair that holds it is no wider than the accuracy) and its residual is within the function
///   accuracy; once the pair is that narrow, either of its ends whose residual is within the function accuracy is
///   accepted. The last step is not a test of location here: when its interpolation stalls `BrentSolver` steps by
///   its own tolerance, so two points within the accuracy of each other can lie far from the root;
/// - returns the first point accepted, stopping `BrentSolver` there. If `BrentSolver` stops with no point accepted,
///   it goes on by bisection within the recorded pair until a point is, each bisection halving the pair, so the
///   location test is met once the pair is no wider than the accuracy;
/// - goes on by that bisection too if `BrentSolver` asks for a point outside the interval, or not finite, as its
///   midpoint, which subtracts the ends before halving them, can overflow on the widest bounds;
/// - uses one budget, the configuration's most evaluations, for the ends, `BrentSolver`'s points and the bisections,
///   and throws [Reason#MAX_EVALUATIONS] when it runs out with no point accepted;
/// - throws [Reason#NOT_FINITE] for a NaN at any point, or an infinite value inside the interval. An infinite value
///   at an end still gives its sign.
///
/// A small residual alone is never enough: near a flat root it can hold far from the root. So an exact root reached
/// on a long step is kept, and a near-zero residual far from the root is not.
///
/// The solver holds no state between solves; it is safe to use from several threads.
public final class BrentRootSolver {

    /// `BrentSolver`'s relative accuracy, the spacing of doubles near the root, so that the configuration's absolute
    /// accuracy governs its stop. Its absolute accuracy is half the configuration's: it stops once its bracket's
    /// half-width is within that, so the bracket is then no wider than the configuration's accuracy.
    private static final double RELATIVE_ACCURACY = 1e-15;

    private BrentRootSolver() {
    }

    /// Solves `f(x) = 0` within the configuration's bounds.
    ///
    /// @param variable the name of the variable solved for, for a failure's message.
    /// @param function the function.
    /// @param config   the accuracies and the most evaluations; its bounds are the bracket.
    /// @param start    the first point inside the bracket to evaluate.
    /// @return the root.
    /// @throws IllegalArgumentException if the bounds are not an interval, `min < max`.
    /// @throws SolverException          if the solve does not converge.
    public static double solve(final String variable, final DoubleUnaryOperator function, final SolverConfig config,
            final double start) {
        return solve(variable, function, config, config.getMinValue(), config.getMaxValue(), start);
    }

    /// Solves `f(x) = 0` within a bracket given in place of the configuration's bounds.
    ///
    /// @param variable the name of the variable solved for, for a failure's message.
    /// @param function the function.
    /// @param config   the accuracies and the most evaluations; its bounds are not used.
    /// @param min      the lower end of the bracket.
    /// @param max      the upper end of the bracket.
    /// @param start    the first point inside the bracket to evaluate.
    /// @return the root.
    /// @throws IllegalArgumentException if `min < max` does not hold.
    /// @throws SolverException          if the solve does not converge.
    public static double solve(final String variable, final DoubleUnaryOperator function, final SolverConfig config,
            final double min, final double max, final double start) {
        Objects.requireNonNull(variable, "variable");
        Objects.requireNonNull(function, "function");
        Objects.requireNonNull(config, "config");
        if (!(min < max)) {
            throw new IllegalArgumentException("min must be below max: [" + min + ", " + max + "]");
        }
        final Recorder recorder = new Recorder(variable, function, config, min, max);
        final double yMin = recorder.evaluateEnd(min);
        if (yMin == 0.0) {
            return min;
        }
        final double yMax = recorder.evaluateEnd(max);
        if (yMax == 0.0) {
            return max;
        }
        if ((yMin < 0.0) == (yMax < 0.0)) {
            throw new SolverException(Reason.NO_BRACKET, variable, min, max, recorder.evaluations,
                    "f(" + min + ") = " + yMin + " and f(" + max + ") = " + yMax + " have the same sign");
        }
        recorder.bracket(yMin);
        // The ends may already locate the root, the interval being no wider than the accuracy: the one with the
        // smaller residual is tried first.
        final boolean minFirst = Math.abs(yMin) <= Math.abs(yMax);
        final double first = minFirst ? min : max;
        final double second = minFirst ? max : min;
        if (Convergence.accepted(first, Double.NaN, minFirst ? yMin : yMax, min, max, config.getAccuracy(),
                config.getFunctionAccuracy())) {
            return first;
        }
        if (Convergence.accepted(second, Double.NaN, minFirst ? yMax : yMin, min, max, config.getAccuracy(),
                config.getFunctionAccuracy())) {
            return second;
        }

        final double initial = start > min && start < max ? start : Convergence.midpoint(min, max);
        try {
            // Bounds with no double between them leave BrentSolver no interval; the bisection below takes them.
            if (initial > min && initial < max) {
                new BrentSolver(RELATIVE_ACCURACY, config.getAccuracy() / 2.0, 0.0)
                        .solve(Integer.MAX_VALUE, recorder, min, max, initial);
            }
        } catch (final Accepted ignored) {
            return recorder.accepted;
        } catch (final Abandoned ignored) {
            // BrentSolver's own midpoint, a - b halved, can overflow on the widest bounds: the bisection below,
            // whose midpoint does not, goes on from the pair recorded.
        } catch (final MathIllegalArgumentException e) {
            if (e.getSpecifier() != LocalizedCoreFormats.NOT_BRACKETING_INTERVAL) {
                throw e;
            }
            // A product of two tiny values that underflows to zero hides the sign change from BrentSolver; the
            // bisection below finds the root within the recorded pair instead.
        }
        // Each bisection is counted and tested, an end of the pair included: where the pair is two adjacent doubles
        // and the midpoint rounds onto one, the evaluations run out unless the pair locates the root.
        try {
            while (true) {
                recorder.record(Convergence.midpoint(recorder.lower, recorder.upper));
            }
        } catch (final Accepted ignored) {
            return recorder.accepted;
        }
    }

    /// Thrown by the recorder when `BrentSolver` asks for a point outside the interval, or not finite.
    private static final class Abandoned extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        Abandoned() {
            super("abandoned", null, false, false);
        }
    }

    /// Thrown by the recorder at the first point accepted, to stop `BrentSolver`, which has no other way to be told.
    private static final class Accepted extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        Accepted() {
            super("accepted", null, false, false);
        }
    }

    /// The function as `BrentSolver` sees it: each evaluation counted against the budget, refused if not finite,
    /// recorded, and tested by R-27's predicate. The ends are evaluated once, before `BrentSolver` starts, and given
    /// back from what was recorded.
    private static final class Recorder implements UnivariateFunction {

        private final String variable;
        private final DoubleUnaryOperator function;
        private final double accuracy;
        private final double functionAccuracy;
        private final int maxEvals;
        private final double min;
        private final double max;
        private double yMin = Double.NaN;
        private double yMax = Double.NaN;
        private int evaluations;
        private boolean negativeAtLower;
        private double lower;
        private double upper;
        private double atLower;
        private double atUpper;
        private double accepted = Double.NaN;

        Recorder(final String variableArg, final DoubleUnaryOperator functionArg, final SolverConfig config,
                final double minArg, final double maxArg) {
            this.variable = variableArg;
            this.function = functionArg;
            this.accuracy = config.getAccuracy();
            this.functionAccuracy = config.getFunctionAccuracy();
            this.maxEvals = config.getMaxEvals();
            this.min = minArg;
            this.max = maxArg;
            this.lower = minArg;
            this.upper = maxArg;
        }

        /// Evaluates an end of the interval, refusing NaN.
        double evaluateEnd(final double x) {
            final double y = count(x);
            if (Double.isNaN(y)) {
                throw new SolverException(Reason.NOT_FINITE, variable, min, max, evaluations,
                        "the function is NaN at an end of the interval");
            }
            if (x == min) {
                yMin = y;
            } else {
                yMax = y;
            }
            return y;
        }

        /// Starts the sign-change pair at the interval's ends.
        void bracket(final double atMin) {
            negativeAtLower = atMin < 0.0;
            atLower = yMin;
            atUpper = yMax;
        }

        @Override
        public double value(final double x) {
            if (x == min && !Double.isNaN(yMin)) {
                return yMin;
            }
            if (x == max && !Double.isNaN(yMax)) {
                return yMax;
            }
            if (!(x > min && x < max)) {
                throw new Abandoned();
            }
            return record(x);
        }

        /// Evaluates a point, counted against the budget, refused if not finite, recorded in the pair, and tested.
        double record(final double x) {
            final double y = count(x);
            if (!Double.isFinite(y)) {
                throw new SolverException(Reason.NOT_FINITE, variable, lower, upper, evaluations,
                        "f(" + x + ") = " + y);
            }
            if (x > lower && x < upper && y != 0.0) {
                if ((y < 0.0) == negativeAtLower) {
                    lower = x;
                    atLower = y;
                } else {
                    upper = x;
                    atUpper = y;
                }
            }
            final boolean held = x >= lower && x <= upper;
            // No previous point: Brent's last step is no proof of location (the class description says why).
            if (Convergence.accepted(x, Double.NaN, y, held ? lower : Double.NaN, held ? upper : Double.NaN,
                    accuracy, functionAccuracy)) {
                accepted = x;
                throw new Accepted();
            }
            // Once the pair is within the accuracy it locates both its ends, the other evaluated before it shrank.
            if (held && Convergence.accepted(lower, Double.NaN, atLower, lower, upper, accuracy, functionAccuracy)) {
                accepted = lower;
                throw new Accepted();
            }
            if (held && Convergence.accepted(upper, Double.NaN, atUpper, lower, upper, accuracy, functionAccuracy)) {
                accepted = upper;
                throw new Accepted();
            }
            return y;
        }

        private double count(final double x) {
            if (evaluations >= maxEvals) {
                throw new SolverException(Reason.MAX_EVALUATIONS, variable, lower, upper, evaluations,
                        "the evaluations ran out at " + maxEvals);
            }
            evaluations++;
            return function.applyAsDouble(x);
        }
    }
}
