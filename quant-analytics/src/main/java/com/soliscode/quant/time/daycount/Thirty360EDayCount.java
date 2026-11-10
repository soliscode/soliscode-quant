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

/// The 30E/360 day count, also called Eurobond Basis.
///
/// Source: 2006 ISDA Definitions, Section 4.16(g): "if '30E/360' or 'Eurobond Basis' is specified, the number of
/// days in the Calculation Period or Compounding Period in respect of which payment is being made divided by 360,
/// calculated on a formula basis as follows: Day Count Fraction = \[360 &times; (Y2 &minus; Y1)\] +
/// \[30 &times; (M2 &minus; M1)\] + (D2 &minus; D1), divided by 360", where D1 is changed to 30 if it would be 31, and
/// D2 is changed to 30 if it would be 31. ISDA's *30/360 Day Count Conventions* (2008) notes that it is "Based on
/// ICMA (Rule 251) and FBF": the 30-day months of ICMA Rule 251.1 and 251.2. The reference period plays no part.
///
/// Instances have no state; use [DayCounts#THIRTY_E_360].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360EDayCount extends AbstractDayCount {

    /// Creates a 30E/360 day count. [DayCounts#THIRTY_E_360] is the shared instance.
    public Thirty360EDayCount() {
        super("30E/360");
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
