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

/// The Actual/365A day count (Actual/365 Actual): the actual number of days in the period divided by 366 if a
/// 29 February falls in it, and by 365 if not.
///
/// Source: OpenGamma, *Interest Rate Instruments and Market Conventions Guide*, edition 2.0 (2013), chapter 3,
/// section 10: the denominator is "366 if 29 February is between d1 (exclusive) and d2 (inclusive) and 365
/// otherwise". OpenGamma Strata's `DayCounts.ACT_365_ACTUAL` counts the same. No ISDA or ICMA text defines it. Unlike
/// Actual/365L ([Actual365LDayCount]), which looks at the coupon date, it looks at the period itself.
///
/// The reference period plays no part.
///
/// Instances have no state; use [DayCounts#ACTUAL_365_A].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual365ADayCount extends AbstractDayCount {

    /// Creates an Actual/365A day count. [DayCounts#ACTUAL_365_A] is the shared instance.
    public Actual365ADayCount() {
        super("Actual/365A");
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
        return actualDays(firstDate, secondDate) / (leapDays(firstDate, secondDate) > 0 ? 366.0 : 365.0);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
