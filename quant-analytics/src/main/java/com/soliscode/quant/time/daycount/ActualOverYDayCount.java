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
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/// Actual days over y, the days in the year following an issue date (F-006 design section 3.6): the year length of
/// the Treasury bill investment rate.
///
/// Source: 31 CFR Part 356, Appendix B, Section VI.D.1 and VI.D.2: "y = number of days in year following the issue
/// date; normally 365, but if the period from the issue date to the same date 1 year ahead contains February 29, then
/// y is 366. (e.g., 2020 is a leap year. Suppose the issue date for a 26-week bill is February 28, 2019. The date 1
/// year ahead is February 28, 2020. That 1-year period from the issue date of the bill does not contain
/// 'February 29,' therefore y = 365. Now suppose the issue date of a 26-week bill is March 1, 2019. The date 1 year
/// ahead is March 1, 2020. That 1-year period from the issue date of the bill contains 'February 29,' therefore
/// y = 366.)"
///
/// y is the actual days from the issue date to the same date a year ahead, which is 366 exactly when that year holds
/// a 29 February after the issue date. *Reading* (the rule does not say): for an issue date of 29 February, the date
/// a year ahead is 28 February and the issue date itself is not counted as in the year following it, so y = 365.
///
/// Instances are immutable.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class ActualOverYDayCount extends AbstractDayCount {

    private final LocalDate issueDate;
    private final int daysInYear;

    /// Creates the day count for a security issued on a date.
    ///
    /// @param issueDateArg the issue date
    /// @throws NullPointerException if `issueDateArg` is `null`
    public ActualOverYDayCount(final LocalDate issueDateArg) {
        super("Actual/y (y = " + yearLength(issueDateArg) + ")");
        this.issueDate = issueDateArg;
        this.daysInYear = yearLength(issueDateArg);
    }

    /// The days in the year following an issue date: 366 if that year holds a 29 February, else 365.
    ///
    /// @param issueDate the issue date
    /// @return y
    /// @throws NullPointerException if `issueDate` is `null`
    public static int yearLength(final LocalDate issueDate) {
        Objects.requireNonNull(issueDate, "issueDate");
        return Math.toIntExact(ChronoUnit.DAYS.between(issueDate, issueDate.plusYears(1)));
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    /// The actual days over y.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @return the year fraction, negative if the second date is earlier
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate) / (double) daysInYear;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }

    /// The issue date y is fixed from.
    ///
    /// @return the issue date
    public LocalDate getIssueDate() {
        return issueDate;
    }

    /// y, the days in the year following the issue date.
    ///
    /// @return 365 or 366
    public int getDaysInYear() {
        return daysInYear;
    }

    /// Two of these day counts are equal when they have the same y: they then count every period alike.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is an actual-over-y day count with the same y
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof ActualOverYDayCount other && daysInYear == other.daysInYear;
    }

    /// The hash code of y.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return Integer.hashCode(daysInYear);
    }
}
