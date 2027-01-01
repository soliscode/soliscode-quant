/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;

import com.soliscode.quant.model.IndexPath;

/// Which level of an index applies to a day (F-002 requirements R-23): of which months, and how it is interpolated
/// between them.
///
/// A caller may implement it for a rule the library does not have. It should be an immutable value with an `equals` of
/// its own.
public interface IndexReference {

    /// Returns the reference level for a day. It must be positive and finite: a payment that reads another is refused.
    ///
    /// @param index    the index.
    /// @param date     the day.
    /// @param rounding how the level is rounded ([IndexRounding#level()]).
    /// @return the level.
    /// @throws com.soliscode.quant.model.MissingFactorException if the index has no level for a month it needs.
    double level(IndexPath index, LocalDate date, IndexRounding rounding);

    /// Returns the reference level for a settlement on a day, which the unit of a real price is taken at. By default it
    /// is the day's own, [#level]. Australia's formula has another on an interest date ([QuarterlyAverageReference]).
    ///
    /// @param index    the index.
    /// @param date     the settlement date.
    /// @param rounding how the level is rounded ([IndexRounding#level()]).
    /// @return the level.
    /// @throws com.soliscode.quant.model.MissingFactorException if the index has no level for a month it needs.
    default double settlementLevel(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        return level(index, date, rounding);
    }

    /// Returns the date whose level the interest accrued to a settlement date is taken at. By default it is the
    /// settlement date. Where a market accrues a share of the coupon that will be paid, it is the coupon's
    /// ([MonthReference]).
    ///
    /// @param settleDate the settlement date.
    /// @param couponDate the date that the ratio of the coupon being accrued is taken on.
    /// @return the date.
    default LocalDate accrualDate(final LocalDate settleDate, final LocalDate couponDate) {
        return settleDate;
    }
}
