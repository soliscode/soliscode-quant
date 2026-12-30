/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.time.LocalDate;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

/// An overnight benchmark that can compound itself over many days at once, where its rates are projected (F-002 design
/// section 2.1). A coupon that compounds daily for years asks for one factor in place of a rate for each day.
///
/// The factor is the product, over the business days of the fixing calendar, of 1 + r·n/B, with n the days from one
/// business day to the next. A projected overnight rate runs over those same days, so the product is the ratio of two
/// discount factors, whatever the shape of the curve.
public interface CompoundedRates {

    /// Returns the first business day from which every rate is projected: no rate from there on is a fixing.
    /// It is [LocalDate#MAX] where the rates cannot be compounded at once, and are then read day by day.
    ///
    /// @return the date.
    LocalDate projectedFrom();

    /// Returns the day count of the projected rates, B above. The factor is a coupon's only where the coupon weights
    /// its days by the same one.
    ///
    /// @return the day count.
    DayCount dayCount();

    /// Returns the calendar whose business days the projected rates are for. The factor is a coupon's only where the
    /// coupon observes the same days.
    ///
    /// @return the calendar.
    Calendar fixingCalendar();

    /// Returns the growth of 1 compounded each business day from one business day to a later one.
    ///
    /// @param from the first day, a business day on or after [#projectedFrom()].
    /// @param to   the day the last rate runs to, a business day on or after `from`.
    /// @return the factor.
    /// @throws IllegalArgumentException if `from` is before [#projectedFrom()] or after `to`.
    double compoundFactor(LocalDate from, LocalDate to);
}
