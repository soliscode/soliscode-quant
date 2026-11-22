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
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The default solver settings of F-001 design section 12.4 (R-26): their methods and residuals, and a 30-year
/// bullet's yield solved within them (section 18, "The solver").
///
/// The bond: 5% semiannual coupons on 100, 2.5 each on the 30/360 day count of ISDA 2006 section 4.16(f), from
/// 15 January 2026 to maturity on 15 January 2056, settled on its first coupon date, so no interest has accrued and
/// every payment is a whole number of periods away. At a yield y compounded semiannually its price is the annuity
/// 2.5 × (1 − v^60) / (y/2) + 100 × v^60, v = 1/(1 + y/2) (Fabozzi, *Bond Markets, Analysis, and Strategies*,
/// chapter 2), worked here from that formula, not by the code.
@DisplayName("The default solver settings")
class SolverDefaultsTest {

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    private static CashflowSchedule thirtyYearBullet() {
        final FixedRate coupon = new FixedRate(0.05, BASIS);
        final List<Cashflow> cashflows = new ArrayList<>();
        for (int k = 0; k < 60; k++) {
            cashflows.add(new FixedCoupon(coupon, SETTLE.plusMonths(6L * k), SETTLE.plusMonths(6L * (k + 1))));
        }
        cashflows.add(new FullPrincipalPayment(SETTLE.plusYears(30)));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    private static double annuityPrice(final double yield) {
        final double v60 = Math.pow(1.0 + yield / 2.0, -60);
        return 2.5 * (1.0 - v60) / (yield / 2.0) + 100.0 * v60;
    }

    @Test
    @DisplayName("Each default sets its method and its residual")
    void defaultsSetMethodAndResidual() {
        assertEquals(SolverMethod.NEWTON_BISECTION,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getMethod().orElseThrow());
        assertEquals(SolverMethod.NEWTON_BISECTION,
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getMethod().orElseThrow());
        assertEquals(SolverMethod.BRENT, BondCalculations.DEFAULT_OAS_SOLVER_CONFIG.getMethod().orElseThrow());
        assertEquals(1e-6, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getFunctionAccuracy());
        assertEquals(1e-6, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getFunctionAccuracy());
        assertEquals(1e-6, BondCalculations.DEFAULT_OAS_SOLVER_CONFIG.getFunctionAccuracy());
        assertEquals(20, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getMaxEvals());
        assertEquals(20, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getMaxEvals());
        assertEquals(100, BondCalculations.DEFAULT_OAS_SOLVER_CONFIG.getMaxEvals());
    }

    /// The residual of 1e-6 per 100 holds a 30-year bond's yield to about 1e-6 / |dP/dy|: under 1e-9 at 2% to 6%,
    /// where dP/dy is over 1,000, and about 5e-9 at 15%, where it is near 220. The solve's last Newton step,
    /// converging quadratically, lands far closer than either bound, so the yield is asserted to 1e-9 at each,
    /// within the 20 evaluations of the default.
    @Test
    @DisplayName("A 30-year bullet's yield converges within the default yield solver")
    void thirtyYearBulletYieldConverges() {
        final CashflowSchedule bond = thirtyYearBullet();
        for (final double yield : new double[] {0.05, 0.06, 0.02, 0.15}) {
            final double solved = CashflowYieldCalculations.yieldFromPrice(bond, SETTLE, SETTLE, annuityPrice(yield),
                    BASIS, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, PriceConvention.DIRTY_PRICE,
                    Scenario.empty(), BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
            assertEquals(yield, solved, 1e-9, "yield " + yield);
        }
    }
}
