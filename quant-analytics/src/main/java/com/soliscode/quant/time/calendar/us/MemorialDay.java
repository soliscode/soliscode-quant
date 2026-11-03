package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.lastDayOfWeekInMonth;

/**
 * Memorial Day is a federal holiday in the United States observed on the last Monday of May. It is a day for honoring
 * and mourning the U.S. military personnel who have died while serving in the United States armed forces. It is
 * observed on the last Monday of May. From 1868 to 1970, it was observed on May 30.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MemorialDay implements Holiday {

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
        return date.getMonth() == Month.MAY
            && date.getDayOfMonth() >= EARLIEST_DAY_OF_MONTH
            && date.getDayOfWeek() == DayOfWeek.MONDAY;
    }

    /**
     * {@inheritDoc}
     * This method will return the last Monday of May for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        return lastDayOfWeekInMonth(year, Month.MAY, DayOfWeek.MONDAY);
    }
}
