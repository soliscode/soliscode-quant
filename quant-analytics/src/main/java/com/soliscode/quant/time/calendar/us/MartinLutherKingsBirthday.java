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
 * Honors Dr. Martin Luther King Jr. The holiday is observed on the third Monday of January.
 *
 * <p>Source: Pub. L. 98-144 (97 Stat. 917, 1983), which made the third Monday in January a holiday from January 1,
 * 1986; now 5 U.S.C. &sect; 6103(a).</p>
 *
 * <p>The class is not final: a subclass may change the rule. Equality is by class, so a subclass is not equal
 * to this holiday, and a calendar that holds it is not equal to one that holds the statute's.</p>
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MartinLutherKingsBirthday implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1986;

    /** Week of the month that the holiday occurs in. */
    private static final int WEEK_OF_MONTH = 3;

    /**
     * Creates a new {@code MartinLutherKingsBirthday}.
     */
    public MartinLutherKingsBirthday() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Martin Luther King's Birthday".
     */
    @Override
    public String getName() {
        return "Martin Luther King's Birthday";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the third Monday of January and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.JANUARY
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * This method will return the third Monday of January for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        return dayOfWeekInMonth(year, Month.JANUARY, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * This rule exists from 1986.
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
