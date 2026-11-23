/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Currency;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.us.USTreasuryBondMarket;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for CustomBondMarket")
public class CustomBondMarketTest {

    private static final Currency USD = Currency.getInstance("USD");

    private static final Symbol<ZeroRateCurve> DISCOUNT_CURVE_SYMBOL = Symbol.of("ExpectedSymbol", ZeroRateCurve.class);
    private static final Symbol<FactorPath<Double>> VOLATILITY_SYMBOL =
            Symbol.ofGenericType("Vol Symbol", FactorPath.class);

    private final BondMarket market = new CustomBondMarket("TestMarket", Calendars.SIFMA_US,
        5, InterestRateBases.US_MUNI_BOND, InterestRateBases.US_TREASURY_BOND, 10, DateAdjustments.NEAREST,
        RollConventions.END_OF_MONTH, OptionConventions.ALL_ALWAYS, PriceConvention.DIRTY_PRICE, USD);

    @Test
    public void testGetName() {
        assertEquals("TestMarket", market.getName());
    }

    @Test
    public void testGetDefaultCalendar() {
        assertEquals(Calendars.SIFMA_US, market.getDefaultCalendar());
    }

    @Test
    public void testGetDefaultSettlementDateOffset() {
        assertEquals(5, market.getDefaultSettleDelay());
    }

    @Test
    public void testGetDefaultYieldBasis() {
        assertEquals(InterestRateBases.US_MUNI_BOND, market.getDefaultYieldBasis());
    }

    @Test
    public void testGetDefaultCouponRateBasis() {
        assertEquals(InterestRateBases.US_TREASURY_BOND, market.getDefaultCouponRateBasis());
    }

    @Test
    public void testGetDefaultCallNoticeDays() {
        assertEquals(10, market.getDefaultCallNoticeDays());
    }

    @Test
    public void testGetDefaultDateAdjustment() {
        assertEquals(DateAdjustments.NEAREST, market.getDefaultDateAdjustment());
    }

    @Test
    public void testGetDefaultRollConvention() {
        assertEquals(RollConventions.END_OF_MONTH, market.getDefaultRollConvention());
    }

    @Test
    public void testGetDefaultOptionConvention() {
        assertEquals(OptionConventions.ALL_ALWAYS, market.getDefaultOptionConvention());
    }

    @Test
    public void testGetDefaultPriceConvention() {
        assertEquals(PriceConvention.DIRTY_PRICE, market.getDefaultPriceConvention());
    }

    @Test
    public void testGetDiscountCurveSymbol() {
        Symbols.setDiscountCurveSymbolIfAbsent(market, DISCOUNT_CURVE_SYMBOL);
        final Symbol<ZeroRateCurve> actualSymbol = market.getDiscountCurveSymbol();
        assertThat(actualSymbol).isEqualTo(DISCOUNT_CURVE_SYMBOL);
    }

    @Test
    public void testToString() {
        final String string = market.toString();
        assertThat(string).contains(market.getName());
        assertThat(string).contains(market.getDefaultCalendar().toString());
        assertThat(string).contains(String.valueOf(market.getDefaultSettleDelay()));
        assertThat(string).contains(market.getDefaultYieldBasis().toString());
        assertThat(string).contains(market.getDefaultCouponRateBasis().toString());
        assertThat(string).contains(String.valueOf(market.getDefaultCallNoticeDays()));
        assertThat(string).contains(market.getDefaultDateAdjustment().toString());
        assertThat(string).contains(market.getDefaultRollConvention().toString());
        assertThat(string).contains(market.getDefaultOptionConvention().toString());
        assertThat(string).contains(market.getDefaultPriceConvention().toString());
    }

    @Test
    public void testEquals() {
        CustomBondMarket.Builder builder = CustomBondMarket.builder(market);

        assertThat(market.equals(market)).isTrue();

        BondMarket same = builder.build();
        assertThat(market.equals(same)).isTrue();

        BondMarket differentName = builder.copy()
            .setName("Different Name")
            .build();
        assertThat(market.equals(differentName)).isFalse();

        BondMarket differentCalendar = builder.copy()
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY)
            .build();
        assertThat(market.equals(differentCalendar)).isFalse();

        BondMarket differentDateAdjustment = builder.copy()
            .setDateAdjustment(DateAdjustments.MODIFIED_PRECEDING)
            .build();
        assertThat(market.equals(differentDateAdjustment)).isFalse();

        BondMarket differentCalllNoticeDays = builder.copy()
            .setDefaultCallNoticeDays(20)
            .build();
        assertThat(market.equals(differentCalllNoticeDays)).isFalse();

        BondMarket differentCouponRateBasis = builder.copy()
            .setDefaultCouponRateBasis(InterestRateBases.US_MUNI_BOND)
            .build();
        assertThat(market.equals(differentCouponRateBasis)).isFalse();

        BondMarket differentYieldBasis = builder.copy()
            .setDefaultYieldBasis(InterestRateBases.US_TREASURY_BOND)
            .build();
        assertThat(market.equals(differentYieldBasis)).isFalse();

        BondMarket differentOptionConvention = builder.copy()
            .setDefaultOptionConvention(OptionConventions.FIRST_CALL)
            .build();
        assertThat(market.equals(differentOptionConvention)).isFalse();

        BondMarket differentRollConvention = builder.copy()
            .setDefaultRollConvention(RollConventions.NONE)
            .build();
        assertThat(market.equals(differentRollConvention)).isFalse();

        BondMarket differentPriceConvention = builder.copy()
            .setDefaultPriceConvention(PriceConvention.CLEAN_PRICE)
            .build();
        assertThat(market.equals(differentPriceConvention)).isFalse();

        BondMarket differentSettleDelay = builder.copy()
            .setDefaultSettleDelay(3)
            .build();
        assertThat(market.equals(differentSettleDelay)).isFalse();

        Market defaultMarket = new DefaultMarket();
        BondMarket bondMarket = CustomBondMarket.builder().setCurrency(USD)
            .setName(defaultMarket.getName())
            .setDefaultSettleDelay(defaultMarket.getDefaultSettleDelay())
            .build();
        assertThat(bondMarket.equals(defaultMarket)).isFalse();

        BondMarket ustMarket = new USTreasuryBondMarket();
        assertThat(market.equals(ustMarket)).isFalse();
    }

    @Test
    public void testGetDiscountLatticeSymbol() {
        Symbols.setDiscountCurveSymbolIfAbsent(market, DISCOUNT_CURVE_SYMBOL);
        final Symbol<RateLattice> expectedLatticeSymbol = Symbol.of("ExpectedSymbol", RateLattice.class);
        final Symbol<RateLattice> actualLatticeSymbol = market.getDiscountLatticeSymbol();
        assertThat(actualLatticeSymbol).isEqualTo(expectedLatticeSymbol);
    }

    @Test
    public void testGetVolatilitySymbol() {
        Symbols.setVolatilitySymbolIfAbsent(market, VOLATILITY_SYMBOL);
        final Symbol<FactorPath<Double>> actualSymbol = market.getVolatilitySymbol();
        assertThat(actualSymbol).isEqualTo(VOLATILITY_SYMBOL);
    }

    @Nested
    @DisplayName("Tests for CustomBondMarket.Builder")
    class BuilderTest {

        @Test
        public void testMinimalBuilder() {
            final CustomBondMarket minimal = CustomBondMarket.builder().setCurrency(USD).build();
            assertThat(minimal.getDefaultCalendar()).isEqualTo(Calendars.DEFAULT);
            assertThat(minimal.getDefaultCallNoticeDays()).isEqualTo(0);
            assertThat(minimal.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.DEFAULT);
            assertThat(minimal.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.DEFAULT);
            assertThat(minimal.getDefaultOptionConvention()).isEqualTo(OptionConventions.DEFAULT);
            assertThat(minimal.getDefaultPriceConvention()).isEqualTo(PriceConvention.CLEAN_PRICE);
            assertThat(minimal.getDefaultRollConvention()).isEqualTo(RollConventions.DEFAULT);
            assertThat(minimal.getDefaultSettleDelay()).isEqualTo(1);
            assertThat(minimal.getDefaultYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
        }

        @Test
        public void testMaximalBuilder() {
            final CustomBondMarket maximal = CustomBondMarket.builder().setCurrency(USD)
                .setDefaultCalendar(Calendars.SIFMA_US)
                .setDefaultCallNoticeDays(20)
                .setDefaultCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
                .setDateAdjustment(DateAdjustments.MODIFIED_PRECEDING)
                .setDefaultOptionConvention(OptionConventions.FIRST_CALL)
                .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE)
                .setDefaultRollConvention(RollConventions.NONE)
                .setDefaultYieldBasis(InterestRateBases.US_MUNI_BOND)
                .setDefaultSettleDelay(3)
                .build();

            assertThat(maximal.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
            assertThat(maximal.getDefaultCallNoticeDays()).isEqualTo(20);
            assertThat(maximal.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_TREASURY_BOND);
            assertThat(maximal.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.MODIFIED_PRECEDING);
            assertThat(maximal.getDefaultOptionConvention()).isEqualTo(OptionConventions.FIRST_CALL);
            assertThat(maximal.getDefaultPriceConvention()).isEqualTo(PriceConvention.DIRTY_PRICE);
            assertThat(maximal.getDefaultRollConvention()).isEqualTo(RollConventions.NONE);
            assertThat(maximal.getDefaultSettleDelay()).isEqualTo(3);
            assertThat(maximal.getDefaultYieldBasis()).isEqualTo(InterestRateBases.US_MUNI_BOND);
        }

        @Test
        public void testCopyConstructor() {
            final CustomBondMarket.Builder original = CustomBondMarket.builder().setCurrency(USD)
                .setDefaultCalendar(Calendars.SIFMA_US)
                .setDefaultCallNoticeDays(20)
                .setDefaultCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
                .setDateAdjustment(DateAdjustments.MODIFIED_PRECEDING)
                .setDefaultOptionConvention(OptionConventions.FIRST_CALL)
                .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE)
                .setDefaultRollConvention(RollConventions.NONE)
                .setDefaultSettleDelay(3);

            final CustomBondMarket copy = CustomBondMarket.builder(original).build();

            assertThat(copy.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
            assertThat(copy.getDefaultCallNoticeDays()).isEqualTo(20);
            assertThat(copy.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_TREASURY_BOND);
            assertThat(copy.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.MODIFIED_PRECEDING);
            assertThat(copy.getDefaultOptionConvention()).isEqualTo(OptionConventions.FIRST_CALL);
            assertThat(copy.getDefaultPriceConvention()).isEqualTo(PriceConvention.DIRTY_PRICE);
            assertThat(copy.getDefaultRollConvention()).isEqualTo(RollConventions.NONE);
            assertThat(copy.getDefaultSettleDelay()).isEqualTo(3);
            assertThat(copy.getDefaultYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
        }

        @Test
        public void testExampleConstructor() {
            final CustomBondMarket original = CustomBondMarket.builder().setCurrency(USD)
                .setDefaultCalendar(Calendars.SIFMA_US)
                .setDefaultCallNoticeDays(20)
                .setDefaultCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
                .setDateAdjustment(DateAdjustments.MODIFIED_PRECEDING)
                .setDefaultOptionConvention(OptionConventions.FIRST_CALL)
                .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE)
                .setDefaultRollConvention(RollConventions.NONE)
                .setDefaultSettleDelay(3)
                .build();

            final CustomBondMarket copy = CustomBondMarket.builder(original).build();

            assertThat(copy.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
            assertThat(copy.getDefaultCallNoticeDays()).isEqualTo(20);
            assertThat(copy.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_TREASURY_BOND);
            assertThat(copy.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.MODIFIED_PRECEDING);
            assertThat(copy.getDefaultOptionConvention()).isEqualTo(OptionConventions.FIRST_CALL);
            assertThat(copy.getDefaultPriceConvention()).isEqualTo(PriceConvention.DIRTY_PRICE);
            assertThat(copy.getDefaultRollConvention()).isEqualTo(RollConventions.NONE);
            assertThat(copy.getDefaultSettleDelay()).isEqualTo(3);
            assertThat(copy.getDefaultYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
        }

        @Test
        public void testCopy() {
            final CustomBondMarket.Builder original = CustomBondMarket.builder().setCurrency(USD)
                .setDefaultCalendar(Calendars.SIFMA_US)
                .setDefaultCallNoticeDays(20)
                .setDefaultCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
                .setDateAdjustment(DateAdjustments.MODIFIED_PRECEDING)
                .setDefaultOptionConvention(OptionConventions.FIRST_CALL)
                .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE)
                .setDefaultRollConvention(RollConventions.NONE)
                .setDefaultSettleDelay(3);

            final CustomBondMarket.Builder copy = original.copy();


            CustomBondMarket copyBondMarket = copy.build();

            assertThat(copyBondMarket.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
            assertThat(copyBondMarket.getDefaultCallNoticeDays()).isEqualTo(20);
            assertThat(copyBondMarket.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_TREASURY_BOND);
            assertThat(copyBondMarket.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.MODIFIED_PRECEDING);
            assertThat(copyBondMarket.getDefaultOptionConvention()).isEqualTo(OptionConventions.FIRST_CALL);
            assertThat(copyBondMarket.getDefaultPriceConvention()).isEqualTo(PriceConvention.DIRTY_PRICE);
            assertThat(copyBondMarket.getDefaultRollConvention()).isEqualTo(RollConventions.NONE);
            assertThat(copyBondMarket.getDefaultSettleDelay()).isEqualTo(3);
            assertThat(copyBondMarket.getDefaultYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
        }

    }
}
