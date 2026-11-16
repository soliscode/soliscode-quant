/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

/// The NL/360 day count: the actual number of days in the period, not counting 29 February, divided by 360.
///
/// Source: FIX Trading Community, FIX Latest, `CouponDayCountCodeSet` (tag 1950), value 16, `NL360`: "This is the
/// same as Act/360, with the exception of leap days (29th February) which are ignored." The leap days are counted
/// out as NL/365 counts them ([NoLeap365DayCount]): each 29 February after the first date and on or before the
/// second.
///
/// The reference period plays no part.
///
/// Instances have no state; use [DayCounts#NL_360].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class NoLeap360DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 360.0;

    /// Creates an NL/360 day count. [DayCounts#NL_360] is the shared instance.
    public NoLeap360DayCount() {
        super("NL/360");
    }

    /// {@inheritDoc}
    ///
    /// The days are the actual days less each 29 February after `firstDate` and on or before `secondDate`.
    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        return actualDays(firstDate, secondDate) - leapDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
