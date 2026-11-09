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
import com.soliscode.quant.math.algebra.Algebras;

/// A market's formula for the price of a bond from its yield to one redemption, and back (F-006).
///
/// Prices are clean, per 100 of par; yields are decimals (0.05 for 5%), compounded at the bond's coupon frequency.
/// Results are unrounded: a market's rounding rules are separate calls.
public sealed interface YieldConvention permits StreetConvention, MsrbConvention, TreasuryAuctionConvention {

    /// The accrued interest paid at settlement, per 100 of par.
    ///
    /// @param terms  the bond's terms
    /// @param settle the settlement date
    /// @return the accrued interest
    /// @throws IllegalArgumentException if settlement is before the dated date
    double accruedInterest(CouponTerms terms, LocalDate settle);

    /// The clean price per 100 of par from a yield, in any numeric type: with `DerivativeStructure` it carries the
    /// price's derivatives in the yield.
    ///
    /// @param algebra    the numeric type's algebra
    /// @param terms      the bond's terms
    /// @param settle     the settlement date
    /// @param redemption the redemption priced to
    /// @param yield      the yield, a decimal
    /// @param <N>        the numeric type
    /// @return the clean price
    /// @throws IllegalArgumentException if settlement is before the dated date or not before the redemption date,
    ///     or the redemption is after maturity
    <N> N priceFromYield(Algebra<N> algebra, CouponTerms terms, LocalDate settle, Redemption redemption, N yield);

    /// The clean price per 100 of par from a yield.
    ///
    /// @param terms      the bond's terms
    /// @param settle     the settlement date
    /// @param redemption the redemption priced to
    /// @param yield      the yield, a decimal
    /// @return the clean price
    /// @throws IllegalArgumentException as [#priceFromYield(Algebra, CouponTerms, LocalDate, Redemption, Object)] does
    default double priceFromYield(final CouponTerms terms, final LocalDate settle, final Redemption redemption,
            final double yield) {
        return priceFromYield(Algebras.DOUBLE, terms, settle, redemption, yield);
    }

    /// The yield, a decimal, from a clean price per 100 of par.
    ///
    /// @param terms      the bond's terms
    /// @param settle     the settlement date
    /// @param redemption the redemption priced to
    /// @param price      the clean price per 100 of par
    /// @return the yield
    /// @throws IllegalArgumentException if the price is not positive and finite, or as the price is refused
    /// @throws YieldNotFoundException if no yield gives the price
    double yieldFromPrice(CouponTerms terms, LocalDate settle, Redemption redemption, double price);
}
