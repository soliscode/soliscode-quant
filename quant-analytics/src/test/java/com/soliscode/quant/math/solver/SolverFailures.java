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
package com.soliscode.quant.math.solver;

import static org.assertj.core.api.Assertions.assertThat;

/// Assertions on the failures the solvers throw: a [SolverException], told apart by its [SolverException.Reason]
/// (F-001 requirements R-28), or an `IllegalArgumentException` for bounds that are not an interval. Each takes the
/// exception a test caught, for AssertJ's `satisfies` or around JUnit's `assertThrows`.
public final class SolverFailures {

    private SolverFailures() {
    }

    /// Asserts that the interval given does not bracket a root.
    ///
    /// @param thrown the exception caught
    public static void notBracketing(final Throwable thrown) {
        assertReason(thrown, SolverException.Reason.NO_BRACKET);
    }

    /// Asserts that the evaluations ran out.
    ///
    /// @param thrown the exception caught
    public static void tooManyEvaluations(final Throwable thrown) {
        assertReason(thrown, SolverException.Reason.MAX_EVALUATIONS);
    }

    /// Asserts that the function's value was not finite.
    ///
    /// @param thrown the exception caught
    public static void notFinite(final Throwable thrown) {
        assertReason(thrown, SolverException.Reason.NOT_FINITE);
    }

    /// Asserts that the bounds given are not an interval.
    ///
    /// @param thrown the exception caught
    public static void notAnInterval(final Throwable thrown) {
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("min must be below max");
    }

    private static void assertReason(final Throwable thrown, final SolverException.Reason reason) {
        assertThat(thrown).isInstanceOf(SolverException.class);
        assertThat(((SolverException) thrown).getReason()).isEqualTo(reason);
    }
}
