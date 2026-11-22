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
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for OASQuote")
public class OASQuoteTest {
    private Symbol<ZeroRateCurve> discountCurveSymbol = Symbol.of("Discount Curve", ZeroRateCurve.class);
    private Symbol<ZeroRateCurve> otherDiscountCurveSymbol = Symbol.of("Other Discount Curve", ZeroRateCurve.class);
    private Symbol<FactorPath<Double>> volatilitySymbol = Symbol.ofGenericType("Volatility", FactorPath.class);
    private Symbol<FactorPath<Double>> otherVolatilitySymbol = Symbol.ofGenericType("Other Vol", FactorPath.class);

    @Test
    public void testTradeDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, tradeDate,
                Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(0.05);
        assertThat(quote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(quote.getVolatilitySymbol()).isEqualTo(volatilitySymbol);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testTradeAndSettleDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final LocalDate settleDate = LocalDate.of(2021, 10, 7);
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, tradeDate, settleDate,
                Markets.US_MUNICIPAL_BOND_MARKET);

        assertThat(quote.getValue()).isEqualTo(0.05);
        assertThat(quote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(quote.getVolatilitySymbol()).isEqualTo(volatilitySymbol);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getSettleDate()).isEqualTo(settleDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testConstructorThrowsOnNullTradeDate() {
        assertThatThrownBy(() -> new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, null,
                Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullDiscountCurveSymbol() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        assertThatThrownBy(() -> new OASQuote(0.05, null, volatilitySymbol, tradeDate,
                Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullVolatilitySymbol() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        assertThatThrownBy(() -> new OASQuote(0.05, discountCurveSymbol, null, tradeDate,
                Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullSettleDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        assertThatThrownBy(() ->
            new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, tradeDate, null, Markets.US_MUNICIPAL_BOND_MARKET)
        ).isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullMarket() {
        assertThatThrownBy(() -> new OASQuote(0.05, discountCurveSymbol, volatilitySymbol,
                LocalDate.of(2021, 10, 3), null))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testWithTradeDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, tradeDate,
                Markets.US_MUNICIPAL_BOND_MARKET);

        final LocalDate newTradeDate = LocalDate.of(2021, 11, 5);
        final OASQuote newQuote = quote.withTradeDate(newTradeDate);

        final LocalDate newSettleDate = Markets.US_MUNICIPAL_BOND_MARKET.getSettleDate(newTradeDate);
        assertThat(newQuote.getValue()).isEqualTo(0.05);
        assertThat(newQuote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(newQuote.getVolatilitySymbol()).isEqualTo(volatilitySymbol);
        assertThat(newQuote.getTradeDate()).isEqualTo(newTradeDate);
        assertThat(newQuote.getSettleDate()).isEqualTo(newSettleDate);
        assertThat(newQuote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testWithTradeDateReturnsSameInstanceForEqualDates() {
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol,
            LocalDate.of(2021, 10, 3), Markets.US_MUNICIPAL_BOND_MARKET);
        final OASQuote newQuote = quote.withTradeDate(LocalDate.of(2021, 10, 3));
        assertThat(newQuote).isSameAs(quote);
    }

    @Test
    public void testHashCode() {
        final OASQuote.Builder builder = OASQuote.builder()
                .setOAS(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setVolatilitySymbol(volatilitySymbol)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        OASQuote quote = builder.build();
        assertThat(quote.hashCode()).isEqualTo(quote.hashCode()); // Test for stability
        assertThat(quote.hashCode()).isEqualTo(builder.build().hashCode());

        OASQuote differentPrice = builder.copy().setOAS(0.10).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentPrice.hashCode());

        OASQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentTradeDate.hashCode());

        OASQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentMarket.hashCode());
    }

    @Test
    public void testEquals() {
        final OASQuote.Builder builder = OASQuote.builder()
                .setOAS(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setVolatilitySymbol(volatilitySymbol)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        OASQuote quote = builder.build();
        assertThat(quote.equals(quote)).isTrue();
        assertThat(quote.equals(builder.build())).isTrue();

        OASQuote differentOAS = builder.copy().setOAS(0.10).build();
        assertThat(quote.equals(differentOAS)).isFalse();

        OASQuote differentDiscountCurve = builder.copy().setDiscountCurveSymbol(otherDiscountCurveSymbol).build();
        assertThat(quote.equals(differentDiscountCurve)).isFalse();

        OASQuote differentVolatility = builder.copy().setVolatilitySymbol(otherVolatilitySymbol).build();
        assertThat(quote.equals(differentVolatility)).isFalse();

        OASQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.equals(differentTradeDate)).isFalse();

        OASQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.equals(differentMarket)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEqualsForDifferentTypes() {
        final OASQuote quote = OASQuote.builder()
                .setOAS(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setVolatilitySymbol(volatilitySymbol)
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
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol,
                date, Markets.US_MUNICIPAL_BOND_MARKET);

        String string = quote.toString();
        assertThat(string).contains(OASQuote.class.getSimpleName());
        assertThat(string).contains(String.valueOf(0.05));
        assertThat(string).contains(date.toString());
        assertThat(string).contains(Markets.US_MUNICIPAL_BOND_MARKET.toString());
    }

    @Test
    public void testGetValue() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, date,
                Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(0.05);
    }

    @Test
    public void testGetDate() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, date,
                Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getTradeDate()).isEqualTo(date);
    }

    @Test
    public void testGetMarket() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final OASQuote quote = new OASQuote(0.05, discountCurveSymbol, volatilitySymbol, date,
                Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testAsZSpreadQuote() {
        final OASQuote oasQuote = OASQuote.builder()
                .setOAS(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setVolatilitySymbol(volatilitySymbol)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
                .build();

        ZSpreadQuote zSpreadQuote = oasQuote.asZSpreadQuote();
        assertThat(zSpreadQuote.getValue()).isEqualTo(0.05);
        assertThat(zSpreadQuote.getTradeDate()).isEqualTo(LocalDate.of(2021, 10, 3));
        assertThat(zSpreadQuote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(zSpreadQuote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Nested
    public class BuilderTest {

        @Test
        public void testMinimalBuilder() {
            OASQuote quote = OASQuote.builder()
                .setOAS(0.05)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getValue()).isEqualTo(0.05);
            assertThat(quote.getDiscountCurveSymbol()).isEqualTo(Markets.defaultMarket().getDiscountCurveSymbol());
            assertThat(quote.getVolatilitySymbol()).isEqualTo(Markets.defaultMarket().getVolatilitySymbol());
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 28));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testMaximalBuilder() {
            OASQuote quote = OASQuote.builder()
                .setOAS(0.10)
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setVolatilitySymbol(volatilitySymbol)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDate(LocalDate.of(2021, 5, 31))
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .build();

            assertThat(quote.getValue()).isEqualTo(0.10);
            assertThat(quote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
            assertThat(quote.getVolatilitySymbol()).isEqualTo(volatilitySymbol);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 31));
            assertThat(quote.getMarket()).isEqualTo(Markets.US_TREASURY_BOND_MARKET);
        }

        @Test
        public void testBuilderWithSettleDelay() {
            OASQuote quote = OASQuote.builder()
                .setOAS(0.05)
                .setTradeDate(LocalDate.of(2021, 5, 27))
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
                OASQuote.builder()
                    .setTradeDate(LocalDate.of(2021, 5, 27))
                    .build();
            });
        }

        @Test
        public void testFailOnMissingTradeDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                OASQuote.builder()
                    .setOAS(0.05)
                    .build();
            });
        }
    }

}
