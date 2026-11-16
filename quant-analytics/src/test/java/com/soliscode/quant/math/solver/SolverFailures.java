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

import org.hipparchus.exception.Localizable;
import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalArgumentException;
import org.hipparchus.exception.MathIllegalStateException;
import org.hipparchus.exception.MathRuntimeException;

import static org.assertj.core.api.Assertions.assertThat;

/// Assertions on the failures the solvers throw: Hipparchus's `MathIllegalArgumentException` or
/// `MathIllegalStateException`, told apart by their `LocalizedCoreFormats` specifier. Each takes the exception a test
/// caught, for AssertJ's `satisfies` or around JUnit's `assertThrows`.
public final class SolverFailures {

    private SolverFailures() {
    }

    /// Asserts that the interval given does not bracket a root.
    ///
    /// @param thrown the exception caught
    public static void notBracketing(final Throwable thrown) {
        assertSpecifier(thrown, MathIllegalArgumentException.class, LocalizedCoreFormats.NOT_BRACKETING_INTERVAL);
    }

    /// Asserts that the evaluations ran out.
    ///
    /// @param thrown the exception caught
    public static void tooManyEvaluations(final Throwable thrown) {
        assertSpecifier(thrown, MathIllegalStateException.class, LocalizedCoreFormats.MAX_COUNT_EXCEEDED);
    }

    /// Asserts that the function's value was not a number.
    ///
    /// @param thrown the exception caught
    public static void notFinite(final Throwable thrown) {
        assertSpecifier(thrown, MathIllegalArgumentException.class, LocalizedCoreFormats.NOT_FINITE_NUMBER);
    }

    /// Asserts that the bounds given are not an interval.
    ///
    /// @param thrown the exception caught
    public static void notAnInterval(final Throwable thrown) {
        assertSpecifier(thrown, MathIllegalArgumentException.class, LocalizedCoreFormats.ENDPOINTS_NOT_AN_INTERVAL);
    }

    private static void assertSpecifier(final Throwable thrown, final Class<? extends MathRuntimeException> type,
            final Localizable specifier) {
        assertThat(thrown).isInstanceOf(type);
        assertThat(((MathRuntimeException) thrown).getSpecifier()).isEqualTo(specifier);
    }
}
