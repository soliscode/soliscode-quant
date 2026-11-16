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

/// The Actual/364 day count: the actual number of days in the period divided by 364.
///
/// Sources:
/// - FIX Trading Community, FIX Latest, `CouponDayCountCodeSet` (tag 1950), value 17, `Act364`: "The actual number
///   of days between Date1 and Date2, divided by 364." No ISDA or ICMA text defines it.
/// - QuantLib, `ql/time/daycounters/actual364.hpp`, which counts the same.
///
/// The reference period plays no part.
///
/// Instances have no state; use [DayCounts#ACTUAL_364].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual364DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 364.0;

    /// Creates an Actual/364 day count. [DayCounts#ACTUAL_364] is the shared instance.
    public Actual364DayCount() {
        super("Actual/364");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate) / DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
