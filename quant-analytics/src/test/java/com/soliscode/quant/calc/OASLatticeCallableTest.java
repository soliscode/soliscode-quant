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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.BermudanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// A callable bond's price and OAS on a binomial tree (F-007, #24): F. J. Fabozzi's example of a 6.5% four-year
/// annual-pay bond, on a tree with 10% volatility calibrated to on-the-run par yields of 3.5%, 4.2%, 4.7% and 5.2%,
/// as the CFA Institute curriculum reading "Valuation and Analysis of Bonds with Embedded Options" carries it. Its
/// values, 104.643 option-free and 102.899 callable at 100 at the end of years 1, 2 and 3, are confirmed by P. Stutz,
/// "CFA Level II Fixed Income Review", CFA Society Los Angeles, October 2024, slide 24
/// (https://www.cfala.org/files/PStutz_L2_Fixed_Income_24(2).pdf): "call option = 104.643 − 102.899 = 1.744". No
/// source read for #24 prints the example's tree or an OAS for it (F-007 requirements D-5), so the OAS figures are
/// worked by hand on the tree that reproduces the published values.
///
/// The curve: the zeros bootstrapped by hand from the par yields, annual compounding. With P_n the discount factor to
/// year n, a par bond's coupon c_n gives P_n = (1 − c_n (P_1 + … + P_{n−1})) / (1 + c_n), and the zero rate is
/// P_n^(−1/n) − 1: 3.5%, 4.214802573956…%, 4.735244719241…% and 5.270595397335…%. One step discounts by 1/(1 + r),
/// the branches are 1/2, and adjacent rates at a level are in the ratio e^(2 × 0.1) (BDT at Δt = 1). The tree, worked
/// by hand in Python's `decimal` to 40 digits: 3.5%; 5.4289%, 4.4448%; 7.0053%, 5.7354%, 4.6958%; 9.1986%, 7.5312%,
/// 6.1660%, 5.0483%. A Schweser answer key for the same reading corroborates two of its nodes, 4.4448% and 6.1660%.
/// A call at 100 is exercised where the value after the coupon exceeds 100, as Fabozzi's rule has it.
///
/// Tolerances: 5e-4 against the published values, half the third decimal printed; 1e-8 per 100 against the hand
/// figures, which the calibration's accuracy allows (F-007 design section 7); and the spread solver's 1e-5 for an
/// OAS solved from a price.
@DisplayName("A callable bond's price and OAS on a binomial tree, Fabozzi's example")
class OASLatticeCallableTest {

    private static final double PUBLISHED_TOLERANCE = 5e-4;
    private static final double HAND_TOLERANCE = 1e-8;
    private static final double OAS_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();

    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    /// The coupon accrues on a simple basis, so each pays exactly 6.5 on 100.
    private static final FixedRate COUPON = new FixedRate(0.065, ANNUAL.withCompounding(CompoundingMethod.SIMPLE));

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    /// The zeros bootstrapped from the par yields.
    private static final double[] ZEROS = {0.035, 0.04214802573956358794, 0.04735244719241049100,
        0.05270595397335355336};

    /// Option-free, at OAS 0: 104.6430977313102204750173021899835804269 (Fabozzi: 104.643).
    private static final double STRAIGHT = 104.6430977313102204750173021899835804269;
    /// Callable at 100 at the end of years 1 to 3, at OAS 0: 102.8985507246376811594202898550724637681 (Fabozzi:
    /// 102.899).
    private static final double CALLABLE = 102.8985507246376811594202898550724637681;
    /// At OAS 35 bp, added to every node's rate: option-free and callable.
    private static final double STRAIGHT_AT_35 = 103.3816368247004049983630787375529483599;
    private static final double CALLABLE_AT_35 = 102.2180086347205845684009495187996064501;
    /// At OAS 50 bp.
    private static final double STRAIGHT_AT_50 = 102.8471833823947917324674931627765306108;
    private static final double CALLABLE_AT_50 = 101.8820342500533967485401754193853395149;

    private static LocalDate year(final int n) {
        return SETTLE.plusYears(n);
    }

    private static CashflowSchedule bond() {
        final List<Cashflow> cashflows = new ArrayList<>();
        for (int n = 1; n <= 4; n++) {
            cashflows.add(new FixedCoupon(COUPON, year(n - 1), year(n)));
        }
        cashflows.add(new FullPrincipalPayment(year(4)));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    private static List<EmbeddedOption> callableAtPar() {
        return List.of(new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(year(1), year(2),
                year(3)), 0), false));
    }

    private static ZeroRateCurve curve() {
        final ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(ANNUAL);
        for (int n = 1; n <= 4; n++) {
            builder.addPoint(n, ZEROS[n - 1]);
        }
        return builder.build();
    }

    private static double price(final double oas, final List<EmbeddedOption> options) {
        return CashflowOASCalculations.priceFromOAS(bond(), SETTLE, SETTLE, oas, curve(),
                new ConstantFactorPath<>(0.10), options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.DIRTY_PRICE);
    }

    private static double oas(final double price) {
        return CashflowOASCalculations.oasFromPrice(bond(), SETTLE, SETTLE, price, curve(),
                new ConstantFactorPath<>(0.10), callableAtPar(), OptionConventions.ONLY_OPTIMAL_CALLS,
                Scenario.empty(), PriceConvention.DIRTY_PRICE, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
    }

    @Test
    @DisplayName("the option-free and callable values are Fabozzi's 104.643 and 102.899")
    void publishedValues() {
        assertEquals(104.643, price(0.0, List.of()), PUBLISHED_TOLERANCE);
        assertEquals(102.899, price(0.0, callableAtPar()), PUBLISHED_TOLERANCE);
        assertEquals(STRAIGHT, price(0.0, List.of()), HAND_TOLERANCE);
        assertEquals(CALLABLE, price(0.0, callableAtPar()), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("at an OAS of 35 bp and 50 bp the values are the hand calculation's")
    void valuesAtAnOAS() {
        assertEquals(STRAIGHT_AT_35, price(0.0035, List.of()), HAND_TOLERANCE);
        assertEquals(CALLABLE_AT_35, price(0.0035, callableAtPar()), HAND_TOLERANCE);
        assertEquals(STRAIGHT_AT_50, price(0.005, List.of()), HAND_TOLERANCE);
        assertEquals(CALLABLE_AT_50, price(0.005, callableAtPar()), HAND_TOLERANCE);
    }

    @Test
    @DisplayName("the OAS solved from the hand calculation's prices is 35 bp and 50 bp")
    void oasFromPrice() {
        assertEquals(0.0035, oas(CALLABLE_AT_35), OAS_TOLERANCE);
        assertEquals(0.005, oas(CALLABLE_AT_50), OAS_TOLERANCE);
    }
}
