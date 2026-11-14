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
import java.util.Map;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// A bond's yield, z-spread and OAS from a price are refused when no cash flow remains after the settlement date
/// (#54), through every method of [Bond] that solves for one from a price, and the quote switches that take a price.
/// A cash flow scheduled on the settlement date is the seller's (F-006 design section 2), so a settlement on maturity
/// leaves none, as one after it does. Until #54 each gave 0, a yield or spread a caller could not tell from a real
/// one. The bonds are a 5% semiannual coupon bond, a 4% interest-at-maturity note and a zero-coupon bond, each
/// maturing on 15 January 2028; the scenario holds the market's curve and volatility, so a refusal is not for want
/// of either.
@DisplayName("A bond's yield, z-spread and OAS refuse when no cash flow remains after settlement")
class NoCashflowRemainingBondTest {

    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET;
    private static final LocalDate ISSUE = LocalDate.of(2025, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2028, 1, 15);
    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    private static List<Bond> bonds() {
        return List.of(
                FixedCouponBond.builder()
                    .setMarket(MARKET.withBasis(BASIS))
                    .setBasis(BASIS)
                    .setFirstSettleDate(ISSUE)
                    .setMaturityDate(MATURITY)
                    .setAnnualRate(0.05)
                    .build(),
                InterestAtMaturityBond.newBuilder()
                    .setMarket(MARKET)
                    .setFirstSettleDate(ISSUE)
                    .setMaturityDate(MATURITY)
                    .setAnnualRate(0.04)
                    .setAccrualRateBasis(new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE,
                        Frequency.ANNUAL))
                    .setYieldBasis(BASIS)
                    .setOfferingYield(0.04)
                    .build(),
                ZeroCouponBond.newBuilder()
                    .setMarket(MARKET)
                    .setFirstSettleDate(ISSUE)
                    .setMaturityDate(MATURITY)
                    .setOfferingYield(0.04)
                    .build());
    }

    private static Scenario scenario(final Bond bond, final LocalDate settle) {
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(settle).setBasis(BASIS)
                .addPoint(0.25, 0.05).addPoint(30.0, 0.05).build();
        return Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(), curve)
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
    }

    private static Map.Entry<String, ThrowingCallable> call(final String name, final ThrowingCallable callable) {
        return Map.entry(name, callable);
    }

    /// The calls of one bond and settlement date, by name.
    private static Map<String, ThrowingCallable> calls(final Bond bond, final LocalDate settle) {
        final Scenario s = scenario(bond, settle);
        final PriceQuote q = new PriceQuote(100.0, settle.minusDays(1), settle, bond.getMarket());
        return Map.ofEntries(
                call("yieldFromQuote", () -> bond.yieldFromQuote(q, s)),
                call("yieldAnalysisFromQuote", () -> bond.yieldAnalysisFromQuote(q, s)),
                call("yieldFromPrice", () -> bond.yieldFromPrice(q, s)),
                call("yieldAnalysisFromPrice", () -> bond.yieldAnalysisFromPrice(q, s)),
                call("yieldFromPrice, config", () -> bond.yieldFromPrice(q, s,
                        BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG)),
                call("yieldAnalysisFromPrice, config", () -> bond.yieldAnalysisFromPrice(q, s,
                        BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG)),
                call("yieldFromPrice, basis", () -> bond.yieldFromPrice(q, BASIS, s)),
                call("zSpreadFromQuote", () -> bond.zSpreadFromQuote(q, s)),
                call("zSpreadAnalysisFromQuote", () -> bond.zSpreadAnalysisFromQuote(q, s)),
                call("zSpreadFromPrice", () -> bond.zSpreadFromPrice(q, s)),
                call("zSpreadAnalysisFromPrice", () -> bond.zSpreadAnalysisFromPrice(q, s)),
                call("oasFromQuote", () -> bond.oasFromQuote(q, s)),
                call("oasAnalysisFromQuote", () -> bond.oasAnalysisFromQuote(q, s)),
                call("oasFromPrice", () -> bond.oasFromPrice(q, s)),
                call("oasAnalysisFromPrice", () -> bond.oasAnalysisFromPrice(q, s)));
    }

    @ParameterizedTest(name = "settled {0}")
    @ValueSource(strings = {"2028-01-15", "2028-03-15"})
    @DisplayName("every method refuses, naming the settlement date, settled on and after maturity")
    void everyMethodRefuses(final String settleDate) {
        final LocalDate settle = LocalDate.parse(settleDate);
        for (final Bond bond : bonds()) {
            calls(bond, settle).forEach((name, call) -> assertThatThrownBy(call)
                    .as(bond.getClass().getSimpleName() + "." + name)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("settleDate: " + settle)
                    .hasMessageContaining("no cash flow remains"));
        }
    }
}
