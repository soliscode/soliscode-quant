/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.Markets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests for QuoteTypeNotSupported")
public class QuoteTypeNotSupportedTest {

    @Test
    public void testDefaultConstructor() {
        Exception exception = new QuoteTypeNotSupported();
        assertEquals(null, exception.getMessage());
    }

    @Test
    public void testMessageConstructor() {
        Exception exception = new QuoteTypeNotSupported("A Test Message");
        assertTrue(exception.getMessage().contains("A Test Message"));
    }

    @Test
    public void testQuoteConstructor() {
        PriceQuote quote = new PriceQuote(97.25, LocalDate.of(2021, 10, 3), Markets.US_MUNICIPAL_BOND_MARKET);
        Exception exception = new QuoteTypeNotSupported(quote);
        assertTrue(exception.getMessage().contains(quote.toString()));
    }
}
