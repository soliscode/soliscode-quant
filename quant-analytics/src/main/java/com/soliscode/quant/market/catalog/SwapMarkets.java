/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.catalog;

import java.util.Currency;

import com.soliscode.quant.market.SwapMarket;
import com.soliscode.quant.time.calendar.catalog.Calendars;

/// The swap markets, one for each currency, so that every swap of a currency is discounted on one curve. Where their
/// conventions come from, and which have no source, is in the types of swap that use them
/// (`terms.catalog.SwapTypes`).
public final class SwapMarkets {

    /// US dollar swaps: New York, and a start two business days after the trade.
    public static final SwapMarket USD = new SwapMarket("USD Swaps", Currency.getInstance("USD"),
            Calendars.US_FEDERAL_RESERVE, 2);

    /// Sterling swaps: London, and a start on the trade date.
    public static final SwapMarket GBP = new SwapMarket("GBP Swaps", Currency.getInstance("GBP"), Calendars.LONDON, 0);

    /// Euro swaps: TARGET, and a start two business days after the trade.
    public static final SwapMarket EUR = new SwapMarket("EUR Swaps", Currency.getInstance("EUR"), Calendars.TARGET, 2);

    /// Yen swaps: Tokyo, and a start two business days after the trade.
    public static final SwapMarket JPY = new SwapMarket("JPY Swaps", Currency.getInstance("JPY"), Calendars.TOKYO, 2);

    /// Swiss franc swaps: Zurich, and a start two business days after the trade.
    public static final SwapMarket CHF = new SwapMarket("CHF Swaps", Currency.getInstance("CHF"), Calendars.ZURICH, 2);

    private SwapMarkets() {
    }
}
