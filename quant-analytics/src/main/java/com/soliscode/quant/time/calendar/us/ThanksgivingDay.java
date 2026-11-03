package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.dayOfWeekInMonth;
import static com.soliscode.quant.time.Dates.isDayOfWeekInMonth;

/**
 * Thanksgiving is a federal holiday in the United States celebrated on the fourth Thursday of November.
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Thanksgiving_(United_States)">Wikipedia: Thanksgiving (United States)</a>
 * @since 1.0.0
 */
public final class ThanksgivingDay implements Holiday {

    /** The week of the month that the holiday occurs in. */
    private static final int WEEK_OF_MONTH = 4;

    /** The year that the holiday started being observed. */
    private static final int START_YEAR = 1870;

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
        return date.getMonth() == Month.NOVEMBER
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.THURSDAY)
            && date.getYear() > START_YEAR;
    }

    /**
     * {@inheritDoc}
     * This method will return the fourth Thursday of November for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (year < START_YEAR) {
            throw new IllegalArgumentException("Thanksgiving Day was not observed in " + year);
        }
        return dayOfWeekInMonth(year, Month.NOVEMBER, WEEK_OF_MONTH, DayOfWeek.THURSDAY);
    }
}
