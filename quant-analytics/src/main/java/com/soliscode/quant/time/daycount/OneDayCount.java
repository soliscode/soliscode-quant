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

/// The 1/1 day count: a year fraction of 1 for any period.
///
/// Source: 2006 ISDA Definitions, Section 4.16(a): "if "1/1" is specified, 1"; the 2021 ISDA Interest Rate
/// Derivatives Definitions, Section 4.6.1(i), the same. A period that ends before it starts is -1, as every day
/// count here is negative then; a period that starts and ends on the same day is 1, as QuantLib's `OneDayCounter`
/// (`ql/time/daycounters/one.hpp`) counts it. The reference period plays no part.
///
/// The days are the actual days, where QuantLib's day count is 1 or -1, the sign alone: a coupon whose accrual is
/// shared by its days ([CouponPeriodDayCount]) divides by them, and a count of 1 would make every part of a period
/// the whole of it.
///
/// Since every period has the same year fraction, [#addYearFraction(LocalDate, double)] finds the date itself for
/// any year fraction from &minus;1 to 1 (the period from the date to itself is the nearest, with the fewest days),
/// and refuses a larger one, which no date reaches.
///
/// Instances have no state; use [DayCounts#ONE_ONE].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class OneDayCount extends AbstractDayCount {

    /// Creates a 1/1 day count. [DayCounts#ONE_ONE] is the shared instance.
    public OneDayCount() {
        super("1/1");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return firstDate.isAfter(secondDate) ? -1.0 : 1.0;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
