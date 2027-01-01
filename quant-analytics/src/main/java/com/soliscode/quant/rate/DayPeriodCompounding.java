/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;

/// Compounding over periods of a number of days, at a rate stated on a year of another number of days (F-002
/// requirements R-34, design section 5): a rate y pays y&middot;p/Y for each period of p days, Y the days of the rate's
/// year, so over t years of 364 days the factor is
///
/// cf(y, t) = (1 + y&middot;p/Y)^(364&middot;t/p).
///
/// Mexico's Bonos M and Udibonos have p = 182 and Y = 360. Source: Banco de M&eacute;xico, *Descripci&oacute;n
/// T&eacute;cnica* of the Bonos M and *Anexo 2* of the Udibonos, "R = y &times; 182/360", each payment discounted by
/// (1 + R)^(K &minus; d/182), d the days of the running coupon and K the coupons left.
///
/// The time must be counted in years of 364 days, so a basis pairs this compounding with
/// [com.soliscode.quant.time.daycount.DayCounts#ACTUAL_364]: 364&middot;t is then the actual days exactly, but for a
/// rounding. The frequency is not read.
///
/// The domain is 1 + y&middot;p/Y &gt; 0 ([#allowsRate]). Outside it a factor over a time that is not a whole number of
/// periods is NaN.
///
/// @param periodDays the days in a compounding period, p.
/// @param yearDays   the days in the year the rate is stated on, Y.
public record DayPeriodCompounding(int periodDays, int yearDays) implements Compounding {

    /// The days in the year that the time is counted in.
    private static final double TIME_YEAR_DAYS = 364.0;

    /// Checks the days.
    ///
    /// @param periodDays the days in a compounding period, p.
    /// @param yearDays   the days in the year the rate is stated on, Y.
    /// @throws IllegalArgumentException naming `periodDays` or `yearDays` if it is not positive.
    public DayPeriodCompounding {
        requirePositive(periodDays, "periodDays");
        requirePositive(yearDays, "yearDays");
    }

    /// Returns the name, `"Every 182 days on 360"` for 182 and 360.
    ///
    /// @return the name.
    @Override
    public String name() {
        return "Every " + periodDays + " days on " + yearDays;
    }

    /// Returns the name.
    ///
    /// @return the name.
    @Override
    public String toString() {
        return name();
    }

    /// {@inheritDoc}
    /// The factor is (1 + y&middot;p/Y)^(364&middot;t/p).
    @Override
    public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
        return Math.pow(1.0 + annualRate * ratePeriod(), periods(years));
    }

    /// {@inheritDoc}
    /// The factor is (1 + y&middot;p/Y)^(364&middot;t/p).
    @Override
    public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
        final Algebra<N> alg = Algebras.of(annualRate);
        return alg.pow(alg.add(alg.multiply(annualRate, ratePeriod()), 1.0), periods(years));
    }

    /// {@inheritDoc}
    /// With n = 364&middot;t/p it is &minus;n&middot;(p/Y)&middot;(1 + y&middot;p/Y)^(&minus;n &minus; 1).
    @Override
    public double discountFactorDerivative(final double annualRate, final double years, final Frequency frequency) {
        final double periods = periods(years);
        return -periods * ratePeriod() * Math.pow(1.0 + annualRate * ratePeriod(), -periods - 1.0);
    }

    /// {@inheritDoc}
    /// It is (C^(p/(364&middot;t)) &minus; 1)&middot;Y/p.
    ///
    /// @throws IllegalArgumentException naming `years` or `compoundFactor` if it is not positive and finite: no rate
    ///         of the domain gives the factor over the time.
    @Override
    public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
        if (!(years > 0.0) || Double.isInfinite(years)) {
            throw new IllegalArgumentException("years must be positive and finite: " + years);
        }
        if (!(compoundFactor > 0.0) || Double.isInfinite(compoundFactor)) {
            throw new IllegalArgumentException("compoundFactor must be positive and finite: " + compoundFactor);
        }
        return (Math.pow(compoundFactor, 1.0 / periods(years)) - 1.0) / ratePeriod();
    }

    /// {@inheritDoc}
    /// The domain is 1 + y&middot;p/Y &gt; 0, whatever the time.
    @Override
    public boolean allowsRate(final double annualRate, final double years, final Frequency frequency) {
        return 1.0 + annualRate * ratePeriod() > 0.0
                && Compounding.finiteDiscount(this, annualRate, years, frequency);
    }

    /// The share of the rate that one period pays, p/Y.
    private double ratePeriod() {
        return (double) periodDays / yearDays;
    }

    /// The periods in a time, 364·t/p.
    private double periods(final double years) {
        return TIME_YEAR_DAYS * years / periodDays;
    }

    private static void requirePositive(final int days, final String name) {
        if (days <= 0) {
            throw new IllegalArgumentException(name + " must be positive: " + days);
        }
    }

    /// {@inheritDoc}
    /// It is: every period has the same factor.
    @Override
    public boolean isGeometric() {
        return true;
    }
}
