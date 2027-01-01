/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.time.calendar.Calendar;

/// A constant rate of growth from one month's level to the next: with m the month of the last anchor day on or before
/// a date and L the lag, I(m-L) times [I(m-L+1)/I(m-L)]^s, s the share of the days to the next anchor day that have
/// passed. On the anchor day only the first month's level is read.
///
/// - Brazil's NTN-B has a lag of 1 and the 15th. The National Treasury counts calendar days in its own document, and
///   the secondary market business days (ANBIMA), so the two have different values between the dates.
/// - Chile's UF has a lag of 2 and the 9th, on calendar days (Central Bank of Chile).
///
/// @param lagMonths    the months from the level that applies on the anchor day to that day's month.
/// @param day          the anchor day, from 1 to 28.
/// @param businessDays the calendar whose business days are counted, the first day and not the last, or empty for all
///                     days.
public record GeometricReference(int lagMonths, int day, Optional<Calendar> businessDays)
        implements IndexReference {

    /// Checks the parts.
    ///
    /// @param lagMonths    the months from the level that applies on the anchor day to that day's month.
    /// @param day          the anchor day.
    /// @param businessDays the calendar whose business days are counted, or empty for all days.
    /// @throws NullPointerException if `businessDays` is `null`.
    /// @throws IllegalArgumentException naming `lagMonths` if it is negative, or `day` if it is not from 1 to 28.
    public GeometricReference {
        IndexLevels.requireLag(lagMonths);
        IndexLevels.requireAnchor(day, "day");
        Objects.requireNonNull(businessDays, "businessDays");
    }

    @Override
    public double level(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        final LocalDate anchor = IndexLevels.anchor(date, day);
        final YearMonth month = YearMonth.from(anchor).minusMonths(lagMonths);
        final BigDecimal first = IndexLevels.monthly(index, month);
        final long days = days(anchor, date);
        if (days == 0) {
            return rounding.level().round(first).doubleValue();
        }
        final double growth = IndexLevels.monthly(index, month.plusMonths(1)).doubleValue() / first.doubleValue();
        final double share = (double) days / days(anchor, anchor.plusMonths(1));
        return rounding.level().round(first.doubleValue() * Math.pow(growth, share));
    }

    private long days(final LocalDate from, final LocalDate to) {
        return businessDays.isEmpty() ? ChronoUnit.DAYS.between(from, to)
                : from.datesUntil(to).filter(businessDays.get()::isBusinessDay).count();
    }
}
