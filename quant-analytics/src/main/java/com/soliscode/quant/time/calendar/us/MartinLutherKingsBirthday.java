package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.dayOfWeekInMonth;
import static com.soliscode.quant.time.Dates.isDayOfWeekInMonth;

/**
 * Honors Dr. Martin Luther King Jr. The holiday is observed on the third Monday of January.
 */
public class MartinLutherKingsBirthday implements Holiday {

    /** Week of the month that the holiday occurs in. */
    private static final int WEEK_OF_MONTH = 3;

    /** The year that the holiday started being observed. */
    private static final int START_YEAR = 1983;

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
        return date.getMonth() == Month.JANUARY
            && isDayOfWeekInMonth(date, WEEK_OF_MONTH, DayOfWeek.MONDAY)
            && date.getYear() >= START_YEAR;
    }

    /**
     * {@inheritDoc}
     * This method will return the third Monday of January for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        return dayOfWeekInMonth(year, Month.JANUARY, WEEK_OF_MONTH, DayOfWeek.MONDAY);
    }
}
