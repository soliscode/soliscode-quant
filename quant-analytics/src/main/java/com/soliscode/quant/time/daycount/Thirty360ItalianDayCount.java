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
import java.time.Month;

/// The Italian 30/360 day count: 30E/360 ([Thirty360EDayCount]), with any date in February after the 27th counted as
/// the 30th.
///
/// Source: QuantLib, `Thirty360::Italian` (`ql/time/daycounters/thirty360.hpp` and `thirty360.cpp`), added by the
/// user's decision (#61): "starting dates or ending dates that occur on February and are greater than 27 become
/// equal to 30 for computational sake"; a 31st becomes the 30th on either date, as under 30E/360. No ISDA or ICMA
/// text defines it. The year fraction is the number of days divided by 360, and the reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_360_ITALIAN].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360ItalianDayCount extends AbstractDayCount {

    /// Creates a 30/360 Italian day count. [DayCounts#THIRTY_360_ITALIAN] is the shared instance.
    public Thirty360ItalianDayCount() {
        super("30/360 Italian");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        final int day1 = italianDay(firstDate);
        final int day2 = italianDay(secondDate);
        return thirty360Days(firstDate, day1, secondDate, day2);
    }

    /// A 30/360 count: thirty-day months and a 360-day year.
    ///
    /// @return `true`
    @Override
    public boolean isThirty360() {
        return true;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / (double) THIRTY_360_DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }

    /// The day of the month, the 30th for a 31st or for a day of February after the 27th.
    private static int italianDay(final LocalDate date) {
        final int day = date.getDayOfMonth();
        if (date.getMonth() == Month.FEBRUARY && day > 27) {
            return THIRTY_360_DAYS_IN_MONTH;
        }
        return Math.min(day, THIRTY_360_DAYS_IN_MONTH);
    }
}
