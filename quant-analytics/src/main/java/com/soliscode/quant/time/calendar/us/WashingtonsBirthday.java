package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.dayOfWeekInMonth;
import static com.soliscode.quant.time.Dates.isDayOfWeekInMonth;

/**
 * Washington's Birthday, also called President's Day, is a holiday in the United States
 * celebrated on the third Monday of February.
 * @author evanbergstrom
 * @since 1.0.0
 */
public class WashingtonsBirthday implements Holiday {

    /** Week of the month that the holiday occurs in. */
    private static final int WEEK_OF_MONTH = 3;

    /**
     * Creates a new {@code WashingtonsBirthday}.
     */
    public WashingtonsBirthday() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "President's Day".
     */
    @Override
    public String getName() {
        return "President's Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the third Monday of February and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return date.getMonth() == Month.FEBRUARY && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }

    /**
     * {@inheritDoc}
     * This method will return the third Monday of February for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        return dayOfWeekInMonth(year, Month.FEBRUARY, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }
}
