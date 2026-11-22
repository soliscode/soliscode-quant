/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;

/// The quotes' builders for an instrument take any [Quotable], and the quote takes its market (#78). The
/// `Quotable` here is not an instrument, so the builders' market can come only from it.
@DisplayName("Tests for the quote builders given a Quotable")
class QuotableTest {

    private static final Market MARKET = Markets.US_TREASURY_BOND_MARKET;
    private static final Quotable QUOTABLE = () -> MARKET;

    @Test
    @DisplayName("A price quote's builder takes the Quotable's market")
    void priceQuoteTakesTheMarket() {
        PriceQuote quote = PriceQuote.builder(QUOTABLE).setPrice(99.5).setTradeDate(date(2026, 1, 15)).build();

        assertThat(quote.getMarket()).isSameAs(MARKET);
    }

    @Test
    @DisplayName("A yield quote's builder takes the Quotable's market")
    void yieldQuoteTakesTheMarket() {
        YieldQuote quote = YieldQuote.builder(QUOTABLE).setYield(0.04).setTradeDate(date(2026, 1, 15)).build();

        assertThat(quote.getMarket()).isSameAs(MARKET);
    }

    @Test
    @DisplayName("A z-spread quote's builder takes the Quotable's market")
    void zSpreadQuoteTakesTheMarket() {
        ZSpreadQuote quote = ZSpreadQuote.builder(QUOTABLE).setSpread(0.01).setTradeDate(date(2026, 1, 15)).build();

        assertThat(quote.getMarket()).isSameAs(MARKET);
    }
}
