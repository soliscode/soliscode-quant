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

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond's analytic from a scenario without the curve it needs throws the [MissingFactorException] that `Bond`'s
/// Javadoc names, carrying the missing symbol and naming it in its message (#56). Until #56 `Scenario.requireFactor`
/// threw a plain `NoSuchElementException`, which the documented catch missed; `MissingFactorException` extends it, so
/// a caller who caught that still does.
///
/// The bond is a 5% annual coupon bond on the default market from 15 January 2026 to 15 January 2030, its terms
/// immaterial: each analytic fails at the lookup of the market's discount curve, before any figure is worked.
@DisplayName("A bond's analytic from a scenario without its curve throws MissingFactorException, naming the curve")
class MissingFactorBondTest {

    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET;
    private static final LocalDate TRADE = LocalDate.of(2026, 1, 14);
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    private static Bond bond() {
        return FixedCouponBond.builder()
                .setMarket(MARKET)
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(SETTLE.plusYears(4))
                .setAnnualRate(0.05)
                .build();
    }

    @Test
    @DisplayName("each curve analytic throws MissingFactorException with the discount curve's symbol")
    void curveAnalyticsThrowMissingFactorException() {
        final Bond bond = bond();
        final Scenario empty = Scenario.empty();
        final List<Executable> analytics = List.of(
                () -> bond.presentValue(TRADE, empty),
                () -> bond.presentValueFromQuote(Quote.ofZSpread(0.01, TRADE, MARKET), empty),
                () -> bond.zSpreadFromPrice(new PriceQuote(100.0, TRADE, SETTLE, MARKET), empty));
        assertAll(analytics.stream().map(analytic -> (Executable) () -> {
            final MissingFactorException e = assertThrows(MissingFactorException.class, analytic);
            assertEquals(MARKET.getDiscountCurveSymbol(), e.getFactorKey());
            assertTrue(e.getMessage().contains(MARKET.getDiscountCurveSymbol().getKey()), e.getMessage());
        }));
    }

    @Test
    @DisplayName("the exception is a NoSuchElementException, so a caller who caught that still catches it")
    void missingFactorIsNoSuchElement() {
        final Bond bond = bond();
        final NoSuchElementException e = assertThrows(NoSuchElementException.class,
                () -> bond.presentValue(TRADE, Scenario.empty()));
        assertInstanceOf(MissingFactorException.class, e);
    }
}
