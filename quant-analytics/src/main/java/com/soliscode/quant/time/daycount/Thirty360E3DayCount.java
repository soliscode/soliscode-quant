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

import static com.soliscode.quant.time.Dates.isLastDayOfMonth;

/// The 30E3/360 day count (Eurobond basis model three): 30E/360 ([Thirty360EDayCount]), with the last day of
/// February counted as the 30th on either date.
///
/// Sources:
/// - ISO 15022, the day count code A013 (field `:22F::MICO`), "30E3/360 (Eurobond basis model 3)", as FIX gives it
///   (`CouponDayCountCodeSet`, tag 1950, value 22): dates on the 31st become the 30th, and "the last day of February
///   is always assumed to be a 30, even if it is the last day of the maturity coupon period".
/// - SIX Swiss Exchange, *Guide to the Calculation of Accrued Interest on SWXess*, version 5.0.1 (January 2025),
///   which calculates accrued interest by it.
///
/// Unlike 30E/360 (ISDA) ([Thirty360EISDADayCount]), the end of February becomes the 30th at the maturity date too.
/// The year fraction is the number of days divided by 360, and the reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_E3_360].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360E3DayCount extends AbstractDayCount {

    /// Creates a 30E3/360 day count. [DayCounts#THIRTY_E3_360] is the shared instance.
    public Thirty360E3DayCount() {
        super("30E3/360");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        final int day1 = isLastDayOfFebruary(firstDate)
            ? THIRTY_360_DAYS_IN_MONTH : Math.min(firstDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        final int day2 = isLastDayOfFebruary(secondDate)
            ? THIRTY_360_DAYS_IN_MONTH : Math.min(secondDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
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

    private static boolean isLastDayOfFebruary(final LocalDate date) {
        return date.getMonth() == Month.FEBRUARY && isLastDayOfMonth(date);
    }
}
