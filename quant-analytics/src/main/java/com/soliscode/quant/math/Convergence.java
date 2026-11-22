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
