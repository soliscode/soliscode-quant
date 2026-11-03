package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.dayOfWeekInMonth;
import static com.soliscode.quant.time.Dates.isDayOfWeekInMonth;

/**
 * Labor Day is a federal holiday in the United States celebrated on the first Monday in September
 * to honor and recognize the American labor movement. Labor day became an official U.S. Federal
 * holiday in 1894.
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/v">Wikipedia: Labor Day</a>
 * @since 1.0.0
 */
public final class LaborDay implements Holiday {

    /** Week of the month that the holiday falls in. */
    public static final int WEEK_OF_MONTH = 1;

    /** The year that the holiday started being observed. */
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
        return date.getMonth() == Month.SEPTEMBER
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY)
            && date.getYear() >= START_YEAR;
    }

    /**
     * {@inheritDoc}
     * This method will return the 1st Monday of September for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (year < START_YEAR) {
            throw new IllegalArgumentException("Labor Day was not observed in " + year);
        }
        return dayOfWeekInMonth(year, Month.SEPTEMBER, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }
}
