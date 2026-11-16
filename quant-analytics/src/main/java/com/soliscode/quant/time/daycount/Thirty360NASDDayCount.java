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

/// The 30/360 day count of the National Association of Securities Dealers (NASD), now FINRA's Uniform Practice
/// Code.
///
/// Sources:
/// - QuantLib, `Thirty360::NASD` (`ql/time/daycounters/thirty360.hpp` and `thirty360.cpp`), added by the user's
///   decision (#61): "if the starting date is the 31st of a month, it becomes equal to the 30th of the same month.
///   If the ending date is the 31st of a month and the starting date is earlier than the 30th of a month, the ending
///   date becomes equal to the 1st of the next month, otherwise the ending date becomes equal to the 30th of the
///   same month."
/// - FINRA Rule 11620(b), the NASD's rule, whose examples it meets: the 1st to the 31st of a month is 30 days, and
///   the 30th or 31st to the 31st of the next month is 30.
///
/// Moving an ending 31st to the 1st of the next month adds 30 for the month and takes 30 off the day, so the count
/// is the same as leaving it the 31st: the days are those of 30/360 (ISDA) ([Thirty360ISDADayCount]) for every
/// pair of dates, under another name. The year fraction is the number of days divided by 360, and the reference
/// period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_360_NASD].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360NASDDayCount extends AbstractDayCount {

    /// Creates a 30/360 NASD day count. [DayCounts#THIRTY_360_NASD] is the shared instance.
    public Thirty360NASDDayCount() {
        super("30/360 NASD");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        final int day1 = Math.min(firstDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        int day2 = secondDate.getDayOfMonth();
        int monthShift = 0;
        if (day2 == 31) {
            if (day1 < THIRTY_360_DAYS_IN_MONTH) {
                // The 1st of the next month.
                day2 = 1;
                monthShift = 1;
            } else {
                day2 = THIRTY_360_DAYS_IN_MONTH;
            }
        }
        return thirty360Days(firstDate, day1, secondDate, day2) + THIRTY_360_DAYS_IN_MONTH * monthShift;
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
}
