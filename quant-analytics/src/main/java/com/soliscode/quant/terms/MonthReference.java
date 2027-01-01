/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.YearMonth;

import com.soliscode.quant.model.IndexPath;

/// The level of one month, for every day of the month that is a number of months after it. The UK's index-linked gilts
/// first issued before 2005 have a lag of 8 (UK Debt Management Office, *Formulae for Calculating Gilt Prices from
/// Yields*, 4th edition, section 3).
///
/// The lag is there so that the coupon being accrued is known, and interest accrues on that coupon: its share of the
/// days, times the coupon as published. So the ratio of accrued interest is the coupon's, not settlement's
/// ([#accrualDate(LocalDate, LocalDate)]).
///
/// @param lagMonths the months from the level's month to the day's.
public record MonthReference(int lagMonths) implements IndexReference {

    /// Checks the lag.
    ///
    /// @param lagMonths the months from the level's month to the day's.
    /// @throws IllegalArgumentException naming `lagMonths` if it is negative.
    public MonthReference {
        IndexLevels.requireLag(lagMonths);
    }

    @Override
    public double level(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        return rounding.level().round(IndexLevels.monthly(index, YearMonth.from(date).minusMonths(lagMonths)))
                .doubleValue();
    }

    /// Returns the coupon's date.
    ///
    /// @param settleDate the settlement date.
    /// @param couponDate the date that the coupon's own ratio is taken on.
    /// @return the coupon's date.
    @Override
    public LocalDate accrualDate(final LocalDate settleDate, final LocalDate couponDate) {
        return couponDate;
    }
}
