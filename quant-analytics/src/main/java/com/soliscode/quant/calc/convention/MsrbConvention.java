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

/// The formulas of MSRB Rule G-33 (Calculations) for municipal securities (F-006 R-17 to R-22, R-24).
///
/// - (a) Accrued interest: Rate × Par × days / 360, the days from the previous interest payment date ("from the
///   dated date, in the case of first coupons") to settlement.
/// - (b)(i)(B)(2), more than one coupon period to redemption:
///   P = RV / (1 + Y/M)^(N − 1 + (E − A)/E) + Σ_{K=1..N} 100·(R/M) / (1 + Y/M)^(K − 1 + (E − A)/E) − 100·(A/B)·R.
/// - (b)(i)(B)(1), one coupon period or less: P = (RV + 100·R/M) / (1 + ((E − A)/E)·(Y/M)) − 100·(A/B)·R, and its
///   yield (b)(ii)(B)(1) in closed form.
/// - (b)(i)(A) and (b)(ii)(A), interest only at redemption, and (c), discounted securities: the static methods.
/// - (d) truncation and rounding: [#truncatedPrice], [#disclosedYieldPercent], [#disclosedAccrued].
/// - (e) days by 30/360 (the rule of `Thirty360ISDADayCount`), B = 360, E counted by it.
///
/// Every coupon is 100·R/M, a short odd first one included, and A counts from the regular coupon grid's previous
/// date: the design's reading of (b)'s "from the beginning of the interest payment period", which real trades follow
/// (task #29). G-33 has no rule for an odd last period, nor for a long first period (its interpretation of
/// 25 August 1986 on securities with an initial non-interest-paying period, note 2, excludes long first coupons):
/// such a bond is priced as [StreetConvention] prices one, with G-33's day count. A zero-coupon bond is priced by
/// (b)(i)(B) with R = 0 on the semiannual grid that ends at the redemption date.
public final class MsrbConvention implements YieldConvention {

    /// The one instance.
    public static final MsrbConvention INSTANCE = new MsrbConvention();

    private static final int PRICE_PLACES = 3;
    private static final int YIELD_TRUNCATED_PLACES = 4;
    private static final int YIELD_PLACES = 3;
    private static final int ACCRUED_TRUNCATED_PLACES = 3;
    private static final int ACCRUED_PLACES = 2;
    private static final int INTERMEDIATE_PLACES = 10;

    private final PeriodicPricer pricer =
            new PeriodicPricer(new PeriodicPricer.Rules(DayBasis.THIRTY_360_MSRB, false, true, false));

    private MsrbConvention() {
    }

    /// G-33(b)(i)(A): the dollar price of a security paying interest only at redemption,
    /// P = [(RV + (DIR/B)·R·100) / (1 + ((DIR − A)/B)·Y)] − (A/B)·R·100, per 100 of par.
    ///
    /// @param redemptionValue RV, per 100 of par
    /// @param rate            R, the annual rate, a decimal
    /// @param yield           Y, a decimal
    /// @param accruedDays     A, the days from the dated date to settlement
    /// @param daysToRedeem    DIR, the days from the dated date to redemption
    /// @param daysInYear      B, the days in the year of the issuer's basis (G-33(e)(i))
    /// @return the clean price per 100 of par
    public static double interestAtMaturityPrice(final double redemptionValue, final double rate, final double yield,
            final int accruedDays, final int daysToRedeem, final double daysInYear) {
        final double interest = (double) daysToRedeem / daysInYear * rate * 100.0;
        return (redemptionValue + interest) / (1.0 + (daysToRedeem - accruedDays) / daysInYear * yield)
                - accruedDays / daysInYear * rate * 100.0;
    }

    /// G-33(b)(i)(A) in any numeric type: with `DerivativeStructure` it carries the price's derivatives in the yield.
    ///
    /// @param algebra         the numeric type's algebra
    /// @param redemptionValue RV, per 100 of par
    /// @param rate            R, the annual rate, a decimal
    /// @param yield           Y, a decimal
    /// @param accruedDays     A, the days from the dated date to settlement
    /// @param daysToRedeem    DIR, the days from the dated date to redemption
    /// @param daysInYear      B, the days in the year of the issuer's basis
    /// @param <N>             the numeric type
    /// @return the clean price per 100 of par
    public static <N> N interestAtMaturityPrice(final Algebra<N> algebra, final double redemptionValue,
            final double rate, final N yield, final int accruedDays, final int daysToRedeem, final double daysInYear) {
        final double interest = (double) daysToRedeem / daysInYear * rate * 100.0;
        final N discount = algebra.add(algebra.multiply(yield, (daysToRedeem - accruedDays) / daysInYear), 1.0);
        return algebra.subtract(algebra.divide(redemptionValue + interest, discount),
                accruedDays / daysInYear * rate * 100.0);
    }

    /// G-33(b)(ii)(A): the yield of a security paying interest only at redemption,
    /// Y = [((RV + (DIR/B)·R·100) − (P + (A/B)·R·100)) / (P + (A/B)·R·100)] × [B / (DIR − A)].
    ///
    /// @param redemptionValue RV, per 100 of par
    /// @param rate            R, the annual rate, a decimal
    /// @param price           P, the clean price per 100 of par
    /// @param accruedDays     A, the days from the dated date to settlement
    /// @param daysToRedeem    DIR, the days from the dated date to redemption
    /// @param daysInYear      B, the days in the year of the issuer's basis
    /// @return the yield, a decimal
    public static double interestAtMaturityYield(final double redemptionValue, final double rate, final double price,
            final int accruedDays, final int daysToRedeem, final double daysInYear) {
        final double atRedemption = redemptionValue + (double) daysToRedeem / daysInYear * rate * 100.0;
        final double paid = price + accruedDays / daysInYear * rate * 100.0;
        return (atRedemption - paid) / paid * (daysInYear / (daysToRedeem - accruedDays));
    }

    /// G-33(c)(i)(A): the dollar price of a discounted security, P = RV − DR·RV·DSM/B.
    ///
    /// @param redemptionValue RV, per 100 of par
    /// @param discountRate    DR, a decimal
    /// @param daysToMaturity  DSM, the days from settlement to maturity
    /// @param daysInYear      B, the days in the year of the issuer's basis
    /// @return the price per 100 of par
    public static double discountedPrice(final double redemptionValue, final double discountRate,
            final int daysToMaturity, final double daysInYear) {
        return redemptionValue - discountRate * redemptionValue * daysToMaturity / daysInYear;
    }

    /// G-33(c)(ii)(A): the return on investment of a discounted security, IR = ((RV − P)/P)·(B/DSM).
    ///
    /// @param redemptionValue RV, per 100 of par
    /// @param price           P, per 100 of par
    /// @param daysToMaturity  DSM, the days from settlement to maturity
    /// @param daysInYear      B, the days in the year of the issuer's basis
    /// @return the return, a decimal
    public static double returnOnInvestment(final double redemptionValue, final double price,
            final int daysToMaturity, final double daysInYear) {
        return (redemptionValue - price) / price * (daysInYear / daysToMaturity);
    }

    /// G-33(d)(ii)(B): a dollar price truncated to three decimal places, after the value is taken to the ten places
    /// that (d)(i) requires of intermediate figures, so a computed 101.12999999999998 truncates to 101.130.
    ///
    /// @param price a computed price
    /// @return the price truncated to three places
    public static double truncatedPrice(final double price) {
        return toTen(price).setScale(PRICE_PLACES, RoundingMode.DOWN).doubleValue();
    }

    /// G-33(d)(ii)(C): a yield in percent, truncated to four decimal places and then rounded to three.
    ///
    /// @param yield a computed yield, a decimal (0.0365229 for 3.65229%)
    /// @return the yield in percent, rounded to three places (3.652)
    public static double disclosedYieldPercent(final double yield) {
        return toTen(yield * 100.0)
                .setScale(YIELD_TRUNCATED_PLACES, RoundingMode.DOWN)
                .setScale(YIELD_PLACES, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /// G-33(d)(ii)(A): the accrued interest of a confirmation, for the par traded, truncated to three decimal places
    /// and then rounded to two.
    ///
    /// @param accruedPer100 accrued interest per 100 of par, from [#accruedInterest]
    /// @param par           the par amount traded
    /// @return the accrued interest amount, rounded to two places
    public static double disclosedAccrued(final double accruedPer100, final double par) {
        return toTen(accruedPer100 * par / 100.0)
                .setScale(ACCRUED_TRUNCATED_PLACES, RoundingMode.DOWN)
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
        return "MsrbConvention";
    }

    private static BigDecimal toTen(final double value) {
        return new BigDecimal(value).setScale(INTERMEDIATE_PLACES, RoundingMode.HALF_UP);
    }
}
