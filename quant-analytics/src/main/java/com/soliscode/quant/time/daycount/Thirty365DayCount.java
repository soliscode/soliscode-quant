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

/// The 30/365 day count: the days counted in thirty-day months, as 30E/360 counts them ([Thirty360EDayCount]), divided
/// by 365.
///
/// Sources:
/// - ISO 15022, the day count code A002 (field `:22F::MICO`), "30/365", as FIX gives it (`CouponDayCountCodeSet`,
///   tag 1950, value 18): a 31st is taken as the 30th and the end of February as it is, over a year of 365 days.
/// - QuantLib, `Thirty365` (`ql/time/daycounters/thirty365.cpp`), "date adjustment rules as in ISO 20022": a 31st
///   becomes the 30th, on either date.
///
/// Its months are thirty days but its year is not 360 days, so it is not a 30/360 count ([#isThirty360()]). The
/// reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_365].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty365DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 365.0;

    /// Creates a 30/365 day count. [DayCounts#THIRTY_365] is the shared instance.
    public Thirty365DayCount() {
        super("30/365");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        final int day1 = Math.min(firstDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        final int day2 = Math.min(secondDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        return thirty360Days(firstDate, day1, secondDate, day2);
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
