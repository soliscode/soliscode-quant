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

/// The 30/Actual day count: the days counted in thirty-day months, as 30E/360 counts them ([Thirty360EDayCount]),
/// over a year as long as Actual/Actual (ICMA) makes it ([ActualActualICMADayCount]): the actual days of the coupon
/// period times the coupon periods in a year.
///
/// Source: ISO 15022, the day count code A003 (field `:22F::MICO`), "30/Actual", as FIX gives it
/// (`CouponDayCountCodeSet`, tag 1950, value 19): "a 31 is assumed to be a 30 and the 28 February (or 29 February for
/// a leap year) is assumed to be a 28 (or 29). The assumed number of days in a year is computed as the actual number
/// of days in the coupon period multiplied by the number of interest payments in the year." So the days are
/// 30E/360's, the 31st becoming the 30th on either date. Added by the user's decision (#61).
///
/// [#yearFraction(LocalDate, LocalDate, LocalDate, LocalDate)] takes the regular coupon period, and sums over the
/// regular periods an irregular period falls in, as Actual/Actual (ICMA) does. [#yearFraction(LocalDate, LocalDate)]
/// has no coupon period, so it measures against annual periods starting on the first date. The days are the 30E/360
/// days. Its year is not 360 days, so it is not a 30/360 count ([#isThirty360()]).
///
/// Instances have no state; use [DayCounts#THIRTY_ACTUAL].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class ThirtyActualDayCount extends AbstractDayCount {

    /// Creates a 30/Actual day count. [DayCounts#THIRTY_ACTUAL] is the shared instance.
    public ThirtyActualDayCount() {
        super("30/Actual");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return DayCounts.THIRTY_E_360.daysBetween(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate);
        }
        return yearFraction(firstDate, secondDate, firstDate, firstDate.plusYears(1));
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException if the reference period does not end after it starts, or is shorter than
    ///      half a month, so that it gives no coupon frequency
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return RegularPeriods.yearFraction(firstDate, secondDate, refPeriodStart, refPeriodEnd,
            (from, to, start, end, periodsPerYear) ->
                daysBetween(from, to) / (actualDays(start, end) * periodsPerYear));
    }
}
