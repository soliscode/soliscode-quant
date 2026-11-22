/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math;

/// The stop that every solve applies (F-001 requirements R-27, design section 12.2): a point is accepted when its
/// root is located within the accuracy on the variable and its residual is within the accuracy on the function, both
/// at once. A small residual alone is never enough, since near a flat root it holds far from the root; and a narrow
/// bracket that does not hold the point is no proof of its location either.
final class Convergence {

    private Convergence() {
    }

    /// Whether a point is accepted.
    ///
    /// @param x                the point.
    /// @param previous         the point evaluated before it, or NaN if there is none or the step is not to be
    ///                         tested.
    /// @param value            f(x).
    /// @param lower            the lower end of the tightest sign-change bracket evaluated, or NaN if none holds x.
    /// @param upper            its upper end, or NaN.
    /// @param accuracy         the accuracy on the variable.
    /// @param functionAccuracy the accuracy on the residual; infinite is no residual test.
    /// @return `true` if x is located within the accuracy and its residual is within the function accuracy.
    static boolean accepted(final double x, final double previous, final double value, final double lower,
            final double upper, final double accuracy, final double functionAccuracy) {
        return located(x, previous, value, lower, upper, accuracy) && Math.abs(value) <= functionAccuracy;
    }

    /// Whether a point is located within the accuracy: its last step is within it, or f is exactly zero there, or a
    /// sign-change bracket no wider than the accuracy holds it. A step of zero is no step: a bisection between two
    /// adjacent doubles gives back one of them, and that locates the point no better than the bracket does.
    ///
    /// @param x        the point.
    /// @param previous the point evaluated before it, or NaN if there is none or the step is not to be tested.
    /// @param value    f(x).
    /// @param lower    the lower end of the tightest sign-change bracket evaluated, or NaN if none holds x.
    /// @param upper    its upper end, or NaN.
    /// @param accuracy the accuracy on the variable.
    /// @return `true` if x is located.
    static boolean located(final double x, final double previous, final double value, final double lower,
            final double upper, final double accuracy) {
        return value == 0.0 || (x != previous && Math.abs(x - previous) <= accuracy)
                || (x >= lower && x <= upper && upper - lower <= accuracy);
    }

    /// Returns the first of two evaluated points that a sign-change bracket accepts, with no step tested: `first` if
    /// it is accepted, else `second` if it is, else NaN.
    ///
    /// @param first            the point tried first.
    /// @param atFirst          f(first).
    /// @param second           the point tried second.
    /// @param atSecond         f(second).
    /// @param lower            the lower end of the bracket.
    /// @param upper            its upper end.
    /// @param accuracy         the accuracy on the variable.
    /// @param functionAccuracy the accuracy on the residual.
    /// @return the point accepted, or NaN if neither is.
    static double firstAccepted(final double first, final double atFirst, final double second, final double atSecond,
            final double lower, final double upper, final double accuracy, final double functionAccuracy) {
        if (accepted(first, Double.NaN, atFirst, lower, upper, accuracy, functionAccuracy)) {
            return first;
        }
        if (accepted(second, Double.NaN, atSecond, lower, upper, accuracy, functionAccuracy)) {
            return second;
        }
        return Double.NaN;
    }

    /// Returns the end of an interval accepted before a solve starts, the interval being no wider than the accuracy:
    /// the end with the smaller residual is tried first.
    ///
    /// @param min              the lower end.
    /// @param yMin             f(min).
    /// @param max              the upper end.
    /// @param yMax             f(max).
    /// @param accuracy         the accuracy on the variable.
    /// @param functionAccuracy the accuracy on the residual.
    /// @return the end accepted, or NaN if neither is.
    static double acceptedEnd(final double min, final double yMin, final double max, final double yMax,
            final double accuracy, final double functionAccuracy) {
        return Math.abs(yMin) <= Math.abs(yMax)
                ? firstAccepted(min, yMin, max, yMax, min, max, accuracy, functionAccuracy)
                : firstAccepted(max, yMax, min, yMin, min, max, accuracy, functionAccuracy);
    }

    /// Returns the first point of a solve: the start if it is strictly inside the interval, else the interval's
    /// midpoint.
    ///
    /// @param start the start the caller gave.
    /// @param min   the lower end of the interval.
    /// @param max   its upper end.
    /// @return the first point.
    static double start(final double start, final double min, final double max) {
        return start > min && start < max ? start : midpoint(min, max);
    }

    /// Returns the midpoint of two finite values without overflow. `(a + b) / 2` overflows to infinity when both are
    /// above `Double.MAX_VALUE / 2`.
    ///
    /// @param a one value.
    /// @param b the other value.
    /// @return their midpoint.
    static double midpoint(final double a, final double b) {
        return 0.5 * a + 0.5 * b;
    }
}
