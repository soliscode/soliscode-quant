/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

/// When a leg ends: on a date, or never.
public sealed interface Maturity permits Maturity.Dated, Maturity.Perpetual {

    /// Returns a maturity on a date.
    ///
    /// @param date the date, before any adjustment to a business day.
    /// @return the maturity.
    /// @throws NullPointerException if `date` is `null`.
    static Maturity on(final LocalDate date) {
        return new Dated(date);
    }

    /// Returns the maturity of a leg that never ends.
    ///
    /// @return the maturity.
    static Maturity perpetual() {
        return new Perpetual();
    }

    /// A maturity on a date.
    ///
    /// @param date the date, before any adjustment to a business day.
    record Dated(LocalDate date) implements Maturity {

        /// Checks the maturity.
        ///
        /// @param date the date, before any adjustment to a business day.
        /// @throws NullPointerException if `date` is `null`.
        public Dated {
            Objects.requireNonNull(date, "date");
        }
    }

    /// No maturity: the leg pays for ever.
    record Perpetual() implements Maturity {
    }
}
