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

/// The Actual/365.25 day count: the actual number of days in the period divided by 365.25, the mean length of a
/// Julian year.
///
/// Source: no standards body defines it (it is not in the ISDA Definitions, ISO 15022 or 20022, or FIX); it is
/// added by the user's decision (#61) as the software that offers it defines it: QuantLib,
/// `ql/time/daycounters/actual36525.hpp` ("Actual/365.25 day count convention, also known as "Act/365.25", or
/// "A/365.25""), and OpenGamma Strata, `DayCounts.ACT_365_25` ("divides the actual number of days by 365.25").
/// QuantLib's option to count the last day as well is not offered.
///
/// The reference period plays no part.
///
/// Instances have no state; use [DayCounts#ACTUAL_365_25].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual36525DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 365.25;

    /// Creates an Actual/365.25 day count. [DayCounts#ACTUAL_365_25] is the shared instance.
    public Actual36525DayCount() {
        super("Actual/365.25");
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
