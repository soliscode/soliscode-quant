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

import org.jspecify.annotations.Nullable;

/// A day count that measures every period from an issue date (F-006 design section 3.3): the time from a to b is the
/// inner day count's time from the issue date to b less its time from the issue date to a,
///
/// `yearFraction(a, b) = inner.yearFraction(issue, b) - inner.yearFraction(issue, a)`,
///
/// and its days likewise. Under a count of days over a fixed year B this is (days(issue, b) &minus; days(issue, a))/B,
/// so the time from settlement to redemption is (DIR &minus; A)/B even under 30/360, whose days do not add across a
/// month end: from 31 January, 15 February is 15 days and 31 March 60, so 15 February to 31 March is 45, where 30/360
/// ISDA counts that period alone as 46.
///
/// Source: MSRB Rule G-33(b)(i)(A), for "a security paying interest solely at redemption",
/// P = \[(RV + (DIR/B &middot; R)) / (1 + ((DIR &minus; A)/B &middot; Y))\] &minus; \[A/B &middot; R\], with "DIR"
/// "the number of days from the issue date to the redemption date" and "A" "the number of accrued days from the
/// beginning of the interest payment period to the settlement date"; for such a security the interest payment period
/// begins on the issue date, so both are counted from it, and the time discounted over is (DIR &minus; A)/B.
///
/// Instances are immutable.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class IssueDateDayCount extends AbstractDayCount {

    private final LocalDate issueDate;
    private final DayCount innerDayCount;

    /// Creates the day count.
    ///
    /// @param issueDateArg     the date every period is measured from
    /// @param innerDayCountArg the day count that measures from it
    /// @throws NullPointerException if an argument is `null`
    public IssueDateDayCount(final LocalDate issueDateArg, final DayCount innerDayCountArg) {
        super(Objects.requireNonNull(innerDayCountArg, "innerDayCount").name() + " from "
            + Objects.requireNonNull(issueDateArg, "issueDate"));
        this.issueDate = issueDateArg;
        this.innerDayCount = innerDayCountArg;
    }

    /// The inner day count's days from the issue date to the second date less those to the first.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @return the days
    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return innerDayCount.daysBetween(issueDate, secondDate) - innerDayCount.daysBetween(issueDate, firstDate);
    }

    /// The inner day count's year fraction from the issue date to the second date less that to the first.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @return the year fraction
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return innerDayCount.yearFraction(issueDate, secondDate) - innerDayCount.yearFraction(issueDate, firstDate);
    }

    /// The year fraction of [#yearFraction(LocalDate, LocalDate)]; the reference period plays no part.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @param refPeriodStart not used
    /// @param refPeriodEnd not used
    /// @return the year fraction
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }

    /// The issue date every period is measured from.
    ///
    /// @return the issue date
    public LocalDate getIssueDate() {
        return issueDate;
    }

    /// The day count that measures from the issue date.
    ///
    /// @return the inner day count
    public DayCount getInnerDayCount() {
        return innerDayCount;
    }

    /// Equal when the issue date and the inner day count are.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is an equal day count
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof IssueDateDayCount other && issueDate.equals(other.issueDate)
            && innerDayCount.equals(other.innerDayCount);
    }

    /// The hash code of the issue date and the inner day count.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return Objects.hash(issueDate, innerDayCount);
    }
}
