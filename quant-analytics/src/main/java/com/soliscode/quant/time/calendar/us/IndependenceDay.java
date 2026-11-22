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

import static com.soliscode.quant.time.Dates.isWeekDay;

/**
 * Independence Day is a federal holiday in the United States commemorating the Declaration of Independence,
 * which was ratified on July 4, 1776. If the holiday falls on a weekend, it is observed on the nearest business
 * day.
 * <p>Source: the Act of June 28, 1870 (16 Stat. 168); now 5 U.S.C. &sect; 6103(a).</p>
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class IndependenceDay implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1870;

    /** Day of the month for Independence Day holiday. */
    private static final int DAY_OF_MONTH = 4;

    /**
     * Creates an instance of the IndependenceDay day holiday.
     */
    public IndependenceDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Independence Day".
     */
    @Override
    public String getName() {
        return "Independence Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the 4th of July and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.JULY && date.getDayOfMonth() == DAY_OF_MONTH;
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 4th of July if it falls on a weekday. It will
     * be the 3rd of July if the 4th falls on a Saturday, and the 5th of July if the 4th falls on
     * a Sunday.
     */
    @Override
    public boolean isObserved(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.JULY
        && ((date.getDayOfMonth() == DAY_OF_MONTH && isWeekDay(date))
            || (date.getDayOfMonth() == (DAY_OF_MONTH - 1) && date.getDayOfWeek() == DayOfWeek.FRIDAY)
            || (date.getDayOfMonth() == (DAY_OF_MONTH + 1) && date.getDayOfWeek() == DayOfWeek.MONDAY));
    }

    /**
     * {@inheritDoc}
     * This method will return the 4th of July for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return LocalDate.of(year, Month.JULY, DAY_OF_MONTH);
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 4th of July for the argument year if it falls on a weekday.
     * It will be the 3rd of July if the 4th falls on a Saturday, and the 5th of July if the 4th falls on a Sunday.
     */
    @Override
    public LocalDate observedDateForYear(final int year) {
        LocalDate date = dateForYear(year);
        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.minusDays(1);
            case SUNDAY -> date.plusDays(1);
            default -> date;
        };
    }

    /**
     * {@inheritDoc}
     * This rule exists from 1870.
     */
    @Override
    public boolean existsInYear(final int year) {
        return year >= START_YEAR;
    }

    /**
     * The holiday is a rule with no state, so every instance is equal.
     * @param obj the object to compare
     * @return {@code true} if {@code obj} is a {@code IndependenceDay}
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof IndependenceDay;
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
