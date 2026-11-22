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

import java.io.Serial;
import java.util.Objects;

/// Thrown when a solve does not converge (F-001 requirements R-28): its bounds do not bracket a root, its evaluations
/// run out, or the function's value is not finite where the solve needs it to be. A solve never returns an estimate
/// it did not converge to (R-27).
///
/// It carries the [Reason], the name of the variable solved for, the last bracket the solve held, and the
/// evaluations it used. The bracket is the solve's bounds where no point inside them was evaluated.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class SolverException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /// The reason the solve failed.
    private final Reason reason;

    /// The variable solved for.
    private final String variable;

    /// The lower end of the last bracket.
    private final double lower;

    /// The upper end of the last bracket.
    private final double upper;

    /// The evaluations the solve used.
    private final int evaluations;

    /// Why a solve did not converge.
    public enum Reason {

        /// The function has the same sign at both bounds, neither being a root, so they do not bracket one. The
        /// solve does not widen its bounds.
        NO_BRACKET,

        /// The evaluations ran out before the solve converged.
        MAX_EVALUATIONS,

        /// The function's value was NaN at a point, or infinite at a point inside the bounds. An infinite value at a
        /// bound still gives that bound's sign, so it is accepted there.
        NOT_FINITE
    }

    /// Constructs the exception.
    ///
    /// @param reasonArg      why the solve did not converge.
    /// @param variableArg    the name of the variable solved for, such as `"yield"`.
    /// @param lowerArg       the lower end of the last bracket.
    /// @param upperArg       the upper end of the last bracket.
    /// @param evaluationsArg the evaluations the solve used.
    /// @param detail         what the solve met, for the message.
    /// @throws NullPointerException if `reasonArg`, `variableArg` or `detail` is null.
    public SolverException(final Reason reasonArg, final String variableArg, final double lowerArg,
            final double upperArg, final int evaluationsArg, final String detail) {
        super(Objects.requireNonNull(reasonArg, "reason") + " solving for the "
                + Objects.requireNonNull(variableArg, "variable") + " in [" + lowerArg + ", " + upperArg + "] after "
                + evaluationsArg + " evaluations: " + Objects.requireNonNull(detail, "detail"));
        this.reason = reasonArg;
        this.variable = variableArg;
        this.lower = lowerArg;
        this.upper = upperArg;
        this.evaluations = evaluationsArg;
    }

    /// Gets why the solve did not converge.
    ///
    /// @return the reason.
    public Reason getReason() {
        return reason;
    }

    /// Gets the name of the variable solved for.
    ///
    /// @return the variable, such as `"yield"`.
    public String getVariable() {
        return variable;
    }

    /// Gets the lower end of the last bracket the solve held.
    ///
    /// @return the lower end.
    public double getLower() {
        return lower;
    }

    /// Gets the upper end of the last bracket the solve held.
    ///
    /// @return the upper end.
    public double getUpper() {
        return upper;
    }

    /// Gets the evaluations of the function the solve used.
    ///
    /// @return the evaluations.
    public int getEvaluations() {
        return evaluations;
    }
}
