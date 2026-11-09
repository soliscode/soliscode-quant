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
import java.time.Month;
import java.util.Objects;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;

/// Treasury bill prices and yields: 31 CFR Part 356, Appendix B, Section VI (F-006 R-12 to R-14). Prices are per
/// 100 of par, rates decimals, `days` the days from settlement to maturity (r).
///
/// - VI.A: P = 100(1 − d·r/360), the discount rate d.
/// - VI.C: d = ((100 − P)/100)·(360/r).
/// - VI.D.1, not more than half a year: the investment rate i = ((100 − P)/P)·(y/r).
/// - VI.D.2, more than half a year: P[1 + (r − y/2)(i/y)](1 + i/2) = 100, solved as the quadratic ai² + bi + c = 0
///   with b = r/y, a = r/(2y) − 0.25, c = (P − 100)/P. The root (−b + √(b² − 4ac))/2a is computed as
///   2c/(−b − √(b² − 4ac)), the same value, which stays exact as a nears 0.
/// - y is 366 when the year from the issue date to the same date a year later contains a 29 February, else 365.
/// - "More than half a year" is read as r > y/2: Appendix B gives the half-year for bills in no other terms, and at
///   r = y/2 the two formulas agree.
/// - The money-market yield ((100 − P)/P)·(360/r): simple interest on the actual/360 basis that Section I.C names.
public final class TreasuryBills {

    private TreasuryBills() {
    }

    /// VI.A: the price from the discount rate.
    ///
    /// @param discountRate d, a decimal
    /// @param days         r, the days to maturity
    /// @return the price per 100
    public static double priceFromDiscountRate(final double discountRate, final int days) {
        checkDays(days);
        return 100.0 * (1.0 - discountRate * days / 360.0);
    }

    /// VI.C: the discount rate from the price.
    ///
    /// @param price P, per 100
    /// @param days  r, the days to maturity
    /// @return d, a decimal
    public static double discountRateFromPrice(final double price, final int days) {
        checkPrice(price);
        checkDays(days);
        return (100.0 - price) / 100.0 * (360.0 / days);
    }

    /// VI.D: the investment rate (coupon-equivalent or bond-equivalent yield) from the price.
    ///
    /// @param price      P, per 100
    /// @param days       r, the days to maturity
    /// @param daysInYear y, 365 or 366 ([#daysInYear])
    /// @return i, a decimal
    public static double investmentRate(final double price, final int days, final int daysInYear) {
        checkPrice(price);
        checkDays(days);
        checkYear(daysInYear);
        if (2 * days <= daysInYear) {
            return (100.0 - price) / price * ((double) daysInYear / days);
        }
        final double b = (double) days / daysInYear;
        final double a = days / (2.0 * daysInYear) - 0.25;
        final double c = (price - 100.0) / price;
        return 2.0 * c / (-b - Math.sqrt(b * b - 4.0 * a * c));
    }

    /// The price from the investment rate, the inverse of [#investmentRate], in any numeric type.
    ///
    /// @param algebra        the numeric type's algebra
    /// @param investmentRate i, a decimal
    /// @param days           r, the days to maturity
    /// @param daysInYear     y, 365 or 366
    /// @param <N>            the numeric type
    /// @return the price per 100
    public static <N> N priceFromInvestmentRate(final Algebra<N> algebra, final N investmentRate, final int days,
            final int daysInYear) {
        checkDays(days);
        checkYear(daysInYear);
        if (2 * days <= daysInYear) {
            return algebra.divide(100.0,
                    algebra.add(algebra.multiply(investmentRate, (double) days / daysInYear), 1.0));
        }
        final N simple = algebra.add(algebra.multiply(investmentRate, (days - daysInYear / 2.0) / daysInYear), 1.0);
        final N compound = algebra.add(algebra.divide(investmentRate, 2.0), 1.0);
        return algebra.divide(100.0, algebra.multiply(simple, compound));
    }

    /// The price from the investment rate.
    ///
    /// @param investmentRate i, a decimal
    /// @param days           r, the days to maturity
    /// @param daysInYear     y, 365 or 366
    /// @return the price per 100
    public static double priceFromInvestmentRate(final double investmentRate, final int days,
            final int daysInYear) {
        return priceFromInvestmentRate(Algebras.DOUBLE, investmentRate, days, daysInYear);
    }

    /// The money-market yield: simple interest on an actual/360 basis.
    ///
    /// @param price P, per 100
    /// @param days  r, the days to maturity
    /// @return the yield, a decimal
    public static double moneyMarketYield(final double price, final int days) {
        checkPrice(price);
        checkDays(days);
        return (100.0 - price) / price * (360.0 / days);
    }

    /// VI.D's y: 366 if the year from the issue date up to the same date a year later contains a 29 February (the
    /// issue date included), else 365.
    ///
    /// @param issueDate the bill's issue date
    /// @return 365 or 366
    public static int daysInYear(final LocalDate issueDate) {
        Objects.requireNonNull(issueDate, "issueDate");
        final LocalDate yearLater = issueDate.plusYears(1);
        for (int year = issueDate.getYear(); year <= yearLater.getYear(); year++) {
            if (LocalDate.of(year, Month.JANUARY, 1).isLeapYear()) {
                final LocalDate leapDay = LocalDate.of(year, Month.FEBRUARY, 29);
                if (!leapDay.isBefore(issueDate) && leapDay.isBefore(yearLater)) {
                    return 366;
                }
            }
        }
        return 365;
    }

    private static void checkDays(final int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("days must be positive: " + days);
        }
    }

    private static void checkPrice(final double price) {
        if (!(price > 0.0) || !Double.isFinite(price)) {
            throw new IllegalArgumentException("price must be positive and finite: " + price);
        }
    }

    private static void checkYear(final int daysInYear) {
        if (daysInYear != 365 && daysInYear != 366) {
            throw new IllegalArgumentException("daysInYear must be 365 or 366: " + daysInYear);
        }
    }
}
