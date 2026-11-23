/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Currency;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.catalog.Markets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Every market has a currency (F-001 requirements D-6, R-30; design section 19.2): the predefined markets USD, and
/// a custom market's builders refuse to build without one.
@DisplayName("A market's currency")
class MarketCurrencyTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final Currency EUR = Currency.getInstance("EUR");

    @Test
    @DisplayName("the predefined markets are in US dollars")
    void predefined() {
        for (final Market market : List.of(Markets.DEFAULT_MARKET, Markets.DEFAULT_BOND_MARKET,
                Markets.US_TREASURY_BOND_MARKET, Markets.US_MUNICIPAL_BOND_MARKET, Markets.US_CORPORATE_BOND_MARKET,
                Markets.US_AGENCY_BOND_MARKET)) {
            assertThat(market.getCurrency()).as(market.getName()).isEqualTo(USD);
        }
    }

    @Test
    @DisplayName("each builder refuses to build without a currency, and takes the one it is given")
    void builders() {
        assertThatThrownBy(() -> BondMarket.builder().build()).isInstanceOf(IncompleteBuilderException.class)
                .hasMessageContaining("currency");
        assertThatThrownBy(() -> CustomBondMarket.builder().build()).isInstanceOf(IncompleteBuilderException.class)
                .hasMessageContaining("currency");
        assertThat(BondMarket.builder().setCurrency(EUR).build().getCurrency()).isEqualTo(EUR);
        assertThat(CustomBondMarket.builder().setCurrency(EUR).build().getCurrency()).isEqualTo(EUR);
        assertThatNullPointerException().isThrownBy(() -> BondMarket.builder().setCurrency(null))
                .withMessage("currency");
        assertThatNullPointerException().isThrownBy(() -> CustomBondMarket.builder().setCurrency(null))
                .withMessage("currency");
    }

    @Test
    @DisplayName("a builder made from a market, or from another builder, takes its currency")
    void copies() {
        assertThat(new BondMarket.Builder(Markets.US_TREASURY_BOND_MARKET).build().getCurrency()).isEqualTo(USD);
        assertThat(CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET).build().getCurrency()).isEqualTo(USD);
        assertThat(CustomBondMarket.builder(CustomBondMarket.builder().setCurrency(EUR)).build().getCurrency())
                .isEqualTo(EUR);
        assertThat(new BondMarket.Builder(BondMarket.builder().setCurrency(EUR)).build().getCurrency())
                .isEqualTo(EUR);
    }

    @Test
    @DisplayName("two custom markets that differ only in their currency are not equal")
    void equality() {
        final CustomBondMarket dollars = CustomBondMarket.builder().setName("m").setCurrency(USD).build();
        final CustomBondMarket euros = CustomBondMarket.builder().setName("m").setCurrency(EUR).build();
        assertThat(dollars).isNotEqualTo(euros);
        assertThat(dollars).isEqualTo(CustomBondMarket.builder().setName("m").setCurrency(USD).build());
        assertThat(dollars.hashCode()).isEqualTo(CustomBondMarket.builder().setName("m").setCurrency(USD).build()
                .hashCode());
    }
}
