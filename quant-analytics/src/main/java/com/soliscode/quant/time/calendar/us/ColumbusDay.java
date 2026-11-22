/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.dayOfWeekInMonth;
import static com.soliscode.quant.time.Dates.isDayOfWeekInMonth;

/**
 * Columbus Day is a federal holiday in the United States, celebrated on the 2nd Monday in October.
 * It officially celebrates the anniversary of Christopher Columbus's arrival in the Americas. Columbus day
 * became an official U.S. federal holiday in 1971.
 *
 * <p>Source: the Uniform Monday Holiday Act, Pub. L. 90-363 (82 Stat. 250, 1968), which made the second Monday in
 * October a holiday from January 1, 1971; now 5 U.S.C. &sect; 6103(a).</p>
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Columbus_Day">Wikipedia: Columbus Day</a>
 * @since 1.0.0
 */
public final class ColumbusDay implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1971;

    /** Week of the month that the holiday occurs on. */
    private static final int WEEK_OF_MONTH = 2;

    /**
     * Creates an instance of the Columbus day holiday.
     */
    public ColumbusDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Columbus Day".
     */
    @Override
    public String getName() {
        return "Columbus Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the 2nd Monday in October or any year starting
     * with 1971 and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.OCTOBER
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 2nd Monday in October for the argument year if it
     * falls on a weekday. It will be the 3rd of July if the 4th falls on a Saturday, and the 5th of July
     * if the 4th falls on a Sunday. If the year is before 1971, it will throw an {@link IllegalArgumentException}.
     * @param year The year to find the date of the holiday for.
     * @throws IllegalArgumentException If the holiday was not observed in the year requested.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return dayOfWeekInMonth(year, Month.OCTOBER, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * This rule exists from 1971.
     */
    @Override
    public boolean existsInYear(final int year) {
        return year >= START_YEAR;
    }

    /**
     * The holiday is a rule with no state, so every instance is equal.
     * @param obj the object to compare
     * @return {@code true} if {@code obj} is a {@code ColumbusDay}
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof ColumbusDay;
    }

    /**
     * The hash code of the holiday's name, the same for every instance.
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return getName().hashCode();
    }
}
