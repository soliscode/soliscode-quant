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

@DisplayName("Tests for PriceQuote")
public class PriceQuoteTest {

    @Test
    public void testTradeDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final PriceQuote quote = new PriceQuote(97.25, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(97.25);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testTradeAndSettleDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final LocalDate settleDate = LocalDate.of(2021, 10, 7);
        final PriceQuote quote = new PriceQuote(97.25, tradeDate, settleDate, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(97.25);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getSettleDate()).isEqualTo(settleDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testConstructorThrowsOnNullTradeDate() {
        assertThatThrownBy(() -> new PriceQuote(97.25, null, Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullSettleDate() {
        assertThatThrownBy(() ->
            new PriceQuote(97.25, LocalDate.of(2021, 10, 3), null, Markets.US_MUNICIPAL_BOND_MARKET)
        ).isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullMarket() {
        assertThatThrownBy(() -> new PriceQuote(97.25, LocalDate.of(2021, 10, 3), null))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testWithTradeDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final PriceQuote quote = new PriceQuote(97.25, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET);

        final LocalDate newTradeDate = LocalDate.of(2021, 11, 5);
        final PriceQuote newQuote = quote.withTradeDate(newTradeDate);

        final LocalDate newSettleDate = Markets.US_MUNICIPAL_BOND_MARKET.getSettleDate(newTradeDate);
        assertThat(newQuote.getValue()).isEqualTo(97.25);
        assertThat(newQuote.getTradeDate()).isEqualTo(newTradeDate);
        assertThat(newQuote.getSettleDate()).isEqualTo(newSettleDate);
        assertThat(newQuote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testWithTradeDateReturnsSameInstanceForEqualDates() {
        final PriceQuote quote = new PriceQuote(97.25, LocalDate.of(2021, 10, 3), Markets.US_MUNICIPAL_BOND_MARKET);
        final PriceQuote newQuote = quote.withTradeDate(LocalDate.of(2021, 10, 3));
        assertThat(newQuote).isSameAs(quote);
    }

    @Test
    public void testHashCode() {
        final PriceQuote.Builder builder = PriceQuote.builder()
                .setPrice(97.25)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        PriceQuote quote = builder.build();
        assertThat(quote.hashCode()).isEqualTo(quote.hashCode()); // Test for stability
        assertThat(quote.hashCode()).isEqualTo(builder.build().hashCode());

        PriceQuote differentPrice = builder.copy().setPrice(100.0).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentPrice.hashCode());

        PriceQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentTradeDate.hashCode());

        PriceQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentMarket.hashCode());
    }

    @Test
    public void testEquals() {
        final PriceQuote.Builder builder = PriceQuote.builder()
                .setPrice(97.25)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setSettleDate(LocalDate.of(2021, 10, 4))
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        PriceQuote quote = builder.build();
        assertThat(quote.equals(quote)).isTrue();
        assertThat(quote.equals(builder.build())).isTrue();

        PriceQuote differentPrice = builder.copy().setPrice(100.0).build();
        assertThat(quote.equals(differentPrice)).isFalse();

        PriceQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.equals(differentTradeDate)).isFalse();

        PriceQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.equals(differentMarket)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEqualsForDifferentTypes() {
        final PriceQuote quote = PriceQuote.builder()
                .setPrice(97.25)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
                .build();

        YieldQuote yieldQuote = YieldQuote.builder(quote).setYield(97.25).build();
        assertThat(quote.equals(yieldQuote)).isFalse();

        String aString = "a string";
        assertThat(quote.equals(aString)).isFalse();
    }

    @Test
    public void testToString() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final PriceQuote quote = new PriceQuote(97.25, date, Markets.US_MUNICIPAL_BOND_MARKET);

        String string = quote.toString();
        assertThat(string).contains(PriceQuote.class.getSimpleName());
        assertThat(string).contains(String.valueOf(97.25));
        assertThat(string).contains(date.toString());
        assertThat(string).contains(Markets.US_MUNICIPAL_BOND_MARKET.toString());
    }

    @Test
    public void testGetValue() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final PriceQuote quote = new PriceQuote(97.25, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(97.25);
    }

    @Test
    public void testGetDate() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final PriceQuote quote = new PriceQuote(97.25, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getTradeDate()).isEqualTo(date);
    }

    @Test
    public void testGetMarket() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final PriceQuote quote = new PriceQuote(97.25, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Nested
    public class BuilderTest {

        @Test
        public void testMinimalBuilder() {
            PriceQuote quote = PriceQuote.builder()
                .setPrice(98.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getValue()).isEqualTo(98.25);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 28));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testMaximalBuilder() {
            PriceQuote quote = PriceQuote.builder()
                .setPrice(98.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDate(LocalDate.of(2021, 5, 31))
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .build();

            assertThat(quote.getValue()).isEqualTo(98.25);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 31));
            assertThat(quote.getMarket()).isEqualTo(Markets.US_TREASURY_BOND_MARKET);
        }

        @Test
        public void testCopyBuilder() {
            PriceQuote quote = PriceQuote.builder()
                .setPrice(98.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDate(LocalDate.of(2021, 5, 31))
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .build();

            PriceQuote copy = PriceQuote.builder(quote).build();
            assertThat(quote).isEqualTo(copy);
        }

        @Test
        public void testBuilderFromQuote() {
            PriceQuote original = new PriceQuote(98.25, LocalDate.of(2021, 5, 27), Markets.defaultBondMarket());
            PriceQuote copy = PriceQuote.builder(original).build();
            assertThat(copy).isEqualTo(original);

            YieldQuote yieldQuote = new YieldQuote(0.5, LocalDate.of(2021, 5, 27), Markets.defaultBondMarket());
            PriceQuote copy2 = PriceQuote.builder(yieldQuote).setPrice(98.25).build();
            assertThat(copy2).isEqualTo(original);

        }

        @Test
        public void testBuilderFromInstrument() {
            FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
                .setAnnualRate(0.04)
                .setFirstSettleDate(LocalDate.of(2020, 5, 1))
                .setMaturityDate(LocalDate.of(2025, 5, 1))
                .build();

            PriceQuote quote = PriceQuote.builder(bond)
                .setPrice(98.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getMarket()).isEqualTo(bond.getMarket());
        }

        @Test
        public void testBuilderWithSettleDelay() {
            PriceQuote quote = PriceQuote.builder()
                .setPrice(98.25)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDelay(3)
                .build();

            assertThat(quote.getValue()).isEqualTo(98.25);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            // T+3 in business days on the default market's weekends-only calendar (Market.getSettleDate, T-0042):
            // Thursday 27 May 2021 settles on Friday 28 May, Monday 31 May, Tuesday 1 June.
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 6, 1));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testFailOnMissingPrice() {
            assertThrows(IncompleteBuilderException.class, () -> {
                PriceQuote.builder()
                    .setTradeDate(LocalDate.of(2021, 5, 27))
                    .build();
            });
        }

        @Test
        public void testFailOnMissingTradeDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                PriceQuote.builder()
                    .setPrice(98.25)
                    .build();
            });
        }
    }
}
