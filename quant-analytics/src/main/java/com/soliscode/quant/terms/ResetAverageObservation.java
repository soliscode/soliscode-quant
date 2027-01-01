/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.rate.BenchmarkRates;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;

/// An index observed at regular resets within a period, and averaged by the time each rate applies: what
/// [com.soliscode.quant.rate.FloatingRate#toAverageFixedRate] does. The first reset is at the period's start. The
/// limits of a `FloatingRate` act on each reset's rate, [LimitLevel#RATE_DAILY] here.
///
/// The index is read on each reset's own date, a weekend or a holiday included, since there is no calendar here: the
/// fixings of a [com.soliscode.quant.model.ForwardRatePath] need a rate for each such date that has passed.
///
/// @param reset how often the rate is reset.
public record ResetAverageObservation(Frequency reset) implements RateObservation {

    /// Checks the reset.
    ///
    /// @param reset how often the rate is reset.
    /// @throws NullPointerException if `reset` is `null`.
    /// @throws IllegalArgumentException naming `reset` if it is [Frequency#AT_MATURITY], which never resets.
    public ResetAverageObservation {
        Objects.requireNonNull(reset, "reset");
        if (reset.getPeriod().isZero()) {
            throw new IllegalArgumentException("reset must have a period: " + reset);
        }
    }

    @Override
    public double periodRate(final BenchmarkRates index, final IndexedRate rate, final InterestRateBasis basis,
            final CouponPeriod period) {
        final LocalDate end = period.accrual().getEndDate();
        double sum = 0.0;
        double years = 0.0;
        LocalDate date = period.accrual().getStartDate();
        while (date.isBefore(end)) {
            final LocalDate following = date.plus(reset.getPeriod());
            final LocalDate next = following.isBefore(end) ? following : end;
            final double weight = basis.getDayCount().yearFraction(date, next);
            sum += rate.limited(index.getAtDate(date)) * weight;
            years += weight;
            date = next;
        }
        // A 30/360 day count can give a short period no time: the rate is then the first reset's.
        return rate.rate(years == 0.0 ? rate.limited(index.getAtDate(period.accrual().getStartDate())) : sum / years);
    }

    /// {@inheritDoc}
    ///
    /// @return `true`: the spread is added to what is observed of the index.
    @Override
    public boolean isLinearInSpread() {
        return true;
    }
}
