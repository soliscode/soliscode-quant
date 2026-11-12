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
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.BermudanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The walk weights each child by its branch probability (F-007 requirements R-03): a lattice whose first branch has
/// probability 0.3 is calibrated with it and walked with it.
///
/// The bond: 5% annual coupons on 100 for three years from 15 January 2026, callable at par at the end of years 1
/// and 2. The curve: the first three zeros of `OASLatticeCallableTest` (Fabozzi's par yields of 3.5%, 4.2% and 4.7%,
/// bootstrapped by hand), annual compounding on 30/360, volatility 10%. Each level's rates are e^(2 × 0.1) apart. On
/// a tree calibrated with first branches of 0.3 (the higher rate), the issuer never calls, and the bond is worth its
/// option-free value; with branches of 1/2 it calls where rates are low. An option-free bond would not show the
/// branches at all: any calibrated tree reprices it. Both figures are worked by hand in Python's `decimal` to 40
/// digits on trees calibrated with those probabilities by state prices, as F-007 design section 3 states it. The
/// tolerance, 1e-8 per 100, allows for the calibration's accuracy (F-007 design section 7).
@DisplayName("The walk weights each child by its branch probability")
class OASLatticeProbabilityTest {

    private static final double TOLERANCE = 1e-8;

    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, ANNUAL.withCompounding(CompoundingMethod.SIMPLE));
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final double[] ZEROS = {0.035, 0.04214802573956358794, 0.04735244719241049100};

    /// With first branches of 0.3: never called, the option-free value.
    private static final double AT_0_3 = 100.8272012646165427553195850547375522944;
    /// With branches of 1/2.
    private static final double AT_0_5 = 100.6640536284223269741387424578207370624;

    /// A lattice whose first branch, to the higher rate, has probability 0.3.
    private static final class SkewedLattice extends RateLattice {
        SkewedLattice(final List<LocalDate> dates, final ZeroRateCurve curve, final FactorPath<Double> volatility) {
            super(dates, curve, volatility, (level, position) -> 0.3);
        }
    }

    private static List<LocalDate> dates() {
        return List.of(SETTLE, SETTLE.plusYears(1), SETTLE.plusYears(2), SETTLE.plusYears(3));
    }

    private static ZeroRateCurve curve() {
        return new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(ANNUAL).addPoint(1, ZEROS[0])
                .addPoint(2, ZEROS[1]).addPoint(3, ZEROS[2]).build();
    }

    private static double price(final RateLattice lattice) {
        final CashflowSchedule bond = CashflowSchedule.of(List.of(
                new FixedCoupon(COUPON, SETTLE, SETTLE.plusYears(1)),
                new FixedCoupon(COUPON, SETTLE.plusYears(1), SETTLE.plusYears(2)),
                new FixedCoupon(COUPON, SETTLE.plusYears(2), SETTLE.plusYears(3)),
                new FullPrincipalPayment(SETTLE.plusYears(3))), 100.0);
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(100.0,
                new BermudanOptionStyle(List.of(SETTLE.plusYears(1), SETTLE.plusYears(2)), 0), false));
        return CashflowOASCalculations.priceFromOAS(bond, SETTLE, SETTLE, 0.0, lattice, call,
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(), PriceConvention.DIRTY_PRICE);
    }

    @Test
    @DisplayName("a lattice with branches of 0.3 is calibrated and walked with them")
    void skewedBranches() {
        final SkewedLattice skewed = new SkewedLattice(dates(), curve(), new ConstantFactorPath<>(0.1));
        assertEquals(0.3, skewed.getRoot().getBranchProbability(0));
        assertEquals(0.7, skewed.getRoot().getBranchProbability(1), 1e-15);
        for (int k = 1; k < 4; k++) {
            double sum = 0.0;
            for (int j = 0; j <= k; j++) {
                sum += skewed.getNode(k, j).getStatePrice();
            }
            assertEquals(Math.pow(1.0 + ZEROS[k - 1], -k), sum, 1e-12, "level " + k + " reprices the curve");
        }
        assertEquals(AT_0_3, price(skewed), TOLERANCE);
        assertEquals(AT_0_5, price(new RateLattice(dates(), curve(), new ConstantFactorPath<>(0.1))), TOLERANCE);
    }
}
