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
package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// Yield, z-spread and OAS solved from a price or a present value are refused when no cash flow remains after the
/// settlement date (#54), in every overload: there is no yield or spread to solve for, and a result of zero could
/// not be told from a yield or spread of zero. A cash flow scheduled on the settlement date is the seller's
/// (`CashflowSchedule.remaining`, F-006 design section 2), so a settlement on the last cash flow leaves none, as one
/// after it does. Until #54 each returned 0.
///
/// Yield to worst from a price is refused alike. The cut-off is `remaining`'s, by scheduled date, so a schedule with
/// coupons left but no principal payment is solved, and a last payment scheduled before settlement but paid after it
/// is refused.
///
/// The bond is 5% semiannual on 100, from 15 January 2025 to 15 January 2028, on 30/360; the zero-coupon figures
/// are on its maturity date and notional.
@DisplayName("Yield, z-spread and OAS refuse when no cash flow remains after settlement")
class NoCashflowRemainingCalcsTest {

    private static final LocalDate MATURITY = LocalDate.of(2028, 1, 15);
    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final List<EmbeddedOption> OPTIONS = List.of();
    private static final OptionConvention CONVENTION = OptionConventions.ONLY_OPTIMAL_CALLS;
    private static final PriceConvention DIRTY = PriceConvention.DIRTY_PRICE;
    private static final Scenario SCENARIO = Scenario.empty();
    private static final SolverConfig YIELD_CONFIG = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG;
    private static final SolverConfig SPREAD_CONFIG = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG;
    private static final FactorPath<Double> VOLATILITY = new ConstantFactorPath<>(0.0);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS.withCompounding(CompoundingMethod.SIMPLE));

    private static CashflowSchedule cashflows() {
        return FixedCouponBond.builder()
                .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(BASIS))
                .setBasis(BASIS)
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(MATURITY)
                .setAnnualRate(0.05)
                .build()
                .getCashflows();
    }

    private static ZeroRateCurve curve(final LocalDate settle) {
        return new ZeroRateCurve.Builder().setBaseDate(settle).setBasis(BASIS).addPoint(0.25, 0.05)
                .addPoint(30.0, 0.05).build();
    }

    private static Map.Entry<String, ThrowingCallable> call(final String name, final ThrowingCallable callable) {
        return Map.entry(name, callable);
    }

    /// The calls of one settlement date, by name.
    private static Map<String, ThrowingCallable> calls(final LocalDate settle) {
        final CashflowSchedule cf = cashflows();
        final LocalDate trade = settle.minusDays(1);
        final ZeroRateCurve curve = curve(settle);
        final RateLattice lattice = new RateLattice(List.of(settle, settle.plusYears(1)), curve, VOLATILITY);
        final List<LocalDate> periods = List.of(MATURITY.minusMonths(6), MATURITY);
        return Map.ofEntries(
                call("yieldFromPrice, config", () -> CashflowYieldCalculations.yieldFromPrice(cf, trade, settle,
                        100.0, BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO, YIELD_CONFIG)),
                call("yieldFromPrice, config, discountTo", () -> CashflowYieldCalculations.yieldFromPrice(cf,
                        trade, settle, 100.0, BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO, YIELD_CONFIG,
                        Cashflow::getDate)),
                call("yieldFromPrice", () -> CashflowYieldCalculations.yieldFromPrice(cf, trade, settle, 100.0,
                        BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO)),
                call("yieldFromPrice, discountTo", () -> CashflowYieldCalculations.yieldFromPrice(cf, trade,
                        settle, 100.0, BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO, Cashflow::getDate)),
                call("yieldAnalysisFromPrice, config", () -> CashflowYieldCalculations.yieldAnalysisFromPrice(cf,
                        trade, settle, 100.0, BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO, YIELD_CONFIG)),
                call("yieldAnalysisFromPrice, config, discountTo", () ->
                        CashflowYieldCalculations.yieldAnalysisFromPrice(cf, trade, settle, 100.0, BASIS, OPTIONS,
                                CONVENTION, DIRTY, SCENARIO, YIELD_CONFIG, Cashflow::getDate)),
                call("yieldAnalysisFromPrice", () -> CashflowYieldCalculations.yieldAnalysisFromPrice(cf, trade,
                        settle, 100.0, BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO)),
                call("yieldAnalysisFromPrice, discountTo", () -> CashflowYieldCalculations.yieldAnalysisFromPrice(
                        cf, trade, settle, 100.0, BASIS, OPTIONS, CONVENTION, DIRTY, SCENARIO, Cashflow::getDate)),
                call("yieldFromPresentValue, config", () -> CashflowYieldCalculations.yieldFromPresentValue(cf,
                        trade, settle, 100.0, BASIS, OPTIONS, CONVENTION, SCENARIO, YIELD_CONFIG)),
                call("yieldFromPresentValue, config, discountTo", () ->
                        CashflowYieldCalculations.yieldFromPresentValue(cf, trade, settle, 100.0, BASIS, OPTIONS,
                                CONVENTION, SCENARIO, YIELD_CONFIG, Cashflow::getDate)),
                call("yieldFromPresentValue", () -> CashflowYieldCalculations.yieldFromPresentValue(cf, trade,
                        settle, 100.0, BASIS, OPTIONS, CONVENTION, SCENARIO)),
                call("yieldFromPresentValue, discountTo", () -> CashflowYieldCalculations.yieldFromPresentValue(
                        cf, trade, settle, 100.0, BASIS, OPTIONS, CONVENTION, SCENARIO, Cashflow::getDate)),
                call("zSpreadFromPrice", () -> CashflowZSpreadCalculations.zSpreadFromPrice(cf, trade, settle,
                        100.0, curve, OPTIONS, CONVENTION, SCENARIO, DIRTY, SPREAD_CONFIG)),
                call("zSpreadAnalysisFromPrice", () -> CashflowZSpreadCalculations.zSpreadAnalysisFromPrice(cf,
                        trade, settle, 100.0, curve, OPTIONS, CONVENTION, SCENARIO, DIRTY, SPREAD_CONFIG)),
                call("zSpreadFromPresentValue", () -> CashflowZSpreadCalculations.zSpreadFromPresentValue(cf,
                        trade, settle, 100.0, curve, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG)),
                call("oasFromPrice, curve", () -> CashflowOASCalculations.oasFromPrice(cf, trade, settle, 100.0,
                        curve, VOLATILITY, OPTIONS, CONVENTION, SCENARIO, DIRTY, SPREAD_CONFIG)),
                call("oasFromPrice, lattice", () -> CashflowOASCalculations.oasFromPrice(cf, trade, settle,
                        100.0, lattice, OPTIONS, CONVENTION, SCENARIO, DIRTY, SPREAD_CONFIG)),
                call("oasAnalysisFromPrice, curve", () -> CashflowOASCalculations.oasAnalysisFromPrice(cf, trade,
                        settle, 100.0, curve, VOLATILITY, OPTIONS, CONVENTION, SCENARIO, DIRTY, SPREAD_CONFIG)),
                call("oasAnalysisFromPrice, lattice", () -> CashflowOASCalculations.oasAnalysisFromPrice(cf,
                        trade, settle, 100.0, lattice, OPTIONS, CONVENTION, SCENARIO, DIRTY, SPREAD_CONFIG)),
                call("oasFromPresentValue, curve", () -> CashflowOASCalculations.oasFromPresentValue(cf, trade,
                        settle, 100.0, curve, VOLATILITY, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG)),
                call("oasFromPresentValue, lattice", () -> CashflowOASCalculations.oasFromPresentValue(cf, trade,
                        settle, 100.0, lattice, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG)),
                call("yieldToWorstFromPrice", () -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(cf, 100.0,
                        BASIS, trade, settle, DIRTY, OPTIONS)),
                call("yieldToWorstFromPriceAnalysis", () ->
                        CashflowYieldToWorstCalculations.yieldToWorstFromPriceAnalysis(cf, 100.0, BASIS, trade, settle,
                                OPTIONS, DIRTY)),
                call("discount yieldFromPrice, config", () -> DiscountBondYieldCalculations.yieldFromPrice(
                        MATURITY, 100.0, 100.0, BASIS, settle, OPTIONS, CONVENTION, YIELD_CONFIG)),
                call("discount yieldFromPrice, trade, config", () -> DiscountBondYieldCalculations.yieldFromPrice(
                        MATURITY, 100.0, 100.0, BASIS, trade, settle, periods, OPTIONS, CONVENTION, YIELD_CONFIG)),
                call("discount yieldFromPrice, trade", () -> DiscountBondYieldCalculations.yieldFromPrice(
                        MATURITY, 100.0, 100.0, BASIS, trade, settle, periods, OPTIONS, CONVENTION)),
                call("discount yieldFromPriceAnalysis, config", () ->
                        DiscountBondYieldCalculations.yieldFromPriceAnalysis(MATURITY, 100.0, 100.0, BASIS, settle,
                                OPTIONS, CONVENTION, YIELD_CONFIG)),
                call("discount yieldFromPriceAnalysis, trade, config", () ->
                        DiscountBondYieldCalculations.yieldFromPriceAnalysis(MATURITY, 100.0, 100.0, BASIS, trade,
                                settle, periods, OPTIONS, CONVENTION, YIELD_CONFIG)),
                call("discount yieldFromPriceAnalysis, trade", () ->
                        DiscountBondYieldCalculations.yieldFromPriceAnalysis(MATURITY, 100.0, 100.0, BASIS, trade,
                                settle, periods, OPTIONS, CONVENTION)),
                call("discount yieldFromPresentValue, config", () ->
                        DiscountBondYieldCalculations.yieldFromPresentValue(MATURITY, 100.0, 100.0, BASIS, settle,
                                OPTIONS, CONVENTION, YIELD_CONFIG)),
                call("discount yieldFromPresentValue, trade, config", () ->
                        DiscountBondYieldCalculations.yieldFromPresentValue(MATURITY, 100.0, 100.0, BASIS, trade,
                                settle, periods, OPTIONS, CONVENTION, YIELD_CONFIG)));
    }

    @ParameterizedTest(name = "settled {0}")
    @ValueSource(strings = {"2028-01-15", "2028-03-15"})
    @DisplayName("every overload refuses, naming the settlement date, settled on and after the last cash flow")
    void everyOverloadRefuses(final String settleDate) {
        final LocalDate settle = LocalDate.parse(settleDate);
        calls(settle).forEach((name, call) -> assertThatThrownBy(call)
                .as(name)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("settleDate: " + settle)
                .hasMessageContaining("no cash flow remains"));
    }

    @Test
    @DisplayName("an interest-only schedule with coupons left is solved for a z-spread and an OAS, where it gave 0")
    void interestOnlyIsSolved() {
        // Two 5% coupons, paid 15 July 2026 and 15 January 2027, and no principal payment, settled 16 March 2026.
        // Before #54 the z-spread and the OAS looked for a final redemption, found none and gave 0. The present value
        // already values such a schedule, so each spread priced at 1% solves back to 1%, to the solver's accuracy.
        final LocalDate settle = LocalDate.of(2026, 3, 16);
        final CashflowSchedule interestOnly = CashflowSchedule.of(List.of(
                new FixedCoupon(COUPON, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2026, 7, 15), LocalDate.of(2027, 1, 15))), 100.0);
        final ZeroRateCurve curve = curve(settle);
        final double zSpreadPv = CashflowZSpreadCalculations.presentValueFromZSpread(interestOnly, settle, settle,
                0.01, curve, OPTIONS, CONVENTION, SCENARIO);
        assertEquals(0.01, CashflowZSpreadCalculations.zSpreadFromPresentValue(interestOnly, settle, settle,
                zSpreadPv, curve, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG), SPREAD_CONFIG.getAccuracy());
        final double oasPv = CashflowOASCalculations.presentValueFromOAS(interestOnly, settle, settle, 0.01, curve,
                VOLATILITY, OPTIONS, CONVENTION, SCENARIO);
        assertEquals(0.01, CashflowOASCalculations.oasFromPresentValue(interestOnly, settle, settle, oasPv, curve,
                VOLATILITY, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG), SPREAD_CONFIG.getAccuracy());
    }

    @Test
    @DisplayName("a last payment scheduled before settlement but paid after it leaves none to solve for")
    void scheduledBeforePaidAfter() {
        // The principal is scheduled on Saturday 15 January 2028 and paid on Monday 17 January. Settled on Sunday the
        // 16th it is the seller's (F-006 design section 2), so nothing remains. Before #54 the yield, z-spread and OAS
        // judged by the payment date, after settlement, and solved on a present value of nothing.
        final LocalDate settle = LocalDate.of(2028, 1, 16);
        final CashflowSchedule late = CashflowSchedule.of(List.of(
                new FullPrincipalPayment(LocalDate.of(2028, 1, 17), MATURITY)), 100.0);
        final ZeroRateCurve curve = curve(settle);
        final Map<String, ThrowingCallable> calls = Map.ofEntries(
                call("yield", () -> CashflowYieldCalculations.yieldFromPresentValue(late, settle, settle, 100.0,
                        BASIS, OPTIONS, CONVENTION, SCENARIO)),
                call("z-spread", () -> CashflowZSpreadCalculations.zSpreadFromPresentValue(late, settle, settle,
                        100.0, curve, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG)),
                call("OAS", () -> CashflowOASCalculations.oasFromPresentValue(late, settle, settle, 100.0, curve,
                        VOLATILITY, OPTIONS, CONVENTION, SCENARIO, SPREAD_CONFIG)));
        calls.forEach((name, call) -> assertThatThrownBy(call)
                .as(name)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("settleDate: " + settle)
                .hasMessageContaining("no cash flow remains"));
    }
}
