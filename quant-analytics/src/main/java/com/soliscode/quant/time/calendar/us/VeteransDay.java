package com.soliscode.quant.time.calendar.us;

import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

/**
 * Veterans Day is a federal holiday in the United States observed annually on November 11, for honoring military
 * veterans of the United States Armed Forces. Veteran's day became an official federal U.S. holiday in 1938.
 *
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Veterans_Day">Wikipedia: Veterans Day</a>
 * @since 1.0.0
 */
public final class VeteransDay implements Holiday {

    /** The day of the month the holiday occurs on. */
    private static final int DAY_OF_MONTH = 11;

    /** The year that the holiday started being observed. */
    private static final int START_YEAR = 1938;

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
     * This method will return {@code true} for the 11th of November and {@code false} for all other dates.
     * It will return false for any date before 1938.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return date.getMonth() == Month.NOVEMBER
            && date.getDayOfMonth() == DAY_OF_MONTH
            && date.getYear() >= START_YEAR;
    }

    /**
     * {@inheritDoc}
     * This method will return the 11th of November for any year starting with 1938. For years before 1938
     * it will throw an {@link IllegalArgumentException}.
     * @param year The year to find the date of the holiday for.
     * @throws IllegalArgumentException If the holiday was not observed in the year requested.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (year < START_YEAR) {
            throw new IllegalArgumentException("Veteran's Day was not observed in " + year);
        }
        LocalDate date = LocalDate.of(year, Month.NOVEMBER, DAY_OF_MONTH);
        return date;
    }
}
