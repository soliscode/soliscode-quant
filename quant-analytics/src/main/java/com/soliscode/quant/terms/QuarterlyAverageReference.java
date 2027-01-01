/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import com.soliscode.quant.model.IndexPath;

/// The capital value K of an Australian Treasury Indexed Bond, per 100 (Australian Office of Financial Management,
/// *Treasury Indexed Bonds*). The base that goes with it is `new IndexBase.Level(100)`.
///
/// K is 100 at the start, and on each quarterly interest date after it grows by p per cent, the average quarterly
/// change of the index over two quarters: p = 50 times (CPI_t/CPI_(t-2) - 1), rounded to 2 decimals, with CPI_t the
/// index of the calendar quarter two before the interest date's. K is rounded to 2 decimals. The office's text does not
/// say so, and its worked example follows from the published index only then.
///
/// Between two interest dates the level is K_t(1 + p/100)^(-f/d), with t the next one, f the days to it and d the days
/// in its quarter. On an interest date a payment is at that date's K and a settlement at the formula with f = d
/// ([#settlementLevel]), which differ by the rounding of K.
///
/// The path has each quarter's index under the quarter's last month.
///
/// @param start             the date K is 100, the bond's first.
/// @param firstInterestDate the first interest date, at most three months after the start. The others follow it every
///                          three months.
public record QuarterlyAverageReference(LocalDate start, LocalDate firstInterestDate) implements IndexReference {

    private static final int QUARTER = 3;
    private static final int PLACES = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal HALF_OF_HUNDRED = BigDecimal.valueOf(50);

    /// Checks the dates.
    ///
    /// @param start             the date K is 100.
    /// @param firstInterestDate the first interest date.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `firstInterestDate` if it is not after the start, or is more than three
    ///         months after it.
    public QuarterlyAverageReference {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(firstInterestDate, "firstInterestDate");
        if (!firstInterestDate.isAfter(start) || firstInterestDate.isAfter(start.plusMonths(QUARTER))) {
            throw new IllegalArgumentException("firstInterestDate " + firstInterestDate + " must be after the start "
                    + start + ", and no more than three months after it");
        }
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `date` if it is before the start.
    @Override
    public double level(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        return level(index, date, rounding, true);
    }

    /// Returns the level for a settlement on a day: the formula between two interest dates, on an interest date too.
    ///
    /// @param index    the index.
    /// @param date     the day.
    /// @param rounding how the level is rounded.
    /// @return the level.
    /// @throws com.soliscode.quant.model.MissingFactorException if the index has no level for a quarter it needs.
    /// @throws IllegalArgumentException naming `date` if it is before the start.
    @Override
    public double settlementLevel(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        return level(index, date, rounding, false);
    }

    private double level(final IndexPath index, final LocalDate date, final IndexRounding rounding,
            final boolean payment) {
        if (date.isBefore(start)) {
            throw new IllegalArgumentException("date " + date + " is before the start of the index, " + start);
        }
        BigDecimal capital = HUNDRED;
        LocalDate next = firstInterestDate;
        for (int quarters = 1;; quarters++) {
            final BigDecimal growth = BigDecimal.ONE.add(change(index, next).divide(HUNDRED));
            capital = capital.multiply(growth).setScale(PLACES, RoundingMode.HALF_UP);
            if (payment && date.equals(next)) {
                return rounding.level().round(capital).doubleValue();
            }
            if (date.isBefore(next)) {
                final LocalDate last = firstInterestDate.plusMonths((long) QUARTER * (quarters - 2));
                final double left = (double) ChronoUnit.DAYS.between(date, next) / ChronoUnit.DAYS.between(last, next);
                return rounding.level().round(capital.doubleValue() * Math.pow(growth.doubleValue(), -left));
            }
            next = firstInterestDate.plusMonths((long) QUARTER * quarters);
        }
    }

    /// The average quarterly change, in per cent, that K grows by on an interest date.
    private static BigDecimal change(final IndexPath index, final LocalDate interestDate) {
        final YearMonth month = YearMonth.from(interestDate);
        final YearMonth quarter = month.plusMonths((QUARTER - month.getMonthValue() % QUARTER) % QUARTER)
                .minusMonths(2 * QUARTER);
        final BigDecimal now = IndexLevels.monthly(index, quarter);
        final BigDecimal before = IndexLevels.monthly(index, quarter.minusMonths(2 * QUARTER));
        return HALF_OF_HUNDRED.multiply(now.subtract(before)).divide(before, IndexLevels.DIGITS)
                .setScale(PLACES, RoundingMode.HALF_UP);
    }
}
