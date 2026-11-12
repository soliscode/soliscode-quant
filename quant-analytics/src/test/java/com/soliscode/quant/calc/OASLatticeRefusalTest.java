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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// What the OAS calculations refuse (F-007 requirements R-11 and R-13a, the user's decision D-3 on #24): a lattice
/// that does not start on the settlement date or ends before the last cash flow, and an OAS at which a node's rate
/// leaves the rate basis's domain. Each gave a wrong value without saying so before #24.
///
/// The bond: 5% semiannual coupons on 100 from 15 January 2025 to 15 January 2028, on the 30/360 day count of ISDA
/// 2006 section 4.16(f), settled on 15 March 2026, on a curve flat at 5% compounded semiannually.
@DisplayName("What the OAS calculations refuse")
class OASLatticeRefusalTest {

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);
    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 15);

    private static CashflowSchedule bullet() {
        return CashflowSchedule.of(List.of(
                new FixedCoupon(COUPON, LocalDate.of(2025, 1, 15), LocalDate.of(2025, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2025, 7, 15), LocalDate.of(2026, 1, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2026, 7, 15), LocalDate.of(2027, 1, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2027, 1, 15), LocalDate.of(2027, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2027, 7, 15), LocalDate.of(2028, 1, 15)),
                new FullPrincipalPayment(LocalDate.of(2028, 1, 15))), 100.0);
    }

    private static RateLattice lattice(final List<LocalDate> dates) {
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(dates.getFirst()).setBasis(BASIS)
                .addPoint(0.25, 0.05).addPoint(30.0, 0.05).build();
        return new RateLattice(dates, curve, new ConstantFactorPath<>(0.1));
    }

    private static double price(final RateLattice lattice, final double oas) {
        return CashflowOASCalculations.priceFromOAS(bullet(), SETTLE, SETTLE, oas, lattice, List.of(),
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE);
    }

    @Test
    @DisplayName("a lattice that starts before the settlement date is refused")
    void latticeBeforeSettlement() {
        // The lattice the library built before #24: on every payment date of the full schedule.
        final RateLattice early = lattice(bullet().getCashflowDates());
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> price(early, 0.0));
        assertTrue(e.getMessage().startsWith("lattice: starts on 2025-07-15"), e.getMessage());
    }

    @Test
    @DisplayName("a lattice that ends before the last cash flow is refused")
    void latticeEndsEarly() {
        final RateLattice shortLattice = lattice(List.of(SETTLE, LocalDate.of(2026, 7, 15),
                LocalDate.of(2027, 1, 15)));
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> price(shortLattice, 0.0));
        assertTrue(e.getMessage().contains("2028-01-15"), e.getMessage());
    }

    @Test
    @DisplayName("under simple discounting, bounded above, an OAS is solved inside the domain")
    void simpleDiscountingSolvesInsideItsDomain() {
        // A zero of 100 in ten years on a curve at 5% simple discount (30/360): the factor is 1 − 0.05 × 10 = 0.5,
        // and at an OAS of 1% it is 1 − 0.06 × 10 = 0.4, a price of 40. The solver's upper bound, 20%, would give
        // 1 − 0.25 × 10 < 0, outside the domain; the solve stays inside it (the user's decision, #24).
        final InterestRateBasis discounting = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.SIMPLE_DISCOUNT, Frequency.ANNUAL);
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(discounting)
                .addPoint(0.25, 0.05).addPoint(30.0, 0.05).build();
        final CashflowSchedule zero = CashflowSchedule.of(List.of(new FullPrincipalPayment(SETTLE.plusYears(10))),
                100.0);
        final ConstantFactorPath<Double> volatility = new ConstantFactorPath<>(0.0);
        assertEquals(40.0, CashflowOASCalculations.priceFromOAS(zero, SETTLE, SETTLE, 0.01, curve, volatility,
                List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE),
                1e-12);
        assertEquals(0.01, CashflowOASCalculations.oasFromPrice(zero, SETTLE, SETTLE, 40.0, curve, volatility,
                List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE,
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG),
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy());
    }

    @Test
    @DisplayName("an OAS at which a node's rate leaves the basis's domain is refused, naming the OAS")
    void oasOutsideTheDomain() {
        // Semiannual compounding needs 1 + (r + OAS)/2 > 0: an OAS of −2.5 on rates near 5% leaves it.
        final RateLattice lattice = CashflowOASCalculations.lattice(bullet(), SETTLE, SETTLE, List.of(),
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(BASIS).addPoint(0.25, 0.05)
                        .addPoint(30.0, 0.05).build(), new ConstantFactorPath<>(0.1));
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> price(lattice, -2.5));
        assertTrue(e.getMessage().startsWith("oas: -2.5"), e.getMessage());
    }
}
