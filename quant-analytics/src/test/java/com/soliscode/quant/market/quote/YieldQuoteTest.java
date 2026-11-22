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
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.market.catalog.Markets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for Yield Quote")
public class YieldQuoteTest {

    @Test
    public void testTradeDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final YieldQuote quote = new YieldQuote(4.25, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(4.25);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testTradeAndSettleDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final LocalDate settleDate = LocalDate.of(2021, 10, 7);
        final YieldQuote quote = new YieldQuote(4.25, tradeDate, settleDate, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(4.25);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getSettleDate()).isEqualTo(settleDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testConstructorThrowsOnNullTradeDate() {
        assertThatThrownBy(() -> new YieldQuote(4.25, null, Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullSettleDate() {
        assertThatThrownBy(() ->
            new YieldQuote(4.25, LocalDate.of(2021, 10, 3), null, Markets.US_MUNICIPAL_BOND_MARKET)
        ).isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullMarket() {
        assertThatThrownBy(() -> new YieldQuote(4.25, LocalDate.of(2021, 10, 3), null))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testWithTradeDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final YieldQuote quote = new YieldQuote(4.25, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET);

        final LocalDate newTradeDate = LocalDate.of(2021, 11, 5);
        final YieldQuote newQuote = quote.withTradeDate(newTradeDate);

        final LocalDate newSettleDate = Markets.US_MUNICIPAL_BOND_MARKET.getSettleDate(newTradeDate);
        assertThat(newQuote.getValue()).isEqualTo(4.25);
        assertThat(newQuote.getTradeDate()).isEqualTo(newTradeDate);
        assertThat(newQuote.getSettleDate()).isEqualTo(newSettleDate);
        assertThat(newQuote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testWithTradeDateReturnsSameInstanceForEqualDates() {
        final YieldQuote quote = new YieldQuote(4.25, LocalDate.of(2021, 10, 3), Markets.US_MUNICIPAL_BOND_MARKET);
        final YieldQuote newQuote = quote.withTradeDate(LocalDate.of(2021, 10, 3));
        assertThat(newQuote).isSameAs(quote);
    }

    @Test
    public void testHashCode() {
        final YieldQuote.Builder builder = YieldQuote.builder()
                .setYield(4.25)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        YieldQuote quote = builder.build();
        assertThat(quote.hashCode()).isEqualTo(quote.hashCode()); // Test for stability
        assertThat(quote.hashCode()).isEqualTo(builder.build().hashCode());

        YieldQuote differentYield = builder.copy().setYield(5.0).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentYield.hashCode());

        YieldQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentTradeDate.hashCode());

        YieldQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentMarket.hashCode());
    }


    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        final YieldQuote.Builder builder = YieldQuote.builder()
                .setYield(97.25)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        YieldQuote quote = builder.build();
        assertThat(quote.equals(quote)).isTrue();
        assertThat(quote.equals(builder.build())).isTrue();

        YieldQuote differentYield = builder.copy().setYield(5.0).build();
        assertThat(quote.equals(differentYield)).isFalse();

        YieldQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.equals(differentTradeDate)).isFalse();

        YieldQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.equals(differentMarket)).isFalse();

        PriceQuote priceQuote = PriceQuote.builder(quote).setPrice(97.25).build();
        assertThat(quote.equals(priceQuote)).isFalse();

    }

    @Test
    public void testToString() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final YieldQuote quote = new YieldQuote(4.25, date, Markets.US_MUNICIPAL_BOND_MARKET);

        String string = quote.toString();
        assertThat(string).contains(YieldQuote.class.getSimpleName());
        assertThat(string).contains(String.valueOf(4.25));
        assertThat(string).contains(date.toString());
        assertThat(string).contains(Markets.US_MUNICIPAL_BOND_MARKET.toString());
    }

    @Test
    public void testGetValue() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final YieldQuote quote = new YieldQuote(4.25, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(4.25);
    }

    @Test
    public void testGetDate() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final YieldQuote quote = new YieldQuote(4.25, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getTradeDate()).isEqualTo(date);
    }

    @Test
    public void testGetMarket() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final YieldQuote quote = new YieldQuote(4.25, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Nested
    public class BuilderTest {

        @Test
        public void testMinimalBuilder() {
            YieldQuote quote = YieldQuote.builder()
                .setYield(4.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getValue()).isEqualTo(4.25);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 28));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testMaximalBuilder() {
            YieldQuote quote = YieldQuote.builder()
                .setYield(4.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDate(LocalDate.of(2021, 5, 31))
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .build();

            assertThat(quote.getValue()).isEqualTo(4.25);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 31));
            assertThat(quote.getMarket()).isEqualTo(Markets.US_TREASURY_BOND_MARKET);
        }

        @Test
        public void testBuilderWithSettleDelay() {
            YieldQuote quote = YieldQuote.builder()
                .setYield(4.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDelay(3)
                .build();

            assertThat(quote.getValue()).isEqualTo(4.25);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            // T+3 in business days on the default market's weekends-only calendar (Market.getSettleDate, T-0042):
            // Thursday 27 May 2021 settles on Friday 28 May, Monday 31 May, Tuesday 1 June.
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 6, 1));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testBuilderFromQuote() {
            YieldQuote original = new YieldQuote(5.25, LocalDate.of(2021, 5, 27), Markets.defaultBondMarket());
            YieldQuote copy = YieldQuote.builder(original).build();
            assertThat(copy).isEqualTo(original);

            PriceQuote priceQuote = new PriceQuote(98.5, LocalDate.of(2021, 5, 27), Markets.defaultBondMarket());
            PriceQuote copy2 = PriceQuote.builder(original).setPrice(98.5).build();
            assertThat(copy2).isEqualTo(priceQuote);
        }

        @Test
        public void testBuilderFromInstrument() {
            FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
                .setAnnualRate(0.04)
                .setFirstSettleDate(LocalDate.of(2020, 5, 1))
                .setMaturityDate(LocalDate.of(2025, 5, 1))
                .build();

            YieldQuote quote = YieldQuote.builder(bond)
                .setYield(5.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getMarket()).isEqualTo(bond.getMarket());
        }

        @Test
        public void testFailOnMissingPrice() {
            assertThrows(IncompleteBuilderException.class, () -> {
                YieldQuote.builder()
                    .setTradeDate(LocalDate.of(2021, 5, 27))
                    .build();
            });
        }

        @Test
        public void testFailOnMissingTradeDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                YieldQuote.builder()
                    .setYield(4.25)
                    .build();
            });
        }
    }
}
