/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.us;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.Symbols;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests for USMunicipalBondMarket")
public class USMunicipalBondMarketTest {

    private BondMarket market = new USMunicipalBondMarket();

    @Test
    public void testToString() {
        assertThat(market.toString()).isEqualTo(market.getName());
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        assertTrue(market.equals(market));
        assertTrue(market.equals(new USMunicipalBondMarket()));
        assertFalse(market.equals(new USTreasuryBondMarket()));
        assertFalse(market.equals("Not a Market"));
        assertFalse(market.equals(null));
    }

    @Test
    public void testGetDefaultCalendar() {
        assertThat(market.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
    }

    @Test
    public void testGetDefaultSettlementDateOffset() {
        // T+1: MSRB Rules G-12(b) and G-15(b), as amended effective 28 May 2024 (T+2 before then).
        assertThat(market.getDefaultSettleDelay()).isEqualTo(1);
    }

    @Test
    public void testGetDefaultYieldBasis() {
        assertThat(market.getDefaultYieldBasis()).isEqualTo(InterestRateBases.US_MUNI_BOND);
    }

    @Test
    public void testGetDefaultCouponRateBasis() {
        // The coupon basis is the yield basis's day count and frequency with SIMPLE compounding (F-006 design 10.1;
        // ICMA Rule 251.1, SSCM and MSRB Rule G-33's coupon of 100 R/M); the yield basis stays PERIODIC.
        assertThat(market.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_MUNI_COUPON);
        assertThat(market.getDefaultCouponRateBasis().getCompounding()).isEqualTo(CompoundingMethod.SIMPLE);
        assertThat(market.getDefaultCouponRateBasis().getDayCount())
            .isEqualTo(InterestRateBases.US_MUNI_BOND.getDayCount());
        assertThat(market.getDefaultCouponRateBasis().getFrequency())
            .isEqualTo(InterestRateBases.US_MUNI_BOND.getFrequency());
    }

    @Test
    public void testgGetDefaultCallNoticeDays() {
        assertThat(market.getDefaultCallNoticeDays()).isEqualTo(30);
    }

    @Test
    public void testGetDefaultDateAdjustment() {
        assertThat(market.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.FOLLOWING);
    }

    @Test
    public void testGetDefaultRollConvention() {
        assertThat(market.getDefaultRollConvention()).isEqualTo(RollConventions.DEFAULT);
    }

    @Test
    public void testGetDefaultOptionConvention() {
        assertThat(market.getDefaultOptionConvention()).isEqualTo(OptionConventions.US_MUNICIPAL);
    }

    @Test
    public void testGetDefaultPriceConvention() {
        assertThat(market.getDefaultPriceConvention()).isEqualTo(PriceConvention.CLEAN_PRICE);
    }

    @Test
    public void testGetDiscountCurveSymbol() {
        assertThat(market.getDiscountCurveSymbol()).isEqualTo(Symbols.defaultDiscountSymbol(market.getName()));
    }

    @Test
    public void testGetVolatilitySymbol() {
        assertThat(market.getVolatilitySymbol()).isEqualTo(Symbols.defaultVolatilitySymbol(market.getName()));
    }
}
