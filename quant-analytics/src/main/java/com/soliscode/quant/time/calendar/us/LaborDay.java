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
 * Labor Day is a federal holiday in the United States celebrated on the first Monday in September
 * to honor and recognize the American labor movement. Labor day became an official U.S. Federal
 * holiday in 1894.
 * <p>Source: the Act of June 28, 1894 (28 Stat. 96), which made the first Monday in September a holiday; now 5
 * U.S.C. &sect; 6103(a).</p>
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/v">Wikipedia: Labor Day</a>
 * @since 1.0.0
 */
public final class LaborDay implements Holiday {

    /** Week of the month that the holiday falls in. */
    public static final int WEEK_OF_MONTH = 1;

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1894;

    /**
     * Creates a new {@code LaborDay}.
     */
    public LaborDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Labor Day".
     */
    @Override
    public String getName() {
        return "Labor Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the 1st Monday of September and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.SEPTEMBER
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * This method will return the 1st Monday of September for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return dayOfWeekInMonth(year, Month.SEPTEMBER, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * This rule exists from 1894.
     */
    @Override
    public boolean existsInYear(final int year) {
        return year >= START_YEAR;
    }

    /**
     * The holiday is a rule with no state, so every instance is equal.
     * @param obj the object to compare
     * @return {@code true} if {@code obj} is a {@code LaborDay}
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof LaborDay;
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
