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

/// The 30E+/360 day count: 30E/360 ([Thirty360EDayCount]), except that an ending 31st becomes the 1st of the next
/// month.
///
/// Sources:
/// - FIX Trading Community, FIX Latest, `CouponDayCountCodeSet` (tag 1950), value 13, `ThirtyEPlus360`: "Variation
///   on 30E/360. Date adjustment rules: (1) If Date1 falls on the 31st, then change it to the 30th; (2) If Date2
///   falls on the 31st, then change it to 1 and increase Month2 by one, i.e. next month."
/// - OpenGamma, *Interest Rate Instruments and Market Conventions Guide*, edition 2.0 (2013), chapter 3, section 6,
///   which gives the same rules. No ISDA, ICMA or national text was found; it is added by the user's decision (#61).
///
/// Moving an ending 31st to the 1st of the next month adds 30 for the month and takes 30 off the day, so D2 counts
/// as 31 there. A period that starts and ends on the same day is no days: on a 31st the two rules would make it the
/// 30th to the 1st of the next month, one day, for a period of no time. The year fraction is the number of days
/// divided by 360, and the reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_E_PLUS_360].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360EPlusDayCount extends AbstractDayCount {

    /// Creates a 30E+/360 day count. [DayCounts#THIRTY_E_PLUS_360] is the shared instance.
    public Thirty360EPlusDayCount() {
        super("30E+/360");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        if (firstDate.equals(secondDate)) {
            return 0;
        }
        final int day1 = Math.min(firstDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        int day2 = secondDate.getDayOfMonth();
        int monthShift = 0;
        if (day2 == 31) {
            // The 1st of the next month.
            day2 = 1;
            monthShift = 1;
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
