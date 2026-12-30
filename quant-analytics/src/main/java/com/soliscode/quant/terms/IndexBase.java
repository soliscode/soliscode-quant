/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

/// The level that an index-linked leg's payments are measured from: a number, or the reference level of a date.
public sealed interface IndexBase permits IndexBase.Level, IndexBase.ReferenceDate {

    /// A base given as a number.
    ///
    /// @param level the level.
    record Level(double level) implements IndexBase {

        /// Checks the base.
        ///
        /// @param level the level.
        /// @throws IllegalArgumentException naming `level` if it is not positive and finite.
        public Level {
            if (!(level > 0.0) || Double.isInfinite(level)) {
                throw new IllegalArgumentException("level must be positive and finite: " + level);
            }
        }
    }

    /// A base that is the reference level of a date, by the leg's [IndexReference].
    ///
    /// @param date the date.
    record ReferenceDate(LocalDate date) implements IndexBase {

        /// Checks the base.
        ///
        /// @param date the date.
        /// @throws NullPointerException if `date` is `null`.
        public ReferenceDate {
            Objects.requireNonNull(date, "date");
        }
    }
}
