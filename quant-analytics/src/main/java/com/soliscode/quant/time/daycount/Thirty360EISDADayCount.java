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
import java.time.Month;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import static com.soliscode.quant.time.Dates.isLastDayOfMonth;

/// The 30E/360 (ISDA) day count, which needs the Termination Date of the trade.
///
/// Source: 2006 ISDA Definitions, Section 4.16(h): "if '30E/360 (ISDA)' is specified, the number of days in the
/// Calculation Period or Compounding Period in respect of which payment is being made divided by 360, calculated on
/// a formula basis as follows: Day Count Fraction = \[360 &times; (Y2 &minus; Y1)\] + \[30 &times; (M2 &minus; M1)\] +
/// (D2 &minus; D1), divided by 360", where:
/// - "D1 is the first calendar day, expressed as a number, of the Calculation Period or Compounding Period, unless
///   (i) that day is the last day of February or (ii) such number would be 31, in which case D1 will be 30; and"
/// - "D2 is the calendar day, expressed as a number, immediately following the last day included in the Calculation
///   Period or Compounding Period, unless (i) that day is the last day of February but not the Termination Date or
///   (ii) such number would be 31, in which case D2 will be 30."
///
/// An instance holds the Termination Date, or none. [DayCounts#THIRTY_E_360_ISDA] has none, so it treats every last
/// day of February as the 30th; [#withTerminationDate(LocalDate)] gives the day count for a trade. The reference
/// period plays no part.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Thirty360EISDADayCount extends AbstractDayCount {

    private final @Nullable LocalDate terminationDate;

    /// Creates a 30E/360 (ISDA) day count with no Termination Date. [DayCounts#THIRTY_E_360_ISDA] is the shared
    /// instance.
    public Thirty360EISDADayCount() {
        this(null);
    }

    private Thirty360EISDADayCount(final @Nullable LocalDate terminationDateArg) {
        super("30E/360 (ISDA)");
        this.terminationDate = terminationDateArg;
    }

    /// Returns this convention for a trade with the given Termination Date: a period that ends on it, at the end of
    /// February, keeps D2 as the 28th or 29th.
    ///
    /// @param terminationDateArg the Termination Date of the trade
    /// @return the day count for that Termination Date
    public Thirty360EISDADayCount withTerminationDate(final LocalDate terminationDateArg) {
        return new Thirty360EISDADayCount(Objects.requireNonNull(terminationDateArg, "terminationDate"));
    }

    /// Gets the Termination Date this day count was made for.
    ///
    /// @return the Termination Date, or null if there is none
    public @Nullable LocalDate getTerminationDate() {
        return terminationDate;
    }

    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof Thirty360EISDADayCount other && Objects.equals(terminationDate, other.terminationDate);
    }

    @Override
    public int hashCode() {
        return 31 * name().hashCode() + Objects.hashCode(terminationDate);
    }

    @Override
    public String toString() {
        return terminationDate == null ? name() : name() + " [termination " + terminationDate + "]";
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        final int day1 = isLastDayOfMonth(firstDate) ? THIRTY_360_DAYS_IN_MONTH
            : Math.min(firstDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        final boolean keepFebruaryEnd = secondDate.getMonth() == Month.FEBRUARY && secondDate.equals(terminationDate);
        final int day2 = isLastDayOfMonth(secondDate) && !keepFebruaryEnd ? THIRTY_360_DAYS_IN_MONTH
            : Math.min(secondDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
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
