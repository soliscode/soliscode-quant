/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

/// The Actual/365 (Fixed) day count: the actual number of days in the period, divided by 365, leap year or not.
///
/// Source: 2006 ISDA Definitions, Section 4.16(d): "if 'Actual/365 (Fixed)', 'Act/365 (Fixed)', 'A/365 (Fixed)' or
/// 'A/365F' is specified, the actual number of days in the Calculation Period or Compounding Period in respect of
/// which payment is being made divided by 365". The reference period plays no part.
///
/// Instances have no state; use [DayCounts#ACTUAL_365_FIXED].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual365FixedDayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 365.0;

    /// Creates an Actual/365 (Fixed) day count. [DayCounts#ACTUAL_365_FIXED] is the shared instance.
    public Actual365FixedDayCount() {
        super("Actual/365 (Fixed)");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate) / DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
