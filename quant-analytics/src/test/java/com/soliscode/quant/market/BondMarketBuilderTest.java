/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Currency;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for BondMarket.Builder")
public class BondMarketBuilderTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Test
    public void testMinimalBuilder() {
        BondMarket market = BondMarket.builder().setCurrency(USD)
            .build();

        assertEquals(Calendars.NONE, market.getDefaultCalendar());
        assertEquals(0, market.getDefaultSettleDelay());
        assertEquals(InterestRateBases.DEFAULT, market.getDefaultYieldBasis());
        assertEquals(InterestRateBases.DEFAULT, market.getDefaultCouponRateBasis());
        assertEquals(0, market.getDefaultCallNoticeDays());
        assertEquals(DateAdjustments.NONE, market.getDefaultDateAdjustment());
        assertEquals(RollConventions.DEFAULT, market.getDefaultRollConvention());
        assertEquals(PriceConvention.CLEAN_PRICE, market.getDefaultPriceConvention());
        assertEquals(OptionConventions.FIRST_CALL, market.getDefaultOptionConvention());
    }

    @Test
    public void testCompleteBuilder() {
        BondMarket market = BondMarket.builder().setCurrency(USD)
            .setName("TestMarket")
            .setDefaultCalendar(Calendars.SIFMA_US)
            .setDefaultSettlementDateOffset(2)
            .setDefaultYieldBasis(InterestRateBases.US_MUNI_BOND)
            .setDefaultCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
            .setDefaultCallNoticeDays(30)
            .setDefaultDateAdjustment(DateAdjustments.FOLLOWING)
            .setDefaultRollConvention(RollConventions.NONE)
            .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE)
            .setDefaultOptionConvention(OptionConventions.ALL_ALWAYS)
            .build();

        assertEquals("TestMarket", market.getName());
        assertEquals(Calendars.SIFMA_US, market.getDefaultCalendar());
        assertEquals(2, market.getDefaultSettleDelay());
        assertEquals(InterestRateBases.US_MUNI_BOND, market.getDefaultYieldBasis());
        assertEquals(InterestRateBases.US_TREASURY_BOND, market.getDefaultCouponRateBasis());
        assertEquals(30, market.getDefaultCallNoticeDays());
        assertEquals(DateAdjustments.FOLLOWING, market.getDefaultDateAdjustment());
        assertEquals(RollConventions.NONE, market.getDefaultRollConvention());
        assertEquals(PriceConvention.DIRTY_PRICE, market.getDefaultPriceConvention());
        assertEquals(OptionConventions.ALL_ALWAYS, market.getDefaultOptionConvention());
    }

    @Test
    public void testCopy() {
        BondMarket.Builder builder = BondMarket.builder().setCurrency(USD)
            .setName("TestMarket")
            .setDefaultCalendar(Calendars.SIFMA_US)
            .setDefaultSettlementDateOffset(2)
            .setDefaultYieldBasis(InterestRateBases.US_MUNI_BOND)
            .setDefaultCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
            .setDefaultCallNoticeDays(30)
            .setDefaultDateAdjustment(DateAdjustments.FOLLOWING)
            .setDefaultRollConvention(RollConventions.NONE)
            .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE)
            .setDefaultOptionConvention(OptionConventions.ALL_ALWAYS);

        BondMarket market = builder.copy().build();

        assertEquals("TestMarket", market.getName());
        assertEquals(Calendars.SIFMA_US, market.getDefaultCalendar());
        assertEquals(2, market.getDefaultSettleDelay());
        assertEquals(InterestRateBases.US_MUNI_BOND, market.getDefaultYieldBasis());
        assertEquals(InterestRateBases.US_TREASURY_BOND, market.getDefaultCouponRateBasis());
        assertEquals(30, market.getDefaultCallNoticeDays());
        assertEquals(DateAdjustments.FOLLOWING, market.getDefaultDateAdjustment());
        assertEquals(RollConventions.NONE, market.getDefaultRollConvention());
        assertEquals(PriceConvention.DIRTY_PRICE, market.getDefaultPriceConvention());
        assertEquals(OptionConventions.ALL_ALWAYS, market.getDefaultOptionConvention());
    }

}
