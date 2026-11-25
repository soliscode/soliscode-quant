/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverFailures;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.TestEngines;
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
        assertEquals(-0.20, bond.yieldFromQuote(quote, Scenario.empty()), YIELD_TOLERANCE);
        assertEquals(-0.20, bond.analyze(quote, Set.of(Measures.YIELD), Scenario.empty()).getDouble(Measures.YIELD),
            YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("an interest-at-maturity note's yield of 50% is exact, outside the default solver's bounds")
    void fiftyPercent() {
        // At 50%, the dirty price is 104 / 1.25^(2 * 184/365) = 83.0475463390880787..., the clean price
        // 81.0475463390880787...
        final InterestAtMaturityBond bond = note();
        final PriceQuote quote = priceQuote(81.04754633908808, SETTLE, DEFAULT);
        assertEquals(0.50, bond.yieldFromQuote(quote, Scenario.empty()), YIELD_TOLERANCE);
        final Measure<Double> onItsBasis = Measures.yield(bond.getYieldBasis());
        assertEquals(0.50, bond.analyze(quote, Set.of(onItsBasis), Scenario.empty()).getDouble(onItsBasis),
            YIELD_TOLERANCE);
        assertEquals(0.50, bond.analyze(quote, Set.of(Measures.YIELD), Scenario.empty()).getDouble(Measures.YIELD),
            YIELD_TOLERANCE);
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
        assertEquals(0.05424063116370809, bond.yieldFromQuote(quote, Scenario.empty()), YIELD_TOLERANCE);
        // The closed form does not depend on the solver's accuracy.
        assertEquals(0.05424063116370809, TestEngines.value(TestEngines.withYieldSolver(bond, Scenario.empty(),
            BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG), bond, quote, Measures.YIELD), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a closed-form yield outside a given solver configuration's bounds is refused")
    void outsideGivenBounds() {
        final InterestAtMaturityBond bond = note();
        final PriceQuote quote = priceQuote(81.04754633908808, SETTLE, DEFAULT);
        final SolverConfig given = new SolverConfig(1e-12, 100, -0.10, 0.20);
        // The engine reports the solver's failure as a MeasureException with it as its cause.
        assertThatThrownBy(() -> TestEngines.value(TestEngines.withYieldSolver(bond, Scenario.empty(), given), bond,
            quote, Measures.YIELD))
            .isInstanceOf(MeasureException.class)
            .satisfies(e -> SolverFailures.notBracketing(e.getCause()));
        // Within the bounds it is returned: 50% inside [-10%, 60%].
        assertEquals(0.50, TestEngines.value(TestEngines.withYieldSolver(bond, Scenario.empty(),
            new SolverConfig(1e-12, 100, -0.10, 0.60)), bond, quote, Measures.YIELD), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a present value of zero is refused by the solver")
    void presentValueOfZero() {
        // A clean price of -2 is a dirty price, the present value, of -2 + 2 = 0.
        final InterestAtMaturityBond bond = note();
        assertThatThrownBy(() -> bond.yieldFromQuote(priceQuote(-2.0, SETTLE, DEFAULT), Scenario.empty()))
            .isInstanceOf(MeasureException.class)
            .satisfies(e -> SolverFailures.notBracketing(e.getCause()));
    }

    @Test
    @DisplayName("settlement on the payment's date is refused before the closed form, with no payment left (#54)")
    void settlementOnPaymentDate() {
        final InterestAtMaturityBond bond = note();
        assertThatThrownBy(() -> bond.yieldFromQuote(priceQuote(100.0, MATURITY, DEFAULT), Scenario.empty()))
            .isInstanceOf(MeasureException.class)
            .cause()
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
        assertThatThrownBy(() -> bond.yieldFromQuote(priceQuote(99.0, LocalDate.of(2027, 3, 30), DEFAULT),
            Scenario.empty()))
            .isInstanceOf(MeasureException.class)
            .satisfies(e -> SolverFailures.notBracketing(e.getCause()));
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
            .satisfies(SolverFailures::notBracketing);
        assertEquals(0.50, CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), SETTLE.minusDays(1), SETTLE,
            price, bond.getYieldBasis(), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS,
            PriceConvention.CLEAN_PRICE, Scenario.empty(), Cashflow::getDate), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("options exercisable only on settlement or after the payment leave the closed form")
    void optionsOutsideTheWalk() {
        // Calls on the settlement date and after maturity are not in (settlement, maturity]: the price of 50%
        // (fiftyPercent), outside the default solver's bounds, still gives the closed form.
        final InterestAtMaturityBond bond = note();
        final List<EmbeddedOption> calls = List.of(
            new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(SETTLE, 0), false),
            new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(MATURITY.plusMonths(1), 0), false));
        assertEquals(0.50, CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), SETTLE.minusDays(1), SETTLE,
            81.04754633908808, bond.getYieldBasis(), calls, OptionConventions.ALL_OPTIMAL,
            PriceConvention.CLEAN_PRICE, Scenario.empty(), Cashflow::getDate), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a payment outside any coupon period is discounted on the yield basis, in closed form")
    void principalOnly() {
        // One principal payment of 100 on 15 January 2027, no coupon: no final coupon period holds settlement, so
        // the payment is discounted on the yield basis, Actual/365 Fixed compounded semiannually, t = 184/365. At
        // 50%, the price is 100 / 1.25^(2 * 184/365) = 79.8534099414308449789...
        final CashflowSchedule principal = CashflowSchedule.of(List.of(new FullPrincipalPayment(MATURITY)), 100.0);
        assertEquals(0.50, CashflowYieldCalculations.yieldFromPrice(principal, SETTLE.minusDays(1), SETTLE,
            79.85340994143084, note().getYieldBasis(), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS,
            PriceConvention.DIRTY_PRICE, Scenario.empty(), Cashflow::getDate), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a payment of nothing has no closed form, and the solver finds no bracket")
    void paymentOfNothing() {
        // The principal of a schedule with no notional pays 0: neither discount function carries an amount, so
        // there is no closed form, and the present value, 0 at every yield, never reaches the price.
        final CashflowSchedule nothing = CashflowSchedule.of(List.of(new FullPrincipalPayment(MATURITY)), 0.0);
        assertThatThrownBy(() -> CashflowYieldCalculations.yieldFromPrice(nothing, SETTLE.minusDays(1), SETTLE,
            90.0, note().getYieldBasis(), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS,
            PriceConvention.DIRTY_PRICE, Scenario.empty(), Cashflow::getDate))
            .satisfies(SolverFailures::notBracketing);
    }
}
