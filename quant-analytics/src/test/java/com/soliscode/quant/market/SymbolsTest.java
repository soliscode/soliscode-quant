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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Test for Symbols")
public class SymbolsTest {
    @AfterEach
    public void cleanUpDefaultKeys() {
        Symbols.clearDefaultSymbols();
    }

    @Test
    public void testSetDiscountCurveKey() {
        Symbol<ZeroRateCurve> expectedNewKey = Symbol.of("New Key", ZeroRateCurve.class);
        Symbols.setDiscountCurveSymbol(Markets.DEFAULT_BOND_MARKET, expectedNewKey);
        Symbol<ZeroRateCurve> actualNewKey = Symbols.getDiscountCurveSymbol(Markets.DEFAULT_BOND_MARKET);
        assertEquals(expectedNewKey, actualNewKey);
    }

    @Test
    public void testSetDiscountCurveKeyTwiceFails() {
        Symbols.setDiscountCurveSymbol(Markets.DEFAULT_BOND_MARKET, Symbol.of("First Key", ZeroRateCurve.class));
        assertThrows(UnsupportedOperationException.class, () -> {
            Symbols.setDiscountCurveSymbol(Markets.DEFAULT_BOND_MARKET, Symbol.of("Second Key", ZeroRateCurve.class));
        });
    }

    @Test
    public void testSetDiscountCurveSymbolFailsAfterGet() {
        Symbols.getDiscountCurveSymbol(Markets.DEFAULT_BOND_MARKET);
        assertThrows(UnsupportedOperationException.class, () -> {
            Symbols.setDiscountCurveSymbol(Markets.DEFAULT_BOND_MARKET, Symbol.of("New Key", ZeroRateCurve.class));
        });
    }

    @Test
    public void testSetVolatilitySymbol() {
        Symbol<FactorPath<Double>> expectedNewKey = Symbol.ofGenericType("New Key", FactorPath.class);
        Symbols.setVolatilitySymbol(Markets.DEFAULT_BOND_MARKET, expectedNewKey);
        Symbol<FactorPath<Double>> actualNewKey = Symbols.getVolatilitySymbol(Markets.DEFAULT_BOND_MARKET);
        assertEquals(expectedNewKey, actualNewKey);
    }

    @Test
    public void testSetVolatilitySymbolTwiceFails() {
        Symbols.setVolatilitySymbol(Markets.DEFAULT_BOND_MARKET, Symbol.ofGenericType("First Key", FactorPath.class));
        assertThrows(UnsupportedOperationException.class, () -> {
            Symbols.setVolatilitySymbol(Markets.DEFAULT_BOND_MARKET,
                Symbol.ofGenericType("Second Key", FactorPath.class));
        });
    }

    @Test
    public void testSetVolatilitySymbolFailsAfterGet() {
        Symbols.getVolatilitySymbol(Markets.DEFAULT_BOND_MARKET);
        assertThrows(UnsupportedOperationException.class, () -> {
            Symbols.setVolatilitySymbol(Markets.DEFAULT_BOND_MARKET,
                Symbol.ofGenericType("New Key", FactorPath.class));
        });
    }
}
