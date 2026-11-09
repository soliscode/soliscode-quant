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

import java.time.LocalDate;

import com.soliscode.quant.math.algebra.Algebra;

/// The street convention of J. Mayle, *Standard Securities Calculation Methods* (SSCM), Volume 1, 3rd edition,
/// Securities Industry Association, 1993 (F-006 R-03 to R-10).
///
/// The book is not to hand; its formulas are taken from two published statements of them. MSRB Rule G-33(b)(i)(B)
/// states the periodic formulas: for more than one period to redemption,
/// P = RV / (1 + Y/M)^(N − 1 + DSC/E) + Σ 100·(R/M) / (1 + Y/M)^(K − 1 + DSC/E) − 100·(R/M)·(A/E), and for one
/// period or less, P = (RV + 100·R/M) / (1 + ((E − A)/E)·(Y/M)) − 100·(R/M)·(A/E). Microsoft's published formulas
/// for Excel's `PRICE`, `ODDFPRICE` (short and long odd first periods: the first coupon 100·(R/M)·Σ DC_i/NL_i,
/// accrued interest from the dated date) and `ODDLYIELD` (odd last periods) implement SSCM's. Settlement before an
/// odd last period discounts the final payment over the odd period's length in quasi-coupon periods, a rule no
/// published formula covers (F-006 R-07).
public final class StreetConvention implements YieldConvention {

    /// US Treasury notes and bonds in the secondary market: actual days, E the period's actual length (31 CFR Part
    /// 356, Appendix B, "r" and "s").
    public static final StreetConvention US_TREASURY = new StreetConvention("US Treasury", DayBasis.ACTUAL);

    /// US corporates and agencies: 30/360 of FINRA Rule 11620(b), E = 360/M, with TBMA *Standard Formulas* SF E.1's
    /// end-of-February start for an end-of-month bond.
    public static final StreetConvention US_CORPORATE = new StreetConvention("US corporate",
            DayBasis.THIRTY_360_STREET);

    private final String name;
    private final PeriodicPricer pricer;

    private StreetConvention(final String nameArg, final DayBasis basis) {
        this.name = nameArg;
        this.pricer = new PeriodicPricer(new PeriodicPricer.Rules(basis, true, false, false));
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
        return "StreetConvention[" + name + "]";
    }
}
