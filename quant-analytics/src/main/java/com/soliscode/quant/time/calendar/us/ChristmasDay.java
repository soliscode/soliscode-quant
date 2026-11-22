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
 * Christmas is an annual festival observed on December 25th. It commemorates the birth of Jesus Christ
 * as a religious and cultural celebration. Christmas was first observed as a U.S. federal holiday in
 * 1870.
 *
 * <p>Source: the Act of June 28, 1870 (16 Stat. 168); now 5 U.S.C. &sect; 6103(a).</p>
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Christmas">Wikipedia: Christmas Day</a>
 * @since 1.0.0
 */
public final class ChristmasDay implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1870;

    /** The day of the month that the holiday occurs on. */
    private static final int DAY_OF_MONTH = 25;

    /**
     * Creates an instance of the Christmas day holiday.
     */
    public ChristmasDay() {
    }

    @Override
    public String getName() {
        return "Christmas Day";
    }

    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.DECEMBER && date.getDayOfMonth() == DAY_OF_MONTH;
    }

    @Override
    public boolean isObserved(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.DECEMBER
            && ((date.getDayOfMonth() == DAY_OF_MONTH && isWeekDay(date))
                || (date.getDayOfMonth() == (DAY_OF_MONTH + 1) && date.getDayOfWeek() == DayOfWeek.MONDAY)
                || (date.getDayOfMonth() == (DAY_OF_MONTH - 1) && date.getDayOfWeek() == DayOfWeek.FRIDAY));
    }

    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return LocalDate.of(year, Month.DECEMBER, DAY_OF_MONTH);
    }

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
     * @return {@code true} if {@code obj} is a {@code ChristmasDay}
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof ChristmasDay;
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
