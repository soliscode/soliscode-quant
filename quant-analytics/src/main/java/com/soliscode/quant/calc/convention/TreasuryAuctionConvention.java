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
package com.soliscode.quant.calc.convention;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import com.soliscode.quant.math.algebra.Algebra;

/// The Treasury's formulas for notes and bonds at issue or reopening: 31 CFR Part 356, Appendix B, Sections I.D and
/// II (F-006 R-11).
///
/// The fraction r/s of the period that holds settlement is discounted with simple interest,
/// (P + A)[1 + (r/s)(i/2)] = (value at the period's end of the payments that follow), where the first coupon of an
/// odd first period is prorated over the half-years it spans: Section II's cases A (regular first period), B (short
/// first), C (long first), D (reopened in a regular period), E (reopened in the regular portion of a long first
/// period), F (reopened in a short first period) and G (reopened in the fractional portion of a long first period).
/// Days are actual days. Accrued interest A follows Section I.D, over two half-years where it spans them.
public final class TreasuryAuctionConvention implements YieldConvention {

    /// The one instance.
    public static final TreasuryAuctionConvention INSTANCE = new TreasuryAuctionConvention();

    private static final int ACCRUED_PLACES = 5;

    private final PeriodicPricer pricer =
            new PeriodicPricer(new PeriodicPricer.Rules(DayBasis.ACTUAL, true, false, true));

    private TreasuryAuctionConvention() {
    }

    /// Accrued interest per $1,000 of par rounded as Section I.D.4 says: "We round all accrued interest computations
    /// to five decimal places for a $1,000 par amount, using normal rounding procedures."
    ///
    /// @param accruedPer100 accrued interest per 100 of par, from [#accruedInterest]
    /// @return accrued interest per $1,000, rounded to five places, half up
    public static double roundedAccruedPer1000(final double accruedPer100) {
        return new BigDecimal(Double.toString(accruedPer100 * 10.0))
                .setScale(10, RoundingMode.HALF_UP)
                .setScale(ACCRUED_PLACES, RoundingMode.HALF_UP)
                .doubleValue();
    }

    @Override
    public double accruedInterest(final CouponTerms terms, final LocalDate settle) {
        return pricer.accruedInterest(terms, settle);
    }

    @Override
    public <N> N priceFromYield(final Algebra<N> algebra, final CouponTerms terms, final LocalDate settle,
            final Redemption redemption, final N yield) {
        return pricer.price(algebra, terms, settle, redemption, yield);
    }

    @Override
    public double yieldFromPrice(final CouponTerms terms, final LocalDate settle, final Redemption redemption,
            final double price) {
        return pricer.yieldFromPrice(terms, settle, redemption, price);
    }

    @Override
    public String toString() {
        return "TreasuryAuctionConvention";
    }
}
