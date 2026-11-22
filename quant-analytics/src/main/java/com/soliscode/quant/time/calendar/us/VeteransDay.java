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

/**
 * Veterans Day is a federal holiday in the United States observed annually on November 11, for honoring military
 * veterans of the United States Armed Forces. Veteran's day became an official federal U.S. holiday in 1938.
 *
 * <p>Source: the Act of May 13, 1938 (52 Stat. 351), which made November 11 a holiday as Armistice Day; Pub. L.
 * 90-363 moved it to the fourth Monday in October for 1971 to 1977, and Pub. L. 94-97 (89 Stat. 479, 1975)
 * returned it to November 11 from 1978; now 5 U.S.C. &sect; 6103(a). So the holiday is November 11 from 1938 to
 * 1970 and from 1978, and the fourth Monday in October from 1971 to 1977.</p>
 *
 * <p>Observed date: the federal rule. A holiday on a Saturday is observed on the Friday before (5 U.S.C. &sect;
 * 6103(b)(1)), and one on a Sunday on the Monday after (Executive Order 11582, section 3(a)); OPM's federal holiday
 * schedules give Friday, November 10 for 2023 and 2028. The rule is applied in every year from 1938, as the other
 * holidays of {@link USHolidays} apply theirs, although the statute and the order it cites are later than 1938.
 * Markets that keep another weekend rule wrap this holiday: the SIFMA and Federal Reserve calendars close no weekday
 * for a Saturday Veterans Day, and the Monday after a Sunday one
 * ({@link com.soliscode.quant.time.calendar.Holidays#observedSundayToMonday(Holiday)}).</p>
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Veterans_Day">Wikipedia: Veterans Day</a>
 * @since 1.0.0
 */
public final class VeteransDay implements Holiday {

    /** The first year of this rule, by the statute the class description cites. */
    private static final int START_YEAR = 1938;

    /** The first year of the fourth Monday in October, Pub. L. 90-363. */
    private static final int FOURTH_MONDAY_START = 1971;

    /** The first year November 11 returned, Pub. L. 94-97. */
    private static final int RETURN_YEAR = 1978;

    /** The day of the month the holiday occurs on. */
    private static final int DAY_OF_MONTH = 11;

    /** The week of October the holiday fell in from 1971 to 1977. */
    private static final int OCTOBER_WEEK = 4;

    /**
     * Creates a new {@code VeteransDay}.
     */
    public VeteransDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Veteran's Day".
     */
    @Override
    public String getName() {
        return "Veteran's Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the holiday's date in its year (the 11th of November, or the fourth
     * Monday in October from 1971 to 1977) and {@code false} for all other dates, and for any date before 1938.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear()) && date.equals(dateForYear(date.getYear()));
    }

    /**
     * {@inheritDoc}
     * This method will return the 11th of November for any year starting with 1938, except the fourth Monday in
     * October from 1971 to 1977. For years before 1938 it will throw an {@link IllegalArgumentException}.
     * @param year The year to find the date of the holiday for.
     * @throws IllegalArgumentException If the holiday was not observed in the year requested.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (!existsInYear(year)) {
            throw new IllegalArgumentException(getName() + " is not a holiday in " + year);
        }
        if (year >= FOURTH_MONDAY_START && year < RETURN_YEAR) {
            return dayOfWeekInMonth(year, Month.OCTOBER, OCTOBER_WEEK, DayOfWeek.MONDAY);
        }
        return LocalDate.of(year, Month.NOVEMBER, DAY_OF_MONTH);
    }

    /**
     * {@inheritDoc}
     * The observed date is the holiday's date in its year if that is a weekday, the Friday before if it is a Saturday
     * and the Monday after if it is a Sunday. Dates before 1938 are never observed.
     */
    @Override
    public boolean isObserved(final LocalDate date) {
        return existsInYear(date.getYear()) && date.equals(observedDateForYear(date.getYear()));
    }

    /**
     * {@inheritDoc}
     * The observed date is the holiday's date ({@link #dateForYear(int)}) if that is a weekday, the Friday before if
     * it is a Saturday and the Monday after if it is a Sunday. For years before 1938 it throws an
     * {@link IllegalArgumentException}.
     * @param year The year to find the observed date of the holiday for.
     * @throws IllegalArgumentException If the holiday was not observed in the year requested.
     */
    @Override
    public LocalDate observedDateForYear(final int year) {
        final LocalDate date = dateForYear(year);
        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.minusDays(1);
            case SUNDAY -> date.plusDays(1);
            default -> date;
        };
    }

    /**
     * {@inheritDoc}
     * This rule exists from 1938.
     */
    @Override
    public boolean existsInYear(final int year) {
        return year >= START_YEAR;
    }

    /**
     * The holiday is a rule with no state, so every instance is equal.
     * @param obj the object to compare
     * @return {@code true} if {@code obj} is a {@code VeteransDay}
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof VeteransDay;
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
