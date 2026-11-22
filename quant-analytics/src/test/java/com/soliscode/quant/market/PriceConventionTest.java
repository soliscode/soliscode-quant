/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for PriceConvention")
public class PriceConventionTest {

    @Test
    public void testCleanPrice() {
        assertEquals(102.5, PriceConvention.CLEAN_PRICE.presentValueFromPrice(100.0, 2.5));
        assertEquals(100.0, PriceConvention.CLEAN_PRICE.priceFromPresentValue(102.5, 2.5));
    }

    @Test
    public void testDirtyPrice() {
        assertEquals(100.0, PriceConvention.DIRTY_PRICE.presentValueFromPrice(100.0, 2.5));
        assertEquals(102.5, PriceConvention.DIRTY_PRICE.priceFromPresentValue(102.5, 2.5));
    }
}
