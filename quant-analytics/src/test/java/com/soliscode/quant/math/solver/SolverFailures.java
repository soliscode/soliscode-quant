/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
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
