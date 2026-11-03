package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.dayOfWeekInMonth;
import static com.soliscode.quant.time.Dates.isDayOfWeekInMonth;

/**
 * Columbus Day is a federal holiday in the United States, celebrated on the 2nd Monday in October.
 * It officially celebrates the anniversary of Christopher Columbus's arrival in the Americas. Columbus day
 * became an official U.S. federal holiday in 1971.
 *
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Columbus_Day">Wikipedia: Columbus Day</a>
 * @since 1.0.0
 */
public final class ColumbusDay implements Holiday {

    /** Week of the month that the holiday occurs on. */
    private static final int WEEK_OF_MONTH = 2;

    /** The year that the holiday started being observed. */
    private static final int START_YEAR = 1971;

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
        return date.getMonth() == Month.OCTOBER
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY)
            && date.getYear() >= START_YEAR;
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
        if (year < START_YEAR) {
            throw new IllegalArgumentException("Columbus Day was not observed in " + year);
        }
        return dayOfWeekInMonth(year, Month.OCTOBER, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }
}
