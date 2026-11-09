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
import java.util.Objects;
import java.util.Set;

/// The terms of a fixed-coupon bond that its market's yield formulas use.
///
/// The regular coupon dates run from `firstRegularDate` to `lastRegularDate` every 12/M months, on the last day of
/// the month if `endOfMonth`. A `datedDate` before `firstRegularDate` that is not a regular date of that grid makes
/// an odd first period, and a `maturityDate` after `lastRegularDate` an odd last period. With no odd first period
/// `firstRegularDate` is the dated date; with no odd last period `lastRegularDate` is the maturity date. A bond with
/// a rate of zero pays no coupons: it is priced on a grid that ends at the date it is priced to.
///
/// @param annualRate       the coupon rate R, a decimal (0.05 for 5%), zero for a zero-coupon bond
/// @param paymentsPerYear  M, the coupons a year: 1, 2, 4 or 12
/// @param datedDate        the date interest starts to accrue
/// @param firstRegularDate the first date of the regular coupon grid
/// @param lastRegularDate  the last date of the regular coupon grid
/// @param maturityDate     the maturity date
/// @param endOfMonth       whether the coupon dates are month ends
public record CouponTerms(double annualRate, int paymentsPerYear, LocalDate datedDate, LocalDate firstRegularDate,
        LocalDate lastRegularDate, LocalDate maturityDate, boolean endOfMonth) {

    private static final Set<Integer> FREQUENCIES = Set.of(1, 2, 4, 12);

    /// Refuses terms the formulas cannot price.
    ///
    /// @param annualRate       the coupon rate R, a decimal
    /// @param paymentsPerYear  M, the coupons a year
    /// @param datedDate        the date interest starts to accrue
    /// @param firstRegularDate the first date of the regular coupon grid
    /// @param lastRegularDate  the last date of the regular coupon grid
    /// @param maturityDate     the maturity date
    /// @param endOfMonth       whether the coupon dates are month ends
    /// @throws IllegalArgumentException if the rate is negative or not finite, the frequency is not 1, 2, 4 or 12,
    ///     the dates are out of order, or `endOfMonth` is set with a last regular date that is not a month end
    public CouponTerms {
        Objects.requireNonNull(datedDate, "datedDate");
        Objects.requireNonNull(firstRegularDate, "firstRegularDate");
        Objects.requireNonNull(lastRegularDate, "lastRegularDate");
        Objects.requireNonNull(maturityDate, "maturityDate");
        if (!(annualRate >= 0.0) || !Double.isFinite(annualRate)) {
            throw new IllegalArgumentException("annualRate must be zero or more and finite: " + annualRate);
        }
        if (!FREQUENCIES.contains(paymentsPerYear)) {
            throw new IllegalArgumentException("paymentsPerYear must be 1, 2, 4 or 12: " + paymentsPerYear);
        }
        if (!datedDate.isBefore(maturityDate)) {
            throw new IllegalArgumentException("datedDate " + datedDate + " must be before maturityDate "
                    + maturityDate);
        }
        if (firstRegularDate.isBefore(datedDate) || lastRegularDate.isBefore(firstRegularDate)
                || maturityDate.isBefore(lastRegularDate)) {
            throw new IllegalArgumentException("the dates must be in order datedDate <= firstRegularDate"
                    + " <= lastRegularDate <= maturityDate: " + datedDate + ", " + firstRegularDate + ", "
                    + lastRegularDate + ", " + maturityDate);
        }
        if (endOfMonth && lastRegularDate.getDayOfMonth() != lastRegularDate.lengthOfMonth()) {
            throw new IllegalArgumentException("endOfMonth needs a lastRegularDate at a month's end: "
                    + lastRegularDate);
        }
    }

    /// The terms of a bond with a regular schedule from its dated date to its maturity date.
    ///
    /// @param annualRate      the coupon rate R, a decimal
    /// @param paymentsPerYear M, the coupons a year
    /// @param datedDate       the dated date, a regular coupon date
    /// @param maturityDate    the maturity date
    /// @param endOfMonth      whether the coupon dates are month ends
    /// @return the terms
    public static CouponTerms regular(final double annualRate, final int paymentsPerYear, final LocalDate datedDate,
            final LocalDate maturityDate, final boolean endOfMonth) {
        return new CouponTerms(annualRate, paymentsPerYear, datedDate, datedDate, maturityDate, maturityDate,
                endOfMonth);
    }

    /// The terms of a zero-coupon bond, priced on the semiannual grid that ends at each date it is priced to.
    ///
    /// @param datedDate    the dated (issue) date
    /// @param maturityDate the maturity date
    /// @return the terms
    public static CouponTerms zeroCoupon(final LocalDate datedDate, final LocalDate maturityDate) {
        return new CouponTerms(0.0, 2, datedDate, maturityDate, maturityDate, maturityDate, false);
    }

    /// Whether the bond pays no coupons.
    ///
    /// @return `true` for a zero-coupon bond
    public boolean isZeroCoupon() {
        return annualRate == 0.0;
    }

    /// The coupon of a full regular period per 100 of par: 100·R/M.
    ///
    /// @return the regular coupon
    public double regularCoupon() {
        return 100.0 * annualRate / paymentsPerYear;
    }
}
