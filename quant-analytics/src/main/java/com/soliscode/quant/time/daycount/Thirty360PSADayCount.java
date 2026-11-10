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

/// The 30/360 day count of the Public Securities Association (PSA), used for US agency mortgage-backed securities.
///
/// Source: The Bond Market Association, *Uniform Practices/Standard Formulas*, chapter SF, *Standard Formulas for
/// the Analysis of Mortgage-Backed Securities and Other Related Securities*, section E.1 "Calendar Basis", page SF-44
/// (1 February 1999; the PSA's formulas, now published by SIFMA):
/// - "If M1 is 2 and D1 is 28 in a nonleap year (or 29 in a leap year), then change D1 to 30."
/// - "If D1 is 31, change D1 to 30."
/// - "If at this point D1 is 30 and D2 is 31, change D2 to 30."
/// - "Then, the number of days is N = max {360 * (Y2 - Y1) + 30 *(M2 - M1) +(D2 - D1),0}".
///
/// Unlike 30/360 under ISDA 2006 Section 4.16(f) ([Thirty360ISDADayCount]), the end of February counts as the 30th
/// for D1. Unlike the SIA's 30/360 (SSCM), D2 at the end of February is never changed. The year fraction is the
/// number of days divided by 360, and the reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_360_PSA].
///
/// @author evanbergstrom
/// @since 1.0.0
public final class Thirty360PSADayCount extends AbstractDayCount {

    /// Creates a PSA 30/360 day count. [DayCounts#THIRTY_360_PSA] is the shared instance.
    public Thirty360PSADayCount() {
        super("30/360 PSA");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        int day1 = firstDate.getDayOfMonth();
        int day2 = secondDate.getDayOfMonth();
        if (day1 == 31 || (firstDate.getMonth() == Month.FEBRUARY && isLastDayOfMonth(firstDate))) {
            day1 = THIRTY_360_DAYS_IN_MONTH;
        }
        if (day2 == 31 && day1 == THIRTY_360_DAYS_IN_MONTH) {
            day2 = THIRTY_360_DAYS_IN_MONTH;
        }
        return Math.max(thirty360Days(firstDate, day1, secondDate, day2), 0);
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
