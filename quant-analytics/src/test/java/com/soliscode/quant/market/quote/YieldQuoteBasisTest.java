/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.market.quote;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.Markets;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/// A yield quote may name the basis of its yield (F-006 design section 3.6).
@DisplayName("The basis of a YieldQuote")
class YieldQuoteBasisTest {

    private static final InterestRateBasis DISCOUNT = new InterestRateBasis(DayCounts.ACTUAL_360,
        CompoundingMethod.SIMPLE_DISCOUNT, Frequency.SEMIANNUAL);
    private static final LocalDate TRADE = LocalDate.of(2026, 3, 2);
    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 3);

    @Test
    @DisplayName("a quote names its basis, and a quote without one has none")
    void basis() {
        final YieldQuote named = new YieldQuote(0.05, TRADE, SETTLE, Markets.US_TREASURY_BOND_MARKET, DISCOUNT);
        assertThat(named.getBasis()).contains(DISCOUNT);
        assertThat(new YieldQuote(0.05, TRADE, SETTLE, Markets.US_TREASURY_BOND_MARKET).getBasis()).isEmpty();
    }

    @Test
    @DisplayName("quotes differing only in basis are not equal")
    void equality() {
        final YieldQuote named = new YieldQuote(0.05, TRADE, SETTLE, Markets.US_TREASURY_BOND_MARKET, DISCOUNT);
        final YieldQuote plain = new YieldQuote(0.05, TRADE, SETTLE, Markets.US_TREASURY_BOND_MARKET);
        assertNotEquals(plain, named);
        assertNotEquals(named, plain);
        final YieldQuote same = new YieldQuote(0.05, TRADE, SETTLE, Markets.US_TREASURY_BOND_MARKET, DISCOUNT);
        assertEquals(named, same);
        assertEquals(named.hashCode(), same.hashCode());
    }

    @Test
    @DisplayName("the builder, a builder from a quote and a new trade date keep the basis")
    void builderAndCopies() {
        final YieldQuote built = YieldQuote.builder()
            .setYield(0.05)
            .setTradeDate(TRADE)
            .setSettleDate(SETTLE)
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setBasis(DISCOUNT)
            .build();
        assertThat(built.getBasis()).contains(DISCOUNT);
        assertEquals(built, YieldQuote.builder(built).build());
        assertThat(built.withTradeDate(TRADE.plusDays(1)).getBasis()).contains(DISCOUNT);
    }
}
