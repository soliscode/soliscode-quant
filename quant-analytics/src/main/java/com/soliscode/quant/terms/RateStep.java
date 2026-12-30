/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

/// A coupon rate and the date it starts from.
///
/// @param startDate the date, before any adjustment, that a coupon period starts on.
/// @param rate      the annual rate, as a decimal: 0.05 is 5%.
public record RateStep(LocalDate startDate, double rate) {

    /// Checks the step.
    ///
    /// @param startDate the date the rate starts from.
    /// @param rate      the annual rate.
    /// @throws NullPointerException if `startDate` is `null`.
    /// @throws IllegalArgumentException naming `rate` if it is not finite.
    public RateStep {
        Objects.requireNonNull(startDate, "startDate");
        if (!Double.isFinite(rate)) {
            throw new IllegalArgumentException("rate must be finite: " + rate);
        }
    }

    /// Returns the step of a rate that has no start: it is in force from the first period, whenever that is.
    ///
    /// @param rate the annual rate.
    /// @return the step, from `LocalDate.MIN`.
    /// @throws IllegalArgumentException naming `rate` if it is not finite.
    public static RateStep always(final double rate) {
        return new RateStep(LocalDate.MIN, rate);
    }
}
