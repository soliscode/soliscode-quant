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
 * Thanksgiving is a federal holiday in the United States celebrated on the fourth Thursday of November.
 * <p>Source: the joint resolution of December 26, 1941 (Pub. L. 77-379, 55 Stat. 862), which fixed it on the
 * fourth Thursday in November from 1942; now 5 U.S.C. &sect; 6103(a).</p>
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Thanksgiving_(United_States)">Wikipedia: Thanksgiving (United States)</a>
 * @since 1.0.0
 */
public final class ThanksgivingDay implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1942;

    /** The week of the month that the holiday occurs in. */
    private static final int WEEK_OF_MONTH = 4;

    /**
     * Creates a new {@code ThanksgivingDay}.
     */
    public ThanksgivingDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Thanksgiving Day".
     */
    @Override
    public String getName() {
        return "Thanksgiving Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the fourth Thursday of November and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.NOVEMBER
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.THURSDAY);
    }

    /**
     * {@inheritDoc}
     * This method will return the fourth Thursday of November for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return dayOfWeekInMonth(year, Month.NOVEMBER, WEEK_OF_MONTH, DayOfWeek.THURSDAY);
    }

    /**
     * {@inheritDoc}
     * This rule exists from 1942.
     */
    @Override
    public boolean existsInYear(final int year) {
        return year >= START_YEAR;
    }

    /**
     * The holiday is a rule with no state, so every instance is equal.
     * @param obj the object to compare
     * @return {@code true} if {@code obj} is a {@code ThanksgivingDay}
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof ThanksgivingDay;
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
