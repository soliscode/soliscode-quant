/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

/// A repayment of a part of a leg's notional on a date.
///
/// @param date   the date of the schedule it is due on, before any adjustment: a coupon's date or the maturity.
/// @param amount the notional repaid, as a size: a leg of negative notional pays it with the notional's sign.
/// @param price  the price it is repaid at, per 100 of the amount.
/// @see ScheduledPrincipal
/// @see SinkingFund
public record Repayment(LocalDate date, double amount, double price) {

    private static final double PAR = 100.0;

    /// Checks the parts.
    ///
    /// @param date   the date of the schedule it is due on, before any adjustment.
    /// @param amount the notional repaid, as a size.
    /// @param price  the price it is repaid at, per 100 of the amount.
    /// @throws NullPointerException if `date` is `null`.
    /// @throws IllegalArgumentException naming `amount` or `price` if it is not positive and finite.
    public Repayment {
        Objects.requireNonNull(date, "date");
        checkPositive("amount", amount);
        checkPositive("price", price);
    }

    /// Returns a repayment at par.
    ///
    /// @param date   the date of the schedule it is due on, before any adjustment.
    /// @param amount the notional repaid, as a size.
    /// @return the repayment.
    /// @throws NullPointerException if `date` is `null`.
    /// @throws IllegalArgumentException naming `amount` if it is not positive and finite.
    public static Repayment atPar(final LocalDate date, final double amount) {
        return new Repayment(date, amount, PAR);
    }

    private static void checkPositive(final String name, final double value) {
        if (!(value > 0.0) || Double.isInfinite(value)) {
            throw new IllegalArgumentException(name + " must be positive and finite: " + value);
        }
    }
}
