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

/// The 30/360 US day count (30U/360, the SIA's 30/360), for US corporate, agency and municipal bonds whose coupons
/// fall at the end of the month.
///
/// Sources:
/// - Securities Industry Association, *Standard Securities Calculation Methods*, Vol. 1, 3rd ed. (Mayle, 1993), as
///   ISO 15022 gives it for the day count code A001, "30/360 (30U/360 Bond Basis)", quoted by ISDA in its response
///   to the LEI ROC (September 2022): "(1) If the investment is End-Of-Month and Date1 is the last day of February
///   and Date2 is the last day of February, then change Date2 to 30; (2) If the investment is End-Of-Month and Date1
///   is the last day of February, then change Date1 to 30; (3) If Date2 is 31 and Date1 is 30 or 31, then change
///   Date2 to 30; (4) If Date1 is 31, then change Date1 to 30."
/// - QuantLib, `Thirty360::USA` (`ql/time/daycounters/thirty360.cpp`), which applies the four rules in that order.
///
/// This day count applies all four rules, as QuantLib does: it is the count of an end-of-month investment. For an
/// investment that is not end-of-month, rules (1) and (2) do not apply, and rules (3) and (4) alone are 30/360
/// (ISDA) ([Thirty360ISDADayCount]). Unlike the PSA's 30/360 ([Thirty360PSADayCount]), D2 at the end of February
/// becomes 30 when D1 is the end of February too. The year fraction is the number of days divided by 360, and the
/// reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_360_US].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360USDayCount extends AbstractDayCount {

    /// Creates a 30/360 US day count. [DayCounts#THIRTY_360_US] is the shared instance.
    public Thirty360USDayCount() {
        super("30/360 US");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        int day1 = firstDate.getDayOfMonth();
        int day2 = secondDate.getDayOfMonth();
        if (isLastDayOfFebruary(firstDate)) {
            if (isLastDayOfFebruary(secondDate)) {
                day2 = THIRTY_360_DAYS_IN_MONTH;
            }
            day1 = THIRTY_360_DAYS_IN_MONTH;
        }
        if (day2 == 31 && day1 >= THIRTY_360_DAYS_IN_MONTH) {
            day2 = THIRTY_360_DAYS_IN_MONTH;
        }
        day1 = Math.min(day1, THIRTY_360_DAYS_IN_MONTH);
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
