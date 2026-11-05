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

/// The Actual/Actual (ISDA) day count: the days of the period that fall in a leap year divided by 366, plus the days
/// that fall in other years divided by 365.
///
/// Source: 2006 ISDA Definitions, Section 4.16(b): "if 'Actual/Actual', 'Actual/Actual (ISDA)', 'Act/Act' or
/// 'Act/Act (ISDA)' is specified, the actual number of days in the Calculation Period or Compounding Period in
/// respect of which payment is being made divided by 365 (or, if any portion of that Calculation Period or
/// Compounding Period falls in a leap year, the sum of (A) the actual number of days in that portion of the
/// Calculation Period or Compounding Period falling in a leap year divided by 366 and (B) the actual number of days
/// in that portion of the Calculation Period or Compounding Period falling in a non-leap year divided by 365)".
/// The reference period plays no part. Bonds accrue by Actual/Actual (ICMA) instead ([ActualActualICMADayCount]).
///
/// Instances have no state; use [DayCounts#ACTUAL_ACTUAL_ISDA].
///
/// @author evanbergstrom
/// @since 1.0.0
public final class ActualActualISDADayCount extends AbstractDayCount {

    /// Creates an Actual/Actual (ISDA) day count. [DayCounts#ACTUAL_ACTUAL_ISDA] is the shared instance.
    public ActualActualISDADayCount() {
        super("Actual/Actual (ISDA)");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate);
        }
        final int firstYear = firstDate.getYear();
        final int secondYear = secondDate.getYear();
        if (firstYear == secondYear) {
            return actualDays(firstDate, secondDate) / (double) firstDate.lengthOfYear();
        }
        final LocalDate endOfFirstYear = LocalDate.of(firstYear + 1, 1, 1);
        final LocalDate startOfLastYear = LocalDate.of(secondYear, 1, 1);
        return (secondYear - firstYear - 1)
            + actualDays(firstDate, endOfFirstYear) / (double) firstDate.lengthOfYear()
            + actualDays(startOfLastYear, secondDate) / (double) secondDate.lengthOfYear();
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
