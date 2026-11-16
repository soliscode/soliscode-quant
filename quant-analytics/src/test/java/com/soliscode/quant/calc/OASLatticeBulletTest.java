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

import org.hipparchus.exception.MathIllegalArgumentException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.math.solver.SolverFailures.notBracketing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The OAS of a bullet through the rate lattice (F-007, #24).
///
/// The bond: 5% semiannual coupons on 100, paid 15 January and 15 July from 15 January 2025 to maturity on 15 January
/// 2028, on the 30/360 day count of ISDA 2006 section 4.16(f), so each coupon is 100 × 0.05 × 180/360 = 2.5. The curve
/// is flat at 6%, compounded semiannually on the same day count: the discount factor from settlement to a date d days
/// (30/360) later is 1.03^(−2d/360), and the forward rate over any step is 6% on that basis. At zero volatility every
/// node's rate is that forward rate (F-007 R-09), so the lattice discounts as the curve does.
///
/// Settled on 15 March 2026, between coupon dates, the buyer receives 2.5 at 120, 300 and 480 days, and 102.5 at 660
/// days. Each expected figure is worked outside the code in Python's `decimal` to 40 digits from these formulas (the
/// working is in each figure's comment). Prices are dirty, so no accrued interest enters them. The tolerance, 1e-10
/// per 100, covers the rounding of a few powers and sums of doubles (F-007 design section 7).
@DisplayName("The OAS of a bullet through the rate lattice")
class OASLatticeBulletTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);

    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 15);

    /// 2.5 × (1.03^(−240/360) + 1.03^(−600/360) + 1.03^(−960/360)) + 102.5 × 1.03^(−1320/360).
    private static final double BULLET_AT_6 = 99.11321152953475181735124354060285747665;
    /// The same at 6.5%, the curve's 6% plus an OAS of 0.5%: 2.5 × (1.0325^(−240/360) + 1.0325^(−600/360) +
    /// 1.0325^(−960/360)) + 102.5 × 1.0325^(−1320/360).
    private static final double BULLET_AT_6_PLUS_50 = 98.27086507785805829974671889847866828725;
    /// Maturing on Saturday 15 January 2028 and paid on Monday the 17th, 662 days away: 2.5 × (1.03^(−240/360) +
    /// 1.03^(−600/360) + 1.03^(−960/360)) + 102.5 × 1.03^(−1324/360).
    private static final double SATURDAY_AT_6 = 99.08301013143572010373079935770722165201;
    /// The same at 6.5%: 2.5 × (1.0325^(−240/360) + 1.0325^(−600/360) + 1.0325^(−960/360)) + 102.5 ×
    /// 1.0325^(−1324/360).
    private static final double SATURDAY_AT_6_PLUS_50 = 98.23847635743484861900985903518848189680;
    /// The bullet at 2%: 2.5 × (1.01^(−240/360) + 1.01^(−600/360) + 1.01^(−960/360)) + 102.5 × 1.01^(−1320/360).
    private static final double BULLET_AT_2 = 106.2046218356878869256500720721442666615;
    /// Called at par on 15 July 2027, 480 days away, at 2%: 2.5 × (1.01^(−240/360) + 1.01^(−600/360)) + 102.5 ×
    /// 1.01^(−960/360).
    private static final double CALLED_AT_2 = 104.7583623451895427967487022629297168440;
    /// At volatility, the calibration's accuracy enters (F-007 design section 7).
    private static final double CALIBRATED_TOLERANCE = 1e-8;

    private static CashflowSchedule bullet() {
        final List<Cashflow> cashflows = List.of(
                new FixedCoupon(COUPON, LocalDate.of(2025, 1, 15), LocalDate.of(2025, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2025, 7, 15), LocalDate.of(2026, 1, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2026, 7, 15), LocalDate.of(2027, 1, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2027, 1, 15), LocalDate.of(2027, 7, 15)),
                new FixedCoupon(COUPON, LocalDate.of(2027, 7, 15), LocalDate.of(2028, 1, 15)),
                new FullPrincipalPayment(LocalDate.of(2028, 1, 15)));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    /// A curve flat at a rate, on the bond's basis, based on a date.
    static ZeroRateCurve flatCurve(final LocalDate base, final double rate) {
        return new ZeroRateCurve.Builder()
                .setBaseDate(base)
                .setBasis(BASIS)
                .addPoint(0.25, rate)
                .addPoint(30.0, rate)
                .build();
    }

    /// The bullet with its maturity on Saturday 15 January 2028, its last coupon and principal paid on Monday the
    /// 17th: each is owed by its scheduled date, and discounted from its payment date.
    private static CashflowSchedule maturingOnSaturday() {
        final LocalDate start = LocalDate.of(2027, 7, 15);
        final LocalDate saturday = LocalDate.of(2028, 1, 15);
        final LocalDate monday = LocalDate.of(2028, 1, 17);
        final List<Cashflow> cashflows = new ArrayList<>(bullet().subList(0, 5));
        cashflows.add(new FixedCoupon(COUPON, new SchedulePeriod(start, saturday, start, monday, start, saturday,
                PeriodLength.REGULAR)));
        cashflows.add(new FullPrincipalPayment(monday, saturday));
        return CashflowSchedule.of(cashflows, 100.0);
    }

    private static double dirtyPriceFromOAS(final CashflowSchedule cashflows, final double oas,
            final ZeroRateCurve curve, final double volatility) {
        return CashflowOASCalculations.priceFromOAS(cashflows, SETTLE, SETTLE, oas, curve,
                new ConstantFactorPath<>(volatility), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS,
                Scenario.empty(), PriceConvention.DIRTY_PRICE);
    }

    @Test
    @DisplayName("at zero volatility and zero OAS, settled between coupon dates, the price is the curve's")
    void priceAtZeroVolatility() {
        assertEquals(BULLET_AT_6, dirtyPriceFromOAS(bullet(), 0.0, flatCurve(SETTLE, 0.06), 0.0), TOLERANCE);
    }

    @Test
    @DisplayName("an option-free bond at zero OAS is worth the curve's present value at any volatility")
    void priceAtVolatility() {
        // The calibrated tree reprices every zero to a level date, and a bullet is a sum of them (F-007 R-17).
        assertEquals(BULLET_AT_6, dirtyPriceFromOAS(bullet(), 0.0, flatCurve(SETTLE, 0.06), 0.2),
                CALIBRATED_TOLERANCE);
    }

    @Test
    @DisplayName("at zero volatility on a flat curve, an OAS adds to every node's rate")
    void priceAtAnOAS() {
        assertEquals(BULLET_AT_6_PLUS_50, dirtyPriceFromOAS(bullet(), 0.005, flatCurve(SETTLE, 0.06), 0.0),
                TOLERANCE);
    }

    @Test
    @DisplayName("a payment adjusted past its scheduled date is discounted from its payment date, at the OAS")
    void paymentAfterItsScheduledDate() {
        // At zero volatility the lattice's discount to the scheduled date times the curve's from it to the payment
        // date is the curve's to the payment date (F-007 design section 5), whatever the curve's base date.
        for (final LocalDate base : List.of(SETTLE, LocalDate.of(2025, 9, 15))) {
            final ZeroRateCurve curve = flatCurve(base, 0.06);
            assertEquals(SATURDAY_AT_6, dirtyPriceFromOAS(maturingOnSaturday(), 0.0, curve, 0.0), TOLERANCE);
            assertEquals(CashflowZSpreadCalculations.presentValueFromZSpread(maturingOnSaturday(), SETTLE, SETTLE,
                    0.0, curve, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty()),
                    dirtyPriceFromOAS(maturingOnSaturday(), 0.0, curve, 0.0), TOLERANCE);
            assertEquals(SATURDAY_AT_6_PLUS_50, dirtyPriceFromOAS(maturingOnSaturday(), 0.005, curve, 0.0),
                    TOLERANCE);
        }
    }

    @Test
    @DisplayName("on a caller's annual lattice, cash flows and a call inside a step are discounted at its rate")
    void cashflowsInsideASteps() {
        // Levels on 15 March 2026, 2027 and 2028: the coupons of July and January and the call of 15 July 2027 fall
        // inside the steps. At zero volatility every node's rate is the flat curve's, which discounts over any part
        // of a step as the curve does.
        final List<LocalDate> annual = List.of(SETTLE, SETTLE.plusYears(1), SETTLE.plusYears(2));
        final ZeroRateCurve at2 = flatCurve(SETTLE, 0.02);
        final RateLattice lattice = new RateLattice(annual, at2, new ConstantFactorPath<>(0.0));
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2027, 7, 15), 0), false));
        final OptionConvention calls = OptionConventions.ONLY_OPTIMAL_CALLS;
        assertEquals(BULLET_AT_2, CashflowOASCalculations.priceFromOAS(bullet(), SETTLE, SETTLE, 0.0, lattice,
                List.of(), calls, Scenario.empty(), PriceConvention.DIRTY_PRICE), TOLERANCE);
        assertEquals(CALLED_AT_2, CashflowOASCalculations.priceFromOAS(bullet(), SETTLE, SETTLE, 0.0, lattice, call,
                calls, Scenario.empty(), PriceConvention.DIRTY_PRICE), TOLERANCE);
        assertEquals(CashflowZSpreadCalculations.presentValueFromZSpread(bullet(), SETTLE, SETTLE, 0.0, at2, call,
                calls, Scenario.empty()), CALLED_AT_2, TOLERANCE);
    }

    @Test
    @DisplayName("on a lattice deep into a negative-rate curve, an OAS is solved from a price")
    void oasOnADeepNegativeLattice() {
        // A 30-year semiannual bullet on a flat −0.5% curve at 20% volatility: from about level 47 the lowest
        // rates are near −200%, the semiannual bound, so the solver's lower bound of −10% would put them outside
        // it. The solve starts at the lowest OAS that keeps them inside (the user's decision, #24), and finds the
        // OAS of a price taken at OAS 0, and of a price 10 above it.
        final List<Cashflow> cashflows = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            cashflows.add(new FixedCoupon(COUPON, SETTLE.plusMonths(6L * i), SETTLE.plusMonths(6L * (i + 1))));
        }
        cashflows.add(new FullPrincipalPayment(SETTLE.plusYears(30)));
        final CashflowSchedule thirtyYear = CashflowSchedule.of(cashflows, 100.0);
        final ZeroRateCurve curve = flatCurve(SETTLE, -0.005);
        final ConstantFactorPath<Double> volatility = new ConstantFactorPath<>(0.2);
        final double price = CashflowOASCalculations.priceFromOAS(thirtyYear, SETTLE, SETTLE, 0.0, curve,
                volatility, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.DIRTY_PRICE);
        assertEquals(0.0, CashflowOASCalculations.oasFromPrice(thirtyYear, SETTLE, SETTLE, price, curve, volatility,
                List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE,
                BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG), BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG
                .getAccuracy());
        // Near the domain's bound the value grows without limit, so a price far above it has an OAS too, just above
        // the bound, which gives the price back to within the solver's accuracy in the OAS, 1e-5, times the price's
        // sensitivity to it: a 30-year bond's is in the hundreds per unit of OAS, so 0.01 per 100.
        final double high = CashflowOASCalculations.oasFromPrice(thirtyYear, SETTLE, SETTLE, price + 10.0, curve,
                volatility, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.DIRTY_PRICE, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
        assertTrue(high < 0.0, "the OAS of a higher price is negative: " + high);
        // A price below the value at the solver's upper bound, 20%, needs an OAS above it: the solver's own exception,
        // not a refusal that blames the raised lower bound.
        notBracketing(assertThrows(MathIllegalArgumentException.class,
                () -> CashflowOASCalculations.oasFromPrice(thirtyYear, SETTLE, SETTLE, 5.0, curve, volatility,
                        List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE,
                        BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG)));
        assertEquals(price + 10.0, CashflowOASCalculations.priceFromOAS(thirtyYear, SETTLE, SETTLE, high, curve,
                volatility, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.DIRTY_PRICE), 0.01);
    }

    @Test
    @DisplayName("with the solver's widest bounds, a negative OAS is still solved")
    void widestSolverBounds() {
        // SolverConfig(accuracy) allows −Double.MAX_VALUE to Double.MAX_VALUE: the lower bound moves into the
        // domain, just above −200% semiannual, by bisection to adjacent doubles, keeping the negative OAS.
        final SolverConfig widest = new SolverConfig(1e-5);
        final ZeroRateCurve curve = flatCurve(SETTLE, 0.06);
        final double price = dirtyPriceFromOAS(bullet(), -0.01, curve, 0.1);
        assertEquals(-0.01, CashflowOASCalculations.oasFromPrice(bullet(), SETTLE, SETTLE, price, curve,
                new ConstantFactorPath<>(0.1), List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.DIRTY_PRICE, widest), widest.getAccuracy());
    }

    @Test
    @DisplayName("a price that needs an OAS below the domain's bound is refused, saying so")
    void priceNeedsAnOASBelowTheDomain() {
        // The bullet on a caller's lattice that runs 30 years, past its last cash flow, on a flat −0.5% curve at 20%
        // volatility: the lattice's deep rates near −200% raise the solve's lower bound to about −1e-7 but carry no
        // cash flow, so the value there is finite, and a price 10 above it needs an OAS the domain refuses.
        final List<LocalDate> dates = new ArrayList<>();
        for (int k = 0; k <= 60; k++) {
            dates.add(SETTLE.plusMonths(6L * k));
        }
        final RateLattice deep = new RateLattice(dates, flatCurve(SETTLE, -0.005), new ConstantFactorPath<>(0.2));
        final double atZero = CashflowOASCalculations.priceFromOAS(bullet(), SETTLE, SETTLE, 0.0, deep, List.of(),
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE);
        final IllegalArgumentException e = assertThrows(
                IllegalArgumentException.class, () -> CashflowOASCalculations.oasFromPrice(bullet(), SETTLE, SETTLE,
                        atZero + 10.0, deep, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                        PriceConvention.DIRTY_PRICE, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG));
        assertTrue(e.getMessage().startsWith("presentValue:"), e.getMessage());
    }

    @Test
    @DisplayName("on an upward curve based before settlement, an adjusted payment agrees with the z-spread")
    void paymentAfterItsScheduledDateOnAnUpwardCurve() {
        // On an upward curve D(s → p) depends on the curve's base date, which differs from the lattice's root.
        final LocalDate base = LocalDate.of(2025, 9, 15);
        final ZeroRateCurve upward = new ZeroRateCurve.Builder().setBaseDate(base).setBasis(BASIS)
                .addPoint(0.25, 0.02).addPoint(5.0, 0.06).build();
        assertEquals(CashflowZSpreadCalculations.presentValueFromZSpread(maturingOnSaturday(), SETTLE, SETTLE, 0.0,
                upward, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty()),
                dirtyPriceFromOAS(maturingOnSaturday(), 0.0, upward, 0.0), TOLERANCE);
    }
}
