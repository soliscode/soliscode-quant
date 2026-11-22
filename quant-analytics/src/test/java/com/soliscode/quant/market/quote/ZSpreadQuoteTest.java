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
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for ZSpreadQuote")
public class ZSpreadQuoteTest {
    private final Symbol<ZeroRateCurve> discountCurveSymbol = Symbol.of("Discount Curve", ZeroRateCurve.class);
    private final Symbol<ZeroRateCurve> otherDiscountCurveSymbol = Symbol.of("Other Discount Curve",
            ZeroRateCurve.class);
    private final Symbol<FactorPath<Double>> volatilitySymbol = Symbol.ofGenericType("Volatility", FactorPath.class);

    @Test
    public void testTradeDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, tradeDate,
                Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(0.05);
        assertThat(quote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testTradeAndSettleDateConstructor() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final LocalDate settleDate = LocalDate.of(2021, 10, 7);
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, tradeDate, settleDate,
                Markets.US_MUNICIPAL_BOND_MARKET);

        assertThat(quote.getValue()).isEqualTo(0.05);
        assertThat(quote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(quote.getTradeDate()).isEqualTo(tradeDate);
        assertThat(quote.getSettleDate()).isEqualTo(settleDate);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testConstructorThrowsOnNullTradeDate() {
        assertThatThrownBy(() -> new ZSpreadQuote(0.05, discountCurveSymbol, null, Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullDiscountCurveSymbol() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        assertThatThrownBy(() -> new ZSpreadQuote(0.05, null, tradeDate, Markets.US_MUNICIPAL_BOND_MARKET))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullSettleDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        assertThatThrownBy(() ->
            new ZSpreadQuote(0.05, discountCurveSymbol, tradeDate, null, Markets.US_MUNICIPAL_BOND_MARKET)
        ).isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testConstructorThrowsOnNullMarket() {
        assertThatThrownBy(() -> new ZSpreadQuote(0.05, discountCurveSymbol, LocalDate.of(2021, 10, 3), null))
            .isExactlyInstanceOf(NullPointerException.class);
    }

    @Test
    public void testWithTradeDate() {
        final LocalDate tradeDate = LocalDate.of(2021, 10, 3);
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, tradeDate,
                Markets.US_MUNICIPAL_BOND_MARKET);

        final LocalDate newTradeDate = LocalDate.of(2021, 11, 5);
        final ZSpreadQuote newQuote = quote.withTradeDate(newTradeDate);

        final LocalDate newSettleDate = Markets.US_MUNICIPAL_BOND_MARKET.getSettleDate(newTradeDate);
        assertThat(newQuote.getValue()).isEqualTo(0.05);
        assertThat(newQuote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
        assertThat(newQuote.getTradeDate()).isEqualTo(newTradeDate);
        assertThat(newQuote.getSettleDate()).isEqualTo(newSettleDate);
        assertThat(newQuote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Test
    public void testWithTradeDateReturnsSameInstanceForEqualDates() {
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, LocalDate.of(2021, 10, 3),
            Markets.US_MUNICIPAL_BOND_MARKET);
        final ZSpreadQuote newQuote = quote.withTradeDate(LocalDate.of(2021, 10, 3));
        assertThat(newQuote).isSameAs(quote);
    }

    @Test
    public void testHashCode() {
        final ZSpreadQuote.Builder builder = ZSpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        ZSpreadQuote quote = builder.build();
        assertThat(quote.hashCode()).isEqualTo(quote.hashCode()); // Test for stability
        assertThat(quote.hashCode()).isEqualTo(builder.build().hashCode());

        ZSpreadQuote differentPrice = builder.copy().setSpread(0.10).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentPrice.hashCode());

        ZSpreadQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentTradeDate.hashCode());

        ZSpreadQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.hashCode()).isNotEqualTo(differentMarket.hashCode());
    }

    @Test
    public void testEquals() {
        final ZSpreadQuote.Builder builder = ZSpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET);

        ZSpreadQuote quote = builder.build();
        assertThat(quote.equals(quote)).isTrue();
        assertThat(quote.equals(builder.build())).isTrue();

        ZSpreadQuote differentSpread = builder.copy().setSpread(0.10).build();
        assertThat(quote.equals(differentSpread)).isFalse();

        ZSpreadQuote differentCurve = builder.copy().setDiscountCurveSymbol(otherDiscountCurveSymbol).build();
        assertThat(quote.equals(differentCurve)).isFalse();

        ZSpreadQuote differentTradeDate = builder.copy().setTradeDate(LocalDate.of(2021, 10, 4)).build();
        assertThat(quote.equals(differentTradeDate)).isFalse();

        ZSpreadQuote differentMarket = builder.copy().setMarket(Markets.US_TREASURY_BOND_MARKET).build();
        assertThat(quote.equals(differentMarket)).isFalse();
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEqualsForDifferentTypes() {
        final ZSpreadQuote quote = ZSpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 10, 3))
                .setDiscountCurveSymbol(discountCurveSymbol)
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
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, date, Markets.US_MUNICIPAL_BOND_MARKET);

        String string = quote.toString();
        assertThat(string).contains(ZSpreadQuote.class.getSimpleName());
        assertThat(string).contains(String.valueOf(0.05));
        assertThat(string).contains(date.toString());
        assertThat(string).contains(Markets.US_MUNICIPAL_BOND_MARKET.toString());
    }

    @Test
    public void testGetValue() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getValue()).isEqualTo(0.05);
    }

    @Test
    public void testGetDate() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getTradeDate()).isEqualTo(date);
    }

    @Test
    public void testGetMarket() {
        final LocalDate date = LocalDate.of(2021, 10, 3);
        final ZSpreadQuote quote = new ZSpreadQuote(0.05, discountCurveSymbol, date, Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(quote.getMarket()).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET);
    }

    @Nested
    public class BuilderTest {

        @Test
        public void testMinimalBuilder() {
            ZSpreadQuote quote = ZSpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getValue()).isEqualTo(0.05);
            assertThat(quote.getDiscountCurveSymbol()).isEqualTo(Markets.defaultMarket().getDiscountCurveSymbol());
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 28));
            assertThat(quote.getMarket()).isEqualTo(Markets.defaultMarket());
        }

        @Test
        public void testMaximalBuilder() {
            ZSpreadQuote quote = ZSpreadQuote.builder()
                .setSpread(0.10)
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setSettleDate(LocalDate.of(2021, 5, 31))
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .build();

            assertThat(quote.getValue()).isEqualTo(0.10);
            assertThat(quote.getDiscountCurveSymbol()).isEqualTo(discountCurveSymbol);
            assertThat(quote.getTradeDate()).isEqualTo(LocalDate.of(2021, 5, 27));
            assertThat(quote.getSettleDate()).isEqualTo(LocalDate.of(2021, 5, 31));
            assertThat(quote.getMarket()).isEqualTo(Markets.US_TREASURY_BOND_MARKET);
        }

        @Test
        public void testBuilderWithSettleDelay() {
            ZSpreadQuote quote = ZSpreadQuote.builder()
                .setSpread(0.05)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .setDiscountCurveSymbol(discountCurveSymbol)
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
        public void testBuilderFromYieldQuote() {
            ZSpreadQuote original = new ZSpreadQuote(0.05, discountCurveSymbol, LocalDate.of(2021, 5, 27),
                    Markets.defaultBondMarket());
            ZSpreadQuote copy = ZSpreadQuote.builder(original).build();
            assertThat(copy).isEqualTo(original);

            YieldQuote yieldQuote = new YieldQuote(0.5, LocalDate.of(2021, 5, 27), Markets.defaultBondMarket());
            ZSpreadQuote copy2 = ZSpreadQuote.builder(yieldQuote)
                    .setSpread(0.05)
                    .setDiscountCurveSymbol(discountCurveSymbol)
                    .build();
            assertThat(copy2).isEqualTo(original);
        }

        @Test
        public void testBuilderFromOASQuote() {
            OASQuote oasQuote = new OASQuote(0.5, discountCurveSymbol, volatilitySymbol, LocalDate.of(2021, 5, 27),
                    Markets.defaultBondMarket());
            ZSpreadQuote actual = ZSpreadQuote.builder(oasQuote)
                    .setSpread(0.05)
                    .setDiscountCurveSymbol(discountCurveSymbol)
                    .build();

            ZSpreadQuote expected = new ZSpreadQuote(0.05, discountCurveSymbol, LocalDate.of(2021, 5, 27),
                    Markets.defaultBondMarket());

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        public void testBuilderFromInstrument() {
            FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
                .setAnnualRate(0.04)
                .setFirstSettleDate(LocalDate.of(2020, 5, 1))
                .setMaturityDate(LocalDate.of(2025, 5, 1))
                .build();

            ZSpreadQuote quote = ZSpreadQuote.builder(bond)
                .setSpread(98.25)
                .setDiscountCurveSymbol(discountCurveSymbol)
                .setTradeDate(LocalDate.of(2021, 5, 27))
                .build();

            assertThat(quote.getMarket()).isEqualTo(bond.getMarket());
        }
        @Test
        public void testFailOnMissingPrice() {
            assertThrows(IncompleteBuilderException.class, () -> {
                ZSpreadQuote.builder()
                    .setTradeDate(LocalDate.of(2021, 5, 27))
                    .setDiscountCurveSymbol(discountCurveSymbol)
                    .build();
            });
        }

        @Test
        public void testFailOnMissingTradeDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                ZSpreadQuote.builder()
                    .setSpread(0.05)
                    .setDiscountCurveSymbol(discountCurveSymbol)
                    .build();
            });
        }
    }
}
