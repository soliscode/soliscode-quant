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

import org.apache.commons.math3.exception.NoBracketingException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// The closed-form yield of one payment left (F-006 design 10.4): where every cash flow kept after settlement is
/// discounted to one date T and no option can be exercised in (settlement, T], the yield is the basis's implied rate
/// of the payment over the present value, exact and, with no solver configuration given, unbounded. Each figure is
/// worked outside the code with Python's `decimal` at 40 digits; the working is in each test's comment.
@DisplayName("The yield of one payment left is the basis's closed form")
class OnePaymentYieldTest {

    /// A yield worked by hand, against one from a price given to double precision.
    private static final double YIELD_TOLERANCE = 1e-12;

    private static final BondMarket DEFAULT = Markets.DEFAULT_BOND_MARKET;
    private static final LocalDate ISSUE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2027, 1, 15);
    private static final LocalDate SETTLE = LocalDate.of(2026, 7, 15);

    /// A 4% note on 30/360, simple, 15 January 2026 to 15 January 2027: it pays 100 + 4 = 104 at maturity, and has
    /// accrued 4 * 180/360 = 2 on 15 July 2026. Its yields are on Actual/365 Fixed, compounded semiannually.
    private static InterestAtMaturityBond note(final LocalDate maturity, final InterestRateBasis yieldBasis) {
        return InterestAtMaturityBond.newBuilder()
            .setMarket(DEFAULT)
            .setFirstSettleDate(ISSUE)
            .setMaturityDate(maturity)
            .setAnnualRate(0.04)
            .setAccrualRateBasis(new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE,
                Frequency.ANNUAL))
            .setYieldBasis(yieldBasis)
            .setOfferingYield(0.04)
            .build();
    }

    private static InterestAtMaturityBond note() {
        return note(MATURITY, new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.PERIODIC,
            Frequency.SEMIANNUAL));
    }

    private static PriceQuote priceQuote(final double price, final LocalDate settle, final BondMarket market) {
        return new PriceQuote(price, settle.minusDays(1), settle, market);
    }

    @Test
    @DisplayName("an interest-at-maturity note's yield of -20% is exact, outside the default solver's bounds")
    void minusTwentyPercent() {
        // Settled 15 July 2026, t = 184/365 (Actual/365 Fixed to 15 January 2027). At -20%, the dirty price is
        // 104 / 0.9^(2 * 184/365) = 115.6556673315016972..., and the clean price 113.6556673315016972...
        final InterestAtMaturityBond bond = note();
        final PriceQuote quote = priceQuote(113.6556673315017, SETTLE, DEFAULT);
        assertEquals(-0.20, bond.yieldFromPrice(quote, Scenario.empty()), YIELD_TOLERANCE);
        assertEquals(-0.20, bond.yieldAnalysisFromPrice(quote, Scenario.empty()).getYield(), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("an interest-at-maturity note's yield of 50% is exact, outside the default solver's bounds")
    void fiftyPercent() {
        // At 50%, the dirty price is 104 / 1.25^(2 * 184/365) = 83.0475463390880787..., the clean price
        // 81.0475463390880787...
        final InterestAtMaturityBond bond = note();
        final PriceQuote quote = priceQuote(81.04754633908808, SETTLE, DEFAULT);
        assertEquals(0.50, bond.yieldFromPrice(quote, Scenario.empty()), YIELD_TOLERANCE);
        assertEquals(0.50, bond.yieldFromPrice(quote, bond.getYieldBasis(), Scenario.empty()), YIELD_TOLERANCE);
        assertEquals(0.50, bond.yieldAnalysisFromPrice(quote, Scenario.empty()).getYield(), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a municipal bond in its final period yields G-33(b)(i)(B)(1)'s closed form")
    void couponBondInFinalPeriod() {
        // A 5% municipal bond, 15 November 2020 to 15 November 2030, settled 3 September 2030 in its final period
        // (15 May to 15 November 2030): by 30/360, A = 4 * 30 - 12 = 108, E = 180, DSR = 72, M = 2. At P = 99.9,
        // G-33(b)(i)(B)(1): Y = [((RV/100 + R/M) - (P/100 + (A/E)(R/M))) / (P/100 + (A/E)(R/M))] * (M E / DSR)
        // = 0.0542406311637080867850...
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2020, 11, 15))
            .setMaturityDate(LocalDate.of(2030, 11, 15))
            .setAnnualRate(0.05)
            .build();
        final PriceQuote quote = priceQuote(99.9, LocalDate.of(2030, 9, 3), Markets.US_MUNICIPAL_BOND_MARKET);
        assertEquals(0.05424063116370809, bond.yieldFromPrice(quote, Scenario.empty()), YIELD_TOLERANCE);
        // The closed form does not depend on the solver's accuracy.
        assertEquals(0.05424063116370809,
            bond.yieldFromPrice(quote, Scenario.empty(), BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG),
            YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a closed-form yield outside a given solver configuration's bounds is refused")
    void outsideGivenBounds() {
        final InterestAtMaturityBond bond = note();
        final PriceQuote quote = priceQuote(81.04754633908808, SETTLE, DEFAULT);
        final SolverConfig given = new SolverConfig(1e-12, 100, -0.10, 0.20);
        assertThatThrownBy(() -> bond.yieldFromPrice(quote, Scenario.empty(), given))
            .isInstanceOf(NoBracketingException.class);
        assertThatThrownBy(() -> bond.yieldAnalysisFromPrice(quote, Scenario.empty(), given))
            .isInstanceOf(NoBracketingException.class);
        // Within the bounds it is returned: 50% inside [-10%, 60%].
        assertEquals(0.50, bond.yieldFromPrice(quote, Scenario.empty(), new SolverConfig(1e-12, 100, -0.10, 0.60)),
            YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a present value of zero is refused by the solver")
    void presentValueOfZero() {
        // A clean price of -2 is a dirty price, the present value, of -2 + 2 = 0.
        final InterestAtMaturityBond bond = note();
        assertThatThrownBy(() -> bond.yieldFromPrice(priceQuote(-2.0, SETTLE, DEFAULT), Scenario.empty()))
            .isInstanceOf(NoBracketingException.class);
    }

    @Test
    @DisplayName("settlement on the payment's date is refused before the closed form, with no payment left (#54)")
    void settlementOnPaymentDate() {
        final InterestAtMaturityBond bond = note();
        assertThatThrownBy(() -> bond.yieldFromPrice(priceQuote(100.0, MATURITY, DEFAULT), Scenario.empty()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("no cash flow remains");
    }

    @Test
    @DisplayName("no time to the payment by 30/360 falls back to the solver")
    void noTimeByThirty360() {
        // Maturity 31 March 2027, settled 30 March 2027, yields on 30/360 ISDA: D1 = 30, so D2 = 31 counts as 30,
        // and the year fraction is 0. The present value does not move with the yield, so the solver finds no
        // bracket; the closed form would have divided by no time.
        final InterestAtMaturityBond bond = note(LocalDate.of(2027, 3, 31),
            new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL));
        assertThatThrownBy(() -> bond.yieldFromPrice(priceQuote(99.0, LocalDate.of(2027, 3, 30), DEFAULT),
            Scenario.empty())).isInstanceOf(NoBracketingException.class);
    }

    @Test
    @DisplayName("an option exercisable before the payment falls back to the solver")
    void optionInTheWalk() {
        // The note's cash flows with a call at par on 15 October 2026, in (settlement, maturity]: the yield is
        // solved within the default bounds, [-10%, 20%], and the price of 50% (fiftyPercent) lies outside them, so
        // it is refused; without the call the same price gives the closed form, 50%.
        final InterestAtMaturityBond bond = note();
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(100.0,
            new EuropeanOptionStyle(LocalDate.of(2026, 10, 15), 0), false));
        final double price = 81.04754633908808;
        assertThatThrownBy(() -> CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), SETTLE.minusDays(1),
            SETTLE, price, bond.getYieldBasis(), call, OptionConventions.ONLY_OPTIMAL_CALLS,
            PriceConvention.CLEAN_PRICE, Scenario.empty(), Cashflow::getDate))
            .isInstanceOf(NoBracketingException.class);
        assertEquals(0.50, CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), SETTLE.minusDays(1), SETTLE,
            price, bond.getYieldBasis(), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS,
            PriceConvention.CLEAN_PRICE, Scenario.empty(), Cashflow::getDate), YIELD_TOLERANCE);
    }
}
