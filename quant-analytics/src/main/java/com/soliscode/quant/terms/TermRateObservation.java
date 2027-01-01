/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.rate.BenchmarkRates;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.calendar.Calendar;

/// An index observed once for a period (F-002 requirements R-10), such as six-month EURIBOR two business days before
/// the period starts.
///
/// Its fixings are dated by the day they are made. A [com.soliscode.quant.model.ForwardRatePath] takes a forward from
/// the date it is asked for, which for a rate fixed ahead is before the deposit it is for starts:
/// [com.soliscode.quant.model.ForwardRatePath#startingAfter] gives one that takes it from the deposit's start.
///
/// @param fixingLag the business days before the period's start or end that the rate is fixed. With 0, a date that is
///                  not a business day has the rate of the business day before.
/// @param calendar  the calendar of those days.
/// @param time      whether it is fixed for the period's start or its end.
public record TermRateObservation(int fixingLag, Calendar calendar, FixingTime time) implements RateObservation {

    /// Checks the parts.
    ///
    /// @param fixingLag the business days before the period's start or end that the rate is fixed.
    /// @param calendar  the calendar of those days.
    /// @param time      whether it is fixed for the period's start or its end.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `fixingLag` if it is negative.
    public TermRateObservation {
        Objects.requireNonNull(calendar, "calendar");
        Objects.requireNonNull(time, "time");
        if (fixingLag < 0) {
            throw new IllegalArgumentException("fixingLag must not be negative: " + fixingLag);
        }
    }

    @Override
    public double periodRate(final BenchmarkRates index, final IndexedRate rate, final InterestRateBasis basis,
            final CouponPeriod period) {
        final LocalDate date = time == FixingTime.IN_ADVANCE ? period.accrual().getStartDate()
                : period.accrual().getEndDate();
        return rate.rate(rate.limited(index.getAtDate(observedFor(date))));
    }

    /// Returns the date that a rate for a period starting on the settlement date is fixed.
    ///
    /// @param settleDate the settlement date.
    /// @return the date.
    @Override
    public LocalDate observedFor(final LocalDate settleDate) {
        return fixingLag == 0 ? calendar.previousBusinessDateIfHoliday(settleDate)
                : calendar.minusBusinessDays(settleDate, fixingLag);
    }

    /// {@inheritDoc}
    ///
    /// @return `true`: the spread is added to what is observed of the index.
    @Override
    public boolean isLinearInSpread() {
        return true;
    }
}
