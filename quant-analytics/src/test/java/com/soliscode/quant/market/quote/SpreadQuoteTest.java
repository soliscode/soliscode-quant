/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.Factor;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for SpreadQuote")
public class SpreadQuoteTest {

    private Symbol<RatePath> benchmarkRateKey = Symbol.of("Benchmark Rate", RatePath.class);
    private Symbol<RatePath> otherBenchmarkRateKey = Symbol.of("Other Benchmark Rate", RatePath.class);

    @Test
    public void testTradeDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(0.05);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testTradeAndSettleDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final LocalDate settleDate = LocalDate.of(2021, 10, 7);
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, tradeDate, settleDate,
                Markets.US_MUNICIPAL_BOND_MARKET);

        assertThat(quote.getValue()).isEqualTo(0.05);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getSettleDate()).isEqualTo(settleDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testConstructorThrowsOnNullTradeDate() {
        assertThatThrownBy(() -> new SpreadQuote(0.05, benchmarkRateKey, null, Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullSettleDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        assertThatThrownBy(() ->
            new SpreadQuote(0.05, benchmarkRateKey, tradeDate, null, Markets.US_MUNICIPAL_BOND_MARKET)
        ).isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullMarket() {
        assertThatThrownBy(() -> new SpreadQuote(97.25, benchmarkRateKey, LocalDate.of(2021, 10, 3), null))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testWithTradeDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final SpreadQuote quote = new SpreadQuote(97.25, benchmarkRateKey, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET);

        final LocalDate newTradeDate = LocalDate.of(2021, 11, 5);
        final SpreadQuote newQuote = quote.withTradeDate(newTradeDate);

        final LocalDate newSettleDate = Markets.US_MUNICIPAL_BOND_MARKET.getSettleDate(newTradeDate);
        assertThat(newQuote.getValue()).isEqualTo(97.25);
        assertThat(newQuote.getTradeDate()).isEqualTo(newTradeDate);
        assertThat(newQuote.getSettleDate()).isEqualTo(newSettleDate);
        assertThat(newQuote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testWithTradeDateReturnsSameInstanceForEqualDates() {
        final SpreadQuote quote = new SpreadQuote(97.25, benchmarkRateKey, LocalDate.of(2021, 10, 3),
            Markets.US_MUNICIPAL_BOND_MARKET);
        final SpreadQuote newQuote = quote.withTradeDate(LocalDate.of(2021, 10, 3));
        assertThat(newQuote).isSameAs(quote);
    }

    @Test
    public void testHashCode() {
        final SpreadQuote.Builder builder = SpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setBenchmarkRateSymbol(benchmarkRateKey)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        SpreadQuote quote = builder.build();
        assertThat(quote.hashCode()).isEqualTo(quote.hashCode()); // Test for stability
        assertThat(quote.hashCode()).isEqualTo(builder.build().hashCode());

        SpreadQuote differentPrice = builder.copy().setSpread(0.10).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentPrice.hashCode());

        SpreadQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentTradeDate.hashCode());

        SpreadQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentMarket.hashCode());
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        final SpreadQuote.Builder builder = SpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setBenchmarkRateSymbol(benchmarkRateKey)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        SpreadQuote quote = builder.build();
        assertThat(quote.equals(quote)).isTrue();
        assertThat(quote.equals(builder.build())).isTrue();

        SpreadQuote differentSpread = builder.copy().setSpread(0.10).build();
        assertThat(quote.equals(differentSpread)).isFalse();

        SpreadQuote differentBenchmark = builder.copy().setBenchmarkRateSymbol(otherBenchmarkRateKey).build();
        assertThat(quote.equals(differentBenchmark)).isFalse();

        SpreadQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.equals(differentTradeDate)).isFalse();

        SpreadQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.equals(differentMarket)).isFalse();

        YieldQuote yieldQuote = YieldQuote.builder(quote).setYield(0.05).build();
        assertThat(quote.equals(yieldQuote)).isFalse();
    }

    @Test
    public void testToString() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, date, Markets.US_MUNICIPAL_BOND_MARKET);

        String string = quote.toString();
        assertThat(string).contains(SpreadQuote.class.getSimpleName());
        assertThat(string).contains(String.valueOf(0.05));
        assertThat(string).contains(date.toString());
        assertThat(string).contains(Markets.US_MUNICIPAL_BOND_MARKET.toString());
    }

    @Test
    public void testGetValue() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(0.05);
    }

    @Test
    public void testGetDate() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getTradeDate()).isEqualTo(date);
    }

    @Test
    public void testGetMarket() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test void asYieldQuote() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        final SpreadQuote quote = new SpreadQuote(0.05, benchmarkRateKey, date, market);

        Scenario scenario = Scenario.of(benchmarkRateKey, Factor.constantRate(5.0, market.getDefaultYieldBasis()));
        YieldQuote yieldQuote = quote.asYieldQuote(scenario);

        assertThat(yieldQuote.getValue()).isEqualTo(5.05);
        assertThat(yieldQuote.getTradeDate()).isEqualTo(quote.getTradeDate());
        assertThat(yieldQuote.getSettleDate()).isEqualTo(quote.getSettleDate());
        assertThat(yieldQuote.getMarket()).isEqualTo(quote.getMarket());
    }

    @Nested
    public class BuilderTest {

        @Test
        public void testMinimalBuilder() {
            SpreadQuote quote = SpreadQuote.builder()
                .setSpread(0.05)
                .setBenchmarkRateSymbol(benchmarkRateKey)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getValue()).isEqualTo(0.05);
            assertThat(quote.getBenchmarkRateSymbol()).isEqualTo(benchmarkRateKey);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 28));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testMaximalBuilder() {
            SpreadQuote quote = SpreadQuote.builder()
                .setSpread(0.10)
                .setBenchmarkRateSymbol(benchmarkRateKey)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDate(LocalDate.of(2021, 5, 31))
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .build();

            assertThat(quote.getValue()).isEqualTo(0.10);
            assertThat(quote.getBenchmarkRateSymbol()).isEqualTo(benchmarkRateKey);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 31));
            assertThat(quote.getMarket()).isEqualTo(Markets.US_TREASURY_BOND_MARKET);
        }

        @Test
        public void testBuilderWithSettleDelay() {
            SpreadQuote quote = SpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setBenchmarkRateSymbol(benchmarkRateKey)
                .setSettleDelay(3)
                .build();

            assertThat(quote.getValue()).isEqualTo(0.05);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            // T+3 in business days on the default market's weekends-only calendar (Market.getSettleDate, T-0042):
            // Thursday 27 May 2021 settles on Friday 28 May, Monday 31 May, Tuesday 1 June.
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 6, 1));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testFailOnMissingPrice() {
            assertThrows(IncompleteBuilderException.class, () -> {
                SpreadQuote.builder()
                    .setTradeDate(LocalDate.of(2021, 5, 27))
                    .setBenchmarkRateSymbol(benchmarkRateKey)
                    .build();
            });
        }

        @Test
        public void testFailOnMissingBenchmarkSymbol() {
            assertThrows(IncompleteBuilderException.class, () -> {
                SpreadQuote.builder()
                    .setSpread(0.05)
                    .setTradeDate(LocalDate.of(2021, 5, 27))
                    .build();
            });
        }

        @Test
        public void testFailOnMissingTradeDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                SpreadQuote.builder()
                    .setSpread(0.05)
                    .setBenchmarkRateSymbol(benchmarkRateKey)
                    .build();
            });
        }
    }
}
