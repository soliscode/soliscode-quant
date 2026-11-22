/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for DefaultMarket")
public class DefaultMarketTest {

    private final Market market = Markets.DEFAULT_MARKET;

    @AfterEach
    public void cleanpDefaultSymbols() {
        Symbols.clearDefaultSymbols();
    }

    @Test
    public void testGetDefaultCalendar() {
        assertEquals(Calendars.WEEKENDS_ONLY, market.getDefaultCalendar());
    }

    @Test
    public void testGetDefaultSettlementDateOffset() {
        assertEquals(1, market.getDefaultSettleDelay());
    }

    @Test
    public void testGetDiscountCurveKeyc() {
        assertEquals(DefaultMarket.DEFAULT_DISCOUNT_KEY, market.getDiscountCurveSymbol());
    }

    @Test
    public void testGetDiscountCurveKeyAfterInitializaton() {
        Symbol<ZeroRateCurve> newDiscountRatesKey = Symbol.of("New Discount Rates", ZeroRateCurve.class);
        Symbols.setDiscountCurveSymbol(market, newDiscountRatesKey);
        assertEquals(newDiscountRatesKey, market.getDiscountCurveSymbol());
    }

    @Test
    public void testGetVolatilityKeyWithNoInitialization() {
        assertEquals(DefaultMarket.DEFAULT_VOLATILITY_KEY, market.getVolatilitySymbol());
    }

    @Test
    public void testGetVolatilityKeyAfterInitialization() {
        Symbol<FactorPath<Double>> newVolatilityKey = Symbol.ofGenericType("New Volatility", FactorPath.class);
        Symbols.setVolatilitySymbol(market, newVolatilityKey);
        assertEquals(newVolatilityKey, market.getVolatilitySymbol());
    }
}
