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
package com.soliscode.quant.calc.convention;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import com.soliscode.quant.time.daycount.DayCounts;

/// How a yield convention counts days: the A, E, DSC, DC and NL of its formulas.
enum DayBasis {

    /// Calendar days, a period's length E being its actual number of days: US Treasury notes and bonds (31 CFR
    /// Part 356, Appendix B, Section II, "r" and "s").
    ACTUAL,

    /// 30/360 of FINRA Rule 11620(b), with E = 360/M: the rule of [DayCounts#THIRTY_360_ISDA], and for an end-of-month
    /// bond that of [DayCounts#THIRTY_360_PSA], which starts a period on the last day of February on the 30th (TBMA
    /// *Standard Formulas* SF E.1). US corporates and agencies.
    THIRTY_360_STREET,

    /// 30/360 of MSRB Rule G-33(e), which is the rule of [DayCounts#THIRTY_360_ISDA]; a period's length E is counted by
    /// it too. US municipals.
    THIRTY_360_MSRB;

    /// The days from `first` to `second`.
    ///
    /// @param first      the start
    /// @param second     the end
    /// @param endOfMonth whether the bond pays on month ends
    /// @return the number of days by this basis
    int days(final LocalDate first, final LocalDate second, final boolean endOfMonth) {
        return switch (this) {
            case ACTUAL -> (int) ChronoUnit.DAYS.between(first, second);
            case THIRTY_360_STREET -> endOfMonth
                    ? DayCounts.THIRTY_360_PSA.daysBetween(first, second)
                    : DayCounts.THIRTY_360_ISDA.daysBetween(first, second);
            case THIRTY_360_MSRB -> DayCounts.THIRTY_360_ISDA.daysBetween(first, second);
        };
    }

    /// The length E (or NL) of the period from `start` to `end`.
    ///
    /// @param start           the period's start
    /// @param end             the period's end
    /// @param endOfMonth      whether the bond pays on month ends
    /// @param paymentsPerYear M, the payments a year
    /// @return the period's length in days by this basis
    double periodLength(final LocalDate start, final LocalDate end, final boolean endOfMonth,
            final int paymentsPerYear) {
        return switch (this) {
            case ACTUAL, THIRTY_360_MSRB -> days(start, end, endOfMonth);
            case THIRTY_360_STREET -> 360.0 / paymentsPerYear;
        };
    }
}
