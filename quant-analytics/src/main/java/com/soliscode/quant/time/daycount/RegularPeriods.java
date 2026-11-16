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
import java.util.Objects;

import static com.soliscode.quant.time.Dates.isLastDayOfMonth;

/// The regular coupon periods that a reference period gives, and the year fraction of an accrual period summed over
/// them, as Actual/Actual (ICMA) measures it ([ActualActualICMADayCount], "The reference period"). The day counts
/// that measure an accrual period against its coupon periods share it, each with its own fraction of one period.
///
/// The reference period's length in whole months, rounded to the nearest, gives the coupon frequency,
/// F = 12 / months. The regular periods continue from it by the same number of months, forward and backward, on the
/// roll day: the later day of the month of the reference period's two ends, or the last day of the month if both
/// ends are month ends. A month shorter than the roll day ends on its last day.
final class RegularPeriods {

    private static final int MONTHS_IN_YEAR = 12;

    /// A roll day past every month's end, so that the regular periods end on the last day of each month.
    private static final int END_OF_MONTH = 31;

    private RegularPeriods() {
    }

    /// The fraction of a year that the part of one regular period from `from` to `to` counts for.
    @FunctionalInterface
    interface PeriodFraction {

        /// The year fraction of the part of a regular period that an accrual period overlaps.
        ///
        /// @param from the start of the overlap
        /// @param to the end of the overlap, not before `from`
        /// @param start the start of the regular period
        /// @param end the end of the regular period
        /// @param periodsPerYear F, the regular periods in a year
        /// @return the year fraction
        double of(LocalDate from, LocalDate to, LocalDate start, LocalDate end, double periodsPerYear);
    }

    /// The year fraction from `firstDate` to `secondDate`: the sum, over each regular period the accrual period
    /// overlaps, of `fraction` of the overlap. Negative if `firstDate` is after `secondDate`.
    ///
    /// @param firstDate the start of the accrual period
    /// @param secondDate the end of the accrual period
    /// @param refPeriodStart the start of the reference period
    /// @param refPeriodEnd the end of the reference period
    /// @param fraction the year fraction of the part of one regular period
    /// @return the year fraction
    /// @throws IllegalArgumentException if the reference period does not end after it starts, or is shorter than
    ///      half a month, so that it gives no coupon frequency
    static double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd, final PeriodFraction fraction) {
        Objects.requireNonNull(firstDate, "firstDate");
        Objects.requireNonNull(secondDate, "secondDate");
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate, refPeriodStart, refPeriodEnd, fraction);
        }
        final int months = months(refPeriodStart, refPeriodEnd);
        final double periodsPerYear = MONTHS_IN_YEAR / (double) months;
        final int rollDay = isLastDayOfMonth(refPeriodStart) && isLastDayOfMonth(refPeriodEnd)
            ? END_OF_MONTH : Math.max(refPeriodStart.getDayOfMonth(), refPeriodEnd.getDayOfMonth());

        // Regular period k runs from start(k) to start(k + 1); period 0 is the reference period.
        int k = 0;
        while (firstDate.isBefore(periodStart(k, months, refPeriodStart, refPeriodEnd, rollDay))) {
            k--;
        }
        while (!firstDate.isBefore(periodStart(k + 1, months, refPeriodStart, refPeriodEnd, rollDay))) {
            k++;
        }
        double sum = 0.0;
        LocalDate start = periodStart(k, months, refPeriodStart, refPeriodEnd, rollDay);
        while (start.isBefore(secondDate)) {
            final LocalDate end = periodStart(k + 1, months, refPeriodStart, refPeriodEnd, rollDay);
            final LocalDate from = firstDate.isAfter(start) ? firstDate : start;
            final LocalDate to = secondDate.isBefore(end) ? secondDate : end;
            sum += fraction.of(from, to, start, end, periodsPerYear);
            start = end;
            k++;
        }
        return sum;
    }

    /// The length of the reference period in whole months, rounded to the nearest month.
    ///
    /// @param refPeriodStart the start of the reference period
    /// @param refPeriodEnd the end of the reference period
    /// @return the number of months, at least 1
    /// @throws IllegalArgumentException if the reference period does not end after it starts, or is shorter than
    ///      half a month
    static int months(final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
        Objects.requireNonNull(refPeriodStart, "refPeriodStart");
        Objects.requireNonNull(refPeriodEnd, "refPeriodEnd");
        if (!refPeriodEnd.isAfter(refPeriodStart)) {
            throw new IllegalArgumentException("refPeriodEnd " + refPeriodEnd + " must be after refPeriodStart "
                + refPeriodStart);
        }
        final long months = AbstractDayCount.roundedMonths(refPeriodStart, refPeriodEnd);
        if (months < 1) {
            throw new IllegalArgumentException("the reference period " + refPeriodStart + " to " + refPeriodEnd
                + " is shorter than half a month, so it gives no coupon frequency; a coupon period that short needs"
                + " a coupon day count that needs no coupon frequency, such as Actual/Actual (ISDA)");
        }
        return Math.toIntExact(months);
    }

    /// The start of regular period `k`: the reference period's start for `k = 0` and its end for `k = 1`; the others
    /// are whole periods of `months` from the start, on the roll day, or the month's last day where the month is
    /// shorter. So a coupon date clipped to the end of February does not carry the clipped day on.
    private static LocalDate periodStart(final int k, final int months, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd, final int rollDay) {
        if (k == 0) {
            return refPeriodStart;
        }
        if (k == 1) {
            return refPeriodEnd;
        }
        final LocalDate date = refPeriodStart.plusMonths((long) k * months);
        return date.withDayOfMonth(Math.min(rollDay, date.lengthOfMonth()));
    }
}
