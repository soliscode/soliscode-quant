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

import static com.soliscode.quant.time.Dates.lastDayOfWeekInMonth;

/**
 * Memorial Day is a federal holiday in the United States observed on the last Monday of May. It is a day for honoring
 * and mourning the U.S. military personnel who have died while serving in the United States armed forces. It is
 * observed on the last Monday of May. From 1868 to 1970, it was observed on May 30.
 *
 * <p>Source: the Uniform Monday Holiday Act, Pub. L. 90-363 (82 Stat. 250, 1968), which moved it to the last
 * Monday in May from January 1, 1971; now 5 U.S.C. &sect; 6103(a).</p>
 *
 * <p>The class is not final: a subclass may change the rule. Equality is by class, so a subclass is not equal
 * to this holiday, and a calendar that holds it is not equal to one that holds the statute's.</p>
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MemorialDay implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1971;

    /** The earliest day of the month that the holiday could fall on. */
    private static final int EARLIEST_DAY_OF_MONTH = 25;

    /**
     * Creates a new {@code MemorialDay}.
     */
    public MemorialDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Memorial Day".
     */
    @Override
    public String getName() {
        return "Memorial Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the last Monday of May and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.MAY
            && date.getDayOfMonth() >= EARLIEST_DAY_OF_MONTH
            && date.getDayOfWeek() == DayOfWeek.MONDAY;
    }

    /**
     * {@inheritDoc}
     * This method will return the last Monday of May for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return lastDayOfWeekInMonth(year, Month.MAY, DayOfWeek.MONDAY);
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
     * The holiday is a rule with no state, so every instance of the same class is equal. A subclass is a
     * different rule, so it is not equal to this class or to another subclass.
     * @param obj the object to compare
     * @return {@code true} if {@code obj} is of exactly this object's class
     */
    @Override
    @SuppressWarnings("EqualsGetClass") // a subclass is another rule, so equality is by class (#44)
    public boolean equals(final @Nullable Object obj) {
        return obj != null && getClass() == obj.getClass();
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
