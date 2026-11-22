/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

/// The Actual/360 day count: the actual number of days in the period, divided by 360.
///
/// Source: 2006 ISDA Definitions, Section 4.16(e): "if 'Actual/360', 'Act/360' or 'A/360' is specified, the actual
/// number of days in the Calculation Period or Compounding Period in respect of which payment is being made divided
/// by 360". It is also ICMA Rule 251.1(i), part 1. The reference period plays no part.
///
/// Instances have no state; use [DayCounts#ACTUAL_360].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual360DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 360.0;

    /// Creates an Actual/360 day count. [DayCounts#ACTUAL_360] is the shared instance.
    public Actual360DayCount() {
        super("Actual/360");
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
