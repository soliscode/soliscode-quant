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

/// The Actual/Actual (ICMA) day count, by which bonds accrue: US Treasury notes and bonds, and most bonds outside
/// the US. Each regular coupon period has the same year fraction, 1/F for F coupons a year, and a part of a period
/// is that share of it by actual days.
///
/// Sources:
/// - ICMA Rule Book, Rule 251.1: "Accrued interest on a contract shall be calculated as: annual coupon rate x number
///   of days accrued/number of days in year", where for non-US-dollar bonds issued after 1998 the days accrued are
///   "the number of calendar days in the period" and (iii) the number of days in the year is the "actual calendar
///   days in the coupon period multiplied by the number of coupon periods in the year". Rule 251.3(ii): an accrual
///   period that starts before the previous regular coupon date "shall be split into two quasi interest periods for
///   the purpose of the calculation".
/// - ICMA Primary Market Handbook, Appendix A5 (2022), "Version 2 (Long or short coupons)": an Accrual Period longer
///   than one Determination Period is the sum, over the Determination Periods it falls in, of its days in each
///   divided by the product of that period's days and the number of Determination Periods in a year; "the wording
///   can be similarly extended to accommodate longer periods".
/// - 2006 ISDA Definitions, Section 4.16(c), which defines Actual/Actual (ICMA) by ICMA Rule 251.
/// - ISDA, *EMU and Market Conventions: Recent Developments* (25 November 1998), whose "ISMA" examples of regular,
///   short and long first and final periods the tests follow.
/// - US Treasury notes and bonds accrue by this rule: 31 CFR Part 356, Appendix B, Section I.D.2, "the number of
///   days in the full half-year period and the stated interest rate will determine the daily interest decimal".
///
/// ## The reference period
///
/// [#yearFraction(LocalDate, LocalDate, LocalDate, LocalDate)] takes the regular coupon period (the reference
/// period) that the accrual period is measured against. Its length in whole months, rounded to the nearest, gives
/// the coupon frequency, F = 12 / months. Where the accrual period runs past the reference period, as a long stub
/// does, the regular periods continue from it by the same number of months, forward and backward, on the roll day:
/// the later day of the month of the reference period's two ends, so that an end clipped to the end of February
/// (30 August to 28 February) rolls on the 30th, or the last day of the month if both ends are month ends, as in the
/// ISDA 1998 memo's quarterly long final period (30 November to 29 February, continued to 31 May). A month shorter
/// than the roll day ends on its last day. The year fraction is
/// the sum, over each of those periods that the accrual period overlaps, of the days of the overlap divided by
/// (the days of that period &times; F).
///
/// [#yearFraction(LocalDate, LocalDate)] has no reference period, so it measures against annual periods starting
/// on the first date: a whole year is 1, and the part of a year left over is its share of the next year by actual
/// days.
///
/// Instances have no state; use [DayCounts#ACTUAL_ACTUAL_ICMA].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class ActualActualICMADayCount extends AbstractDayCount {

    /// Creates an Actual/Actual (ICMA) day count. [DayCounts#ACTUAL_ACTUAL_ICMA] is the shared instance.
    public ActualActualICMADayCount() {
        super("Actual/Actual (ICMA)");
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
        return yearFraction(firstDate, secondDate, firstDate, firstDate.plusYears(1));
    }

    /// {@inheritDoc}
    ///
    /// The reference period gives the coupon frequency and the regular periods that an irregular accrual period is
    /// measured against, as the class description says.
    ///
    /// @throws IllegalArgumentException if the reference period does not end after it starts, or is shorter than
    ///      half a month, so that it gives no coupon frequency
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return RegularPeriods.yearFraction(firstDate, secondDate, refPeriodStart, refPeriodEnd,
            (from, to, start, end, periodsPerYear) -> actualDays(from, to) / (actualDays(start, end) * periodsPerYear));
    }
}
