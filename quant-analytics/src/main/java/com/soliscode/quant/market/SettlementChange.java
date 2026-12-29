/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Objects;

/// A change of a market's settlement lag on a date (F-002 requirements R-36, design section 5): trades made on or
/// after the date settle with the new lag, and trades before it with the market's default one. The European Union and
/// the United Kingdom move from two business days to one for trades from 11 October 2027 (HM Treasury, *Policy note:
/// mandating T+1 settlement in the UK*).
///
/// @param firstTradeDate the first trade date with the new lag.
/// @param offset         the new lag, in business days after the trade date.
/// @see BondMarket#getSettlementChange()
public record SettlementChange(LocalDate firstTradeDate, int offset) {

    /// Checks the change.
    ///
    /// @param firstTradeDate the first trade date with the new lag.
    /// @param offset         the new lag, in business days after the trade date.
    /// @throws NullPointerException if `firstTradeDate` is `null`.
    /// @throws IllegalArgumentException naming `offset` if it is negative.
    public SettlementChange {
        Objects.requireNonNull(firstTradeDate, "firstTradeDate");
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative: " + offset);
        }
    }

    /// Whether the new lag applies to a trade.
    ///
    /// @param tradeDate the trade date.
    /// @return `true` if the trade date is on or after the first one with the new lag.
    public boolean appliesTo(final LocalDate tradeDate) {
        return !tradeDate.isBefore(firstTradeDate);
    }
}
