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
package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.convention.CouponTerms;
import com.soliscode.quant.calc.convention.MsrbConvention;
import com.soliscode.quant.calc.convention.Redemption;
import com.soliscode.quant.calc.convention.StreetConvention;
import com.soliscode.quant.calc.convention.TreasuryBills;
import com.soliscode.quant.calc.convention.YieldConvention;
import com.soliscode.quant.calc.convention.YieldResult;
import com.soliscode.quant.calc.convention.YieldToWorst;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.daycount.DayCount;

/// A bond's prices and yields by its market's convention (F-006 R-25, design section 4, "Bonds").
///
/// A bond uses its market's convention when the market has one, the bond's yield basis is the market's default, and
/// it has no put; otherwise it keeps its day-count discounting. Prices and accrued interest are in the bond's
/// notional units, as its other price methods are: the conventions' per-100 figures times notional / 100.
final class MarketYields {

    private MarketYields() {
    }

    /// The convention the bond prices by, if any.
    ///
    /// @param bond the bond
    /// @return its market's convention, or empty when the bond keeps its day-count discounting
    static Optional<YieldConvention> conventionOf(final AbstractBond bond) {
        final BondMarket market = bond.getMarket();
        final Optional<YieldConvention> convention = market.getYieldConvention();
        if (convention.isEmpty() || !bond.getYieldBasis().equals(market.getDefaultYieldBasis())
                || bond.getOptions().stream().anyMatch(EmbeddedOption::isHolderOption)
                || (bond instanceof FixedCouponBond coupon && !hasConventionFrequency(coupon))) {
            return Optional.empty();
        }
        return convention;
    }

    /// Whether a coupon bond pays 1, 2, 4 or 12 times a year, the frequencies the conventions price; a bond paying
    /// weekly or daily keeps its day-count discounting.
    private static boolean hasConventionFrequency(final FixedCouponBond bond) {
        final double perYear = bond.getCouponRate().getBasis().getFrequency().getTimesPerYear();
        return perYear == 1.0 || perYear == 2.0 || perYear == 4.0 || perYear == 12.0;
    }

    /// The terms of a fixed-coupon bond, its regular grid placed as its schedule places it (`PeriodicSchedule`,
    /// whose default stub convention generates backward): anchored at the explicit last regular date, or else at
    /// maturity, and on month ends if the roll is end of month and that anchor is a month end.
    ///
    /// @param bond the bond
    /// @return its terms
    static CouponTerms couponTerms(final FixedCouponBond bond) {
        final FixedRate rate = bond.getCouponRate();
        final int perYear = (int) Math.round(rate.getBasis().getFrequency().getTimesPerYear());
        final int months = 12 / perYear;
        final LocalDate dated = bond.getFirstSettleDate();
        final LocalDate maturity = bond.getMaturityDate();
        final boolean endOfMonthRoll = RollConventions.END_OF_MONTH.equals(bond.getRollConvention());
        final LocalDate last = bond.getLastRegularDate().orElse(maturity);
        final boolean endOfMonth = endOfMonthRoll && isMonthEnd(last);
        final LocalDate firstRegular = bond.getFirstRegularDate()
                .orElseGet(() -> firstOnOrAfter(last, dated, months, endOfMonth));
        return new CouponTerms(rate.getAnnualRate(), perYear, dated, firstRegular, last, maturity, endOfMonth);
    }

    /// The prices of a coupon bond: its convention to the lower of call and maturity.
    ///
    /// @param bond       the bond
    /// @param convention its convention
    /// @param terms      its terms
    /// @param tradeDate  the trade date
    /// @param settle     the settlement date
    /// @return the formula
    static Formula coupon(final AbstractBond bond, final YieldConvention convention, final CouponTerms terms,
            final LocalDate tradeDate, final LocalDate settle) {
        final List<Redemption> candidates = YieldToWorst.candidates(bond.getMaturityDate(), bond.getOptions(),
                bond.getOriginalNotional(), tradeDate, settle);
        final double accrued = convention.accruedInterest(terms, settle);
        return new Formula() {
            @Override
            public <N> N cleanPrice(final Algebra<N> algebra, final Redemption redemption, final N yield) {
                return convention.priceFromYield(algebra, terms, settle, redemption, yield);
            }

            @Override
            public double yieldFromPrice(final Redemption redemption, final double cleanPrice) {
                return convention.yieldFromPrice(terms, settle, redemption, cleanPrice);
            }

            @Override
            public List<Redemption> candidates() {
                return candidates;
            }

            @Override
            public double accruedPer100() {
                return accrued;
            }
        };
    }

    /// Whether a zero in a market with this convention is a Treasury bill: a Treasury zero maturing within a year of
    /// its issue date (F-006 R-15).
    ///
    /// @param convention the market's convention
    /// @param bond       the zero
    /// @return `true` for a bill
    static boolean isBill(final YieldConvention convention, final AbstractBond bond) {
        return convention == StreetConvention.US_TREASURY
                && !bond.getMaturityDate().isAfter(bond.getFirstSettleDate().plusYears(1));
    }

    /// The prices of a Treasury bill: the investment rate of 31 CFR Part 356, Appendix B, VI.D (F-006 R-13, R-15).
    ///
    /// @param bond   the bill
    /// @param settle the settlement date
    /// @return the formula
    static Formula bill(final AbstractBond bond, final LocalDate settle) {
        final int days = (int) ChronoUnit.DAYS.between(settle, bond.getMaturityDate());
        if (days <= 0) {
            throw new IllegalArgumentException("settle " + settle + " must be before maturity "
                    + bond.getMaturityDate());
        }
        final int daysInYear = TreasuryBills.daysInYear(bond.getFirstSettleDate());
        final List<Redemption> candidates = List.of(Redemption.atPar(bond.getMaturityDate()));
        return new Formula() {
            @Override
            public <N> N cleanPrice(final Algebra<N> algebra, final Redemption redemption, final N yield) {
                return TreasuryBills.priceFromInvestmentRate(algebra, yield, days, daysInYear);
            }

            @Override
            public double yieldFromPrice(final Redemption redemption, final double cleanPrice) {
                return TreasuryBills.investmentRate(cleanPrice, days, daysInYear);
            }

            @Override
            public List<Redemption> candidates() {
                return candidates;
            }

            @Override
            public double accruedPer100() {
                return 0.0;
            }
        };
    }

    /// The prices of a bond paying interest only at maturity: MSRB Rule G-33(b)(i)(A) and (b)(ii)(A), on the
    /// issuer's day count (G-33(e)(i)), with B the days in its year (F-006 R-19).
    ///
    /// @param bond        the bond
    /// @param accrualRate its rate and basis
    /// @param settle      the settlement date
    /// @return the formula
    static Formula interestAtMaturity(final AbstractBond bond, final FixedRate accrualRate, final LocalDate settle) {
        final DayCount dayCount = accrualRate.getBasis().getDayCount();
        final LocalDate dated = bond.getFirstSettleDate();
        final LocalDate maturity = bond.getMaturityDate();
        if (!settle.isBefore(maturity) || settle.isBefore(dated)) {
            throw new IllegalArgumentException("settle " + settle + " must be from the dated date " + dated
                    + " and before maturity " + maturity);
        }
        final int toRedeem = dayCount.daysBetween(dated, maturity);
        final int accruedDays = dayCount.daysBetween(dated, settle);
        final double daysInYear = toRedeem / dayCount.yearFraction(dated, maturity);
        final double rate = accrualRate.getAnnualRate();
        final List<Redemption> candidates = List.of(Redemption.atPar(maturity));
        return new Formula() {
            @Override
            public <N> N cleanPrice(final Algebra<N> algebra, final Redemption redemption, final N yield) {
                return MsrbConvention.interestAtMaturityPrice(algebra, 100.0, rate, yield, accruedDays, toRedeem,
                        daysInYear);
            }

            @Override
            public double yieldFromPrice(final Redemption redemption, final double cleanPrice) {
                return MsrbConvention.interestAtMaturityYield(100.0, rate, cleanPrice, accruedDays, toRedeem,
                        daysInYear);
            }

            @Override
            public List<Redemption> candidates() {
                return candidates;
            }

            @Override
            public double accruedPer100() {
                return 100.0 * rate * accruedDays / daysInYear;
            }
        };
    }

    /// The accrued interest in the bond's notional units.
    ///
    /// @param bond    the bond
    /// @param formula its formula
    /// @return the accrued interest
    static double accrued(final AbstractBond bond, final Formula formula) {
        return formula.accruedPer100() * bond.getOriginalNotional() / 100.0;
    }

    /// The present value (clean price plus accrued interest) at a yield, to the lowest-priced redemption.
    ///
    /// @param bond    the bond
    /// @param formula its formula
    /// @param yield   the yield
    /// @return the present value in the bond's notional units
    static double presentValue(final AbstractBond bond, final Formula formula, final double yield) {
        return (worstForYield(formula, yield).price() + formula.accruedPer100()) * bond.getOriginalNotional() / 100.0;
    }

    /// The price at a yield, by the bond's price convention.
    ///
    /// @param bond    the bond
    /// @param formula its formula
    /// @param yield   the yield
    /// @return the price in the bond's notional units
    static double price(final AbstractBond bond, final Formula formula, final double yield) {
        return bond.getPriceConvention().priceFromPresentValue(presentValue(bond, formula, yield),
                accrued(bond, formula));
    }

    /// The price analysis at a yield: the present value with its first and second derivatives in the yield.
    ///
    /// @param bond    the bond
    /// @param formula its formula
    /// @param yield   the yield
    /// @param settle  the settlement date
    /// @return the analysis
    static YieldAnalysis analysis(final AbstractBond bond, final Formula formula, final double yield,
            final LocalDate settle) {
        final YieldResult worst = worstForYield(formula, yield);
        final double scale = bond.getOriginalNotional() / 100.0;
        final DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        final DerivativeStructure pvD = formula.cleanPrice(Algebras.DERIVATIVE_STRUCTURE, worst.redemption(), yieldD)
                .add(formula.accruedPer100()).multiply(scale);
        final double accrued = accrued(bond, formula);
        final double price = bond.getPriceConvention().priceFromPresentValue(pvD.getValue(), accrued);
        return new YieldAnalysis(pvD, price, yield, settle, worst.redemption().date(), accrued);
    }

    /// The yield from a price, by the bond's price convention: the lowest yield to the candidate redemptions.
    ///
    /// @param bond    the bond
    /// @param formula its formula
    /// @param price   the price in the bond's notional units
    /// @return the yield
    static double yieldFromPrice(final AbstractBond bond, final Formula formula, final double price) {
        final PriceConvention priceConvention = bond.getPriceConvention();
        final double presentValue = priceConvention.presentValueFromPrice(price, accrued(bond, formula));
        final double clean = presentValue * 100.0 / bond.getOriginalNotional() - formula.accruedPer100();
        YieldResult worst = null;
        for (final Redemption redemption : formula.candidates()) {
            final double yield = formula.yieldFromPrice(redemption, clean);
            if (worst == null || yield < worst.yieldRate()) {
                worst = new YieldResult(yield, clean, formula.accruedPer100(), redemption);
            }
        }
        return Objects.requireNonNull(worst).yieldRate();
    }

    private static YieldResult worstForYield(final Formula formula, final double yield) {
        YieldResult worst = null;
        for (final Redemption redemption : formula.candidates()) {
            final double clean = formula.cleanPrice(Algebras.DOUBLE, redemption, yield);
            if (worst == null || clean < worst.price()) {
                worst = new YieldResult(yield, clean, formula.accruedPer100(), redemption);
            }
        }
        return Objects.requireNonNull(worst);
    }

    private static boolean isMonthEnd(final LocalDate date) {
        return date.getDayOfMonth() == date.lengthOfMonth();
    }

    private static LocalDate gridDate(final LocalDate anchor, final long periods, final int months,
            final boolean endOfMonth) {
        final LocalDate date = anchor.plusMonths(periods * months);
        return endOfMonth ? date.withDayOfMonth(date.lengthOfMonth()) : date;
    }

    private static LocalDate firstOnOrAfter(final LocalDate anchor, final LocalDate limit, final int months,
            final boolean endOfMonth) {
        long k = 0;
        while (!gridDate(anchor, k - 1, months, endOfMonth).isBefore(limit)) {
            k--;
        }
        return gridDate(anchor, k, months, endOfMonth);
    }

    /// The pieces a bond's prices need: the clean price per 100 to a redemption at a yield, and back, the candidate
    /// redemptions, and the accrued interest per 100.
    interface Formula {

        /// The clean price per 100 to a redemption at a yield.
        ///
        /// @param algebra    the numeric type's algebra
        /// @param redemption the redemption
        /// @param yield      the yield
        /// @param <N>        the numeric type
        /// @return the clean price
        <N> N cleanPrice(Algebra<N> algebra, Redemption redemption, N yield);

        /// The yield to a redemption from a clean price per 100.
        ///
        /// @param redemption the redemption
        /// @param cleanPrice the clean price
        /// @return the yield
        double yieldFromPrice(Redemption redemption, double cleanPrice);

        /// The candidate redemptions, earliest first.
        ///
        /// @return the candidates
        List<Redemption> candidates();

        /// The accrued interest per 100 at settlement.
        ///
        /// @return the accrued interest
        double accruedPer100();
    }
}
