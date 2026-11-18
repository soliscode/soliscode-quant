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
package com.soliscode.quant.time.calendar;

import java.io.Serial;

/// A calendar was asked about a date in a year it does not cover ([Calendar#getCoveredYears()]): it does not know
/// that year's holidays, so it refuses to answer rather than answer without them.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class YearNotCoveredException extends IllegalArgumentException {

    @Serial
    private static final long serialVersionUID = 1L;

    /// The name of the calendar asked.
    private final String calendarName;

    /// The year asked about.
    private final int year;

    /// The years the calendar covers.
    private final YearRange coveredYears;

    /// Creates the exception for a calendar, the year asked about and the years the calendar covers.
    ///
    /// @param calendarNameArg the calendar's name
    /// @param yearArg the year asked about
    /// @param coveredYearsArg the years the calendar covers
    public YearNotCoveredException(final String calendarNameArg, final int yearArg,
            final YearRange coveredYearsArg) {
        super(calendarNameArg + " covers " + coveredYearsArg + ", not " + yearArg);
        this.calendarName = calendarNameArg;
        this.year = yearArg;
        this.coveredYears = coveredYearsArg;
    }

    /// Gets the name of the calendar.
    ///
    /// @return the calendar's name
    public String getCalendarName() {
        return calendarName;
    }

    /// Gets the year asked about.
    ///
    /// @return the year
    public int getYear() {
        return year;
    }

    /// Gets the years the calendar covers.
    ///
    /// @return the years covered
    public YearRange getCoveredYears() {
        return coveredYears;
    }
}
