/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverFailures;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// What the OAS solve does when the solver fails (F-007, the user's decision on #24): a failure other than a missing
/// bracket is the solver's own, and a missing bracket where the domain lowered the solver's upper bound is refused as
/// needing an OAS above it.
///
/// The domain bounded above is simple discounting's (the bank-discount rate of Treasury bills, 31 CFR Part 356,
/// Appendix B): the discount factor 1 - r t is positive only where r t < 1. On a caller's lattice of one ten-year
/// step, a node's rate must stay below 10%, so on a curve flat at 6% at zero volatility the OAS must stay below 4%,
/// under the solver's upper bound of 20%.
@DisplayName("The OAS solve's failures")
class OASBracketFallbackTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 15);

    private static final InterestRateBasis COUPON_BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
        CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    private static final InterestRateBasis DISCOUNT_BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
        CompoundingMethod.SIMPLE_DISCOUNT, Frequency.ANNUAL);

    /// A 5% semiannual bond from 15 March 2026 to 15 March 2028.
    private static CashflowSchedule bond() {
        return bond(100.0);
    }

    private static CashflowSchedule bond(final double notional) {
        final FixedRate coupon = new FixedRate(0.05, COUPON_BASIS);
        return CashflowSchedule.of(List.of(
            new FixedCoupon(coupon, SETTLE, SETTLE.plusMonths(6)),
            new FixedCoupon(coupon, SETTLE.plusMonths(6), SETTLE.plusMonths(12)),
            new FixedCoupon(coupon, SETTLE.plusMonths(12), SETTLE.plusMonths(18)),
            new FixedCoupon(coupon, SETTLE.plusMonths(18), SETTLE.plusMonths(24)),
            new FullPrincipalPayment(SETTLE.plusMonths(24))), notional);
    }

    private static RateLattice tenYearStep() {
        final ZeroRateCurve curve = new ZeroRateCurve.Builder()
            .setBaseDate(SETTLE)
            .setBasis(DISCOUNT_BASIS)
            .addPoint(0.25, 0.06)
            .addPoint(30.0, 0.06)
            .build();
        return new RateLattice(List.of(SETTLE, SETTLE.plusYears(10)), curve, new ConstantFactorPath<>(0.0));
    }

    @Test
    @DisplayName("a price below the value at the domain's upper bound is refused as needing an OAS above it")
    void priceNeedsAnOASAboveTheDomain() {
        // At the highest OAS the domain allows, every flow is discounted by 1 - r t with r t below 1 over at most
        // two years, so the bond is still worth more than 1 per 100.
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
            () -> CashflowOASCalculations.oasFromPrice(bond(), SETTLE, SETTLE, 1.0, tenYearStep(), List.of(),
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE,
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG));
        assertTrue(e.getMessage().startsWith("presentValue:"), e.getMessage());
        assertTrue(e.getMessage().contains("needs an OAS above"), e.getMessage());
        SolverFailures.notBracketing(e.getCause());
    }

    /// The bond paid the other way: -1 is beyond the domain's bound as 1 is, and -250 beyond the solver's as 250 is.
    @Test
    @DisplayName("a negative notional is refused on the side that the positive one is")
    void negativeNotional() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> oas(bond(-100.0), -1.0)).getMessage()
            .contains("needs an OAS above"));
        SolverFailures.notBracketing(assertThrows(SolverException.class, () -> oas(bond(-100.0), -250.0)));
        SolverFailures.notBracketing(assertThrows(SolverException.class, () -> oas(bond(), 250.0)));
    }

    private static double oas(final CashflowSchedule cashflows, final double price) {
        return CashflowOASCalculations.oasFromPrice(cashflows, SETTLE, SETTLE, price, tenYearStep(), List.of(),
            OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE,
            BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
    }

    @Test
    @DisplayName("a solver failure other than a missing bracket is the solver's own")
    void otherSolverFailure() {
        // One evaluation cannot both bracket and solve.
        final SolverConfig oneEvaluation = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-15, 1e-15, 1,
            -0.10, 0.20);
        SolverFailures.tooManyEvaluations(assertThrows(SolverException.class,
            () -> CashflowOASCalculations.oasFromPrice(bond(), SETTLE, SETTLE, 101.0, tenYearStep(), List.of(),
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE,
                oneEvaluation)));
    }
}
