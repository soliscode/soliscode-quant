/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.SwapMarkets;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The markets that swaps trade in (F-002 design section 11).
@DisplayName("SwapMarket")
class SwapMarketTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Test
    @DisplayName("A new swap starts the spot lag after the trade, and is valued on the trade date")
    void spotDate() {
        // Friday 16 January 2026: the Monday after is a holiday in New York.
        final LocalDate friday = LocalDate.of(2026, 1, 16);

        assertThat(SwapMarkets.USD.getSpotDate(friday)).isEqualTo(LocalDate.of(2026, 1, 21));
        assertThat(SwapMarkets.EUR.getSpotDate(friday)).isEqualTo(LocalDate.of(2026, 1, 20));
        assertThat(SwapMarkets.GBP.getSpotDate(friday)).isEqualTo(friday);
        assertThat(SwapMarkets.USD.getSettleDelay(friday)).isZero();
        assertThat(SwapMarkets.USD.getDefaultSettleDelay()).isZero();
        assertThatNullPointerException().isThrownBy(() -> SwapMarkets.USD.getSpotDate(null))
                .withMessage("tradeDate");
    }

    @Test
    @DisplayName("Each currency's market has its calendar, its lag, and a discount curve of its own")
    void catalog() {
        final List<SwapMarket> markets = List.of(SwapMarkets.USD, SwapMarkets.GBP, SwapMarkets.EUR, SwapMarkets.JPY,
                SwapMarkets.CHF);

        assertThat(markets).extracting(market -> market.getCurrency().getCurrencyCode())
                .containsExactly("USD", "GBP", "EUR", "JPY", "CHF");
        assertThat(markets).extracting(SwapMarket::getSpotLag).containsExactly(2, 0, 2, 2, 2);
        assertThat(markets).extracting(SwapMarket::getDefaultCalendar).containsExactly(Calendars.US_FEDERAL_RESERVE,
                Calendars.LONDON, Calendars.TARGET, Calendars.TOKYO, Calendars.ZURICH);
        assertThat(markets).extracting(SwapMarket::getDiscountCurveSymbol).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Another lag or calendar leaves the name, and so the curve")
    void replaced() {
        final SwapMarket market = SwapMarkets.USD.withSpotLag(1).withCalendar(Calendars.LONDON);

        assertThat(market.getSpotLag()).isEqualTo(1);
        assertThat(market.getDefaultCalendar()).isEqualTo(Calendars.LONDON);
        assertThat(market.getCurrency()).isEqualTo(USD);
        assertThat(market.getDiscountCurveSymbol()).isEqualTo(SwapMarkets.USD.getDiscountCurveSymbol());
    }

    @Test
    @DisplayName("Two markets are equal where the name, currency, calendar and lag are")
    void equality() {
        final SwapMarket market = new SwapMarket("M", USD, Calendars.NONE, 2);

        assertThat(market).isEqualTo(new SwapMarket("M", USD, Calendars.NONE, 2))
                .hasSameHashCodeAs(new SwapMarket("M", USD, Calendars.NONE, 2));
        assertThat(Stream.of(new SwapMarket("N", USD, Calendars.NONE, 2),
                new SwapMarket("M", Currency.getInstance("EUR"), Calendars.NONE, 2), market.withSpotLag(1),
                market.withCalendar(Calendars.LONDON))).noneMatch(market::equals);
        assertThat(market).isNotEqualTo(new DefaultBondMarket()).isNotEqualTo(null);
    }

    @Test
    @DisplayName("A negative lag and nulls are refused, by name")
    void refusals() {
        assertThatIllegalArgumentException().isThrownBy(() -> SwapMarkets.USD.withSpotLag(-1))
                .withMessageStartingWith("spotLag");
        assertThatNullPointerException().isThrownBy(() -> new SwapMarket("M", null, Calendars.NONE, 0))
                .withMessage("currency");
        assertThatNullPointerException().isThrownBy(() -> new SwapMarket("M", USD, null, 0)).withMessage("calendar");
    }
}
