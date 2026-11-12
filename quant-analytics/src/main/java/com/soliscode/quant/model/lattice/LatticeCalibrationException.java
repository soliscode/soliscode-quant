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
package com.soliscode.quant.model.lattice;

import java.io.Serial;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/// Thrown when a level of a [RateLattice] cannot be calibrated to its curve: the curve's discount factor to the
/// level's target date is not finite and positive, no bracket for the level's rate is found, or the solver does not
/// converge (F-007 requirements R-08). The lattice is not built.
///
/// @author evanbergstrom
/// @since 1.0.0
public final class LatticeCalibrationException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /// The level that could not be calibrated.
    private final int level;

    /// Constructs the exception for a level.
    ///
    /// @param levelArg   the level that could not be calibrated, k.
    /// @param levelDate  the level's date, d_k.
    /// @param targetDate the date of the level's target, d_{k+1}.
    /// @param target     the curve's discount factor from the root to the target date.
    /// @param reason     why the level could not be calibrated.
    /// @param cause      the solver's exception, or `null` if there is none.
    public LatticeCalibrationException(final int levelArg, final LocalDate levelDate, final LocalDate targetDate,
            final double target, final String reason, final @Nullable Throwable cause) {
        super("Cannot calibrate lattice level " + levelArg + " (" + levelDate + ") to the curve's discount factor "
                + target + " to " + targetDate + ": " + reason, cause);
        this.level = levelArg;
    }

    /// Gets the level that could not be calibrated.
    ///
    /// @return the level.
    public int getLevel() {
        return level;
    }
}
