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

/// The NL/365 day count (Actual/365 No Leap): the actual number of days in the period, not counting 29 February,
/// divided by 365.
///
/// Sources:
/// - ISO 15022, the day count code A014 (field `:22F::MICO`): "Method whereby interest is calculated based on the
///   actual number of accrued days in the interest period, excluding any leap day from the count, and a 365-day
///   year."
/// - OpenGamma, *Interest Rate Instruments and Market Conventions Guide*, edition 2.0 (2013), chapter 3, section
///   11: the numerator "is d2 &minus; d1 &minus; 1 if 29 February is between d1 (exclusive) to d2 (inclusive) and
///   d2 &minus; d1 otherwise", over 365. So a 29 February is left out when it falls after the first date and on or
///   before the second, once for each in a period of several years, as QuantLib's `Actual365Fixed::NoLeap`
///   (`ql/time/daycounters/actual365fixed.cpp`) counts it.
/// - The People's Bank of China used it for interbank bonds until its notice 银发〔2007〕200号 (20 June 2007), "1年按
///   365天计算，闰年2月29日不计利息" (a year counts as 365 days, and 29 February in a leap year earns no interest).
///
/// The reference period plays no part.
///
/// Instances have no state; use [DayCounts#NL_365].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class NoLeap365DayCount extends AbstractDayCount {

    private static final double DAYS_IN_YEAR = 365.0;

    /// Creates an NL/365 day count. [DayCounts#NL_365] is the shared instance.
    public NoLeap365DayCount() {
        super("NL/365");
    }

    /// {@inheritDoc}
    ///
    /// The days are the actual days less each 29 February after `firstDate` and on or before `secondDate`.
    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        return actualDays(firstDate, secondDate) - leapDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
