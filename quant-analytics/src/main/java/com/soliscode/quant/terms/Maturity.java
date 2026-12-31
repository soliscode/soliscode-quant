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

    /// Returns the maturity of a leg that never ends. Its coupons are made to 1 January 2190, or to 50 years after the
    /// last date on which the leg or an option on it changes, and those of the last years are taken to repeat without
    /// end ([com.soliscode.quant.pricing.PerpetualTail], which has the error of that). They are made further where a
    /// cycle of whole periods and leap years is longer than 50 years, as for a period of 43 months. Its dates are
    /// counted forward, from the first regular date or else from where each segment starts.
    ///
    /// A call on such a leg that can be exercised at any time has no maturity to take its expiration date from, so the
    /// caller gives one. Up to 1 January 2140 it makes no more coupons, for a period of up to 12 months.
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
