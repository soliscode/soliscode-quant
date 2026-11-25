/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond's analytic from a scenario without the curve it needs throws the [MissingFactorException] that `Bond`'s
/// Javadoc names, carrying the missing symbol and naming it in its message (#56). Until #56 `Scenario.requireFactor`
/// threw a plain `NoSuchElementException`, which the documented catch missed; `MissingFactorException` extends it, so
/// a caller who caught that still does. Since #74 the analytics are the facade's, which throws the engine's
/// [MeasureException] with the `MissingFactorException` as its cause (F-001 design section 10).
///
/// The bond is a 5% annual coupon bond on the default market from 15 January 2026 to 15 January 2030, its terms
/// immaterial: each analytic fails at the lookup of the market's discount curve, before any figure is worked.
@DisplayName("A bond's analytic from a scenario without its curve fails for MissingFactorException, naming the curve")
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
    @DisplayName("each curve analytic fails with a MissingFactorException cause, the discount curve's symbol")
    void curveAnalyticsThrowMissingFactorException() {
        final Bond bond = bond();
        final Scenario empty = Scenario.empty();
        final List<Executable> analytics = List.of(
                () -> bond.presentValue(TRADE, empty),
                () -> bond.presentValueFromQuote(Quote.ofZSpread(0.01, TRADE, MARKET), empty),
                () -> bond.zSpreadFromQuote(new PriceQuote(100.0, TRADE, SETTLE, MARKET), empty));
        assertAll(analytics.stream().map(analytic -> (Executable) () -> {
            final MeasureException thrown = assertThrows(MeasureException.class, analytic);
            assertEquals(MeasureErrorKind.MISSING_DATA, thrown.getKind());
            final MissingFactorException e = assertInstanceOf(MissingFactorException.class, thrown.getCause());
            assertEquals(MARKET.getDiscountCurveSymbol(), e.getFactorKey());
            assertTrue(e.getMessage().contains(MARKET.getDiscountCurveSymbol().getKey()), e.getMessage());
        }));
    }

    @Test
    @DisplayName("the cause is a NoSuchElementException, as the exception was before #74")
    void missingFactorIsNoSuchElement() {
        final Bond bond = bond();
        final MeasureException e = assertThrows(MeasureException.class,
                () -> bond.presentValue(TRADE, Scenario.empty()));
        final NoSuchElementException cause = assertInstanceOf(NoSuchElementException.class, e.getCause());
        assertInstanceOf(MissingFactorException.class, cause);
    }
}
