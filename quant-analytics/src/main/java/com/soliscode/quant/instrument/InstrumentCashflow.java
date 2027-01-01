/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;

/// One cash flow of an instrument, with its amount in money ([Instrument#cashflows]).
///
/// @param paymentDate   the date it is paid.
/// @param scheduledDate the date it is due before any adjustment to a business day, or the adjusted end of its period
///                      where its interest runs to that, as a swap's usually does.
/// @param amount        the amount, for the instrument's original notional: positive if its holder receives it.
/// @param currency      the currency.
/// @param kind          what it is.
/// @param leg           the number of the leg it is of, from 0. A bond has one.
/// @param certain       whether the amount is known, and not projected from the scenario.
public record InstrumentCashflow(LocalDate paymentDate, LocalDate scheduledDate, double amount, Currency currency,
        CashflowKind kind, int leg, boolean certain) {

    /// Checks the parts.
    ///
    /// @param paymentDate   the date it is paid.
    /// @param scheduledDate the date it is due, as the record says.
    /// @param amount        the amount.
    /// @param currency      the currency.
    /// @param kind          what it is.
    /// @param leg           the number of the leg it is of.
    /// @param certain       whether the amount is known.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `leg` if it is negative.
    public InstrumentCashflow {
        Objects.requireNonNull(paymentDate, "paymentDate");
        Objects.requireNonNull(scheduledDate, "scheduledDate");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(kind, "kind");
        if (leg < 0) {
            throw new IllegalArgumentException("leg must not be negative: " + leg);
        }
    }
}
