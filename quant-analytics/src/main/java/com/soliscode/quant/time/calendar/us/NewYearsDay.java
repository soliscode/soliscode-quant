package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

/**
 * New Year's Day is a federal holiday in the United States, celebrated on January 1st each year.  It marks the first
 * day of the Gregorian calendar, which is used in most countries around the world. If the holiday falls on a Sunday,
 * then is is observed on the following Monday (January 2nd).
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class NewYearsDay implements Holiday {

     /** Day of the month for New Year's Day holiday. */
     private static final int DAY_OF_MONTH = 1;

    /**
     * Creates a new {@code NewYearsDay}.
     */
    public NewYearsDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "New Year's Day".
     */
    @Override
    public String getName() {
        return "New Year's Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the 1st of January for same year as the
     * date argument, and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return date.getMonth() == Month.JANUARY && date.getDayOfMonth() == DAY_OF_MONTH;
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 1th of January if it falls on a weekday or a
     * Saturday. It will be the 2rd of January if the 1st falls on a Sunday.
     */
    @Override
    public boolean isObserved(final LocalDate date) {
        return date.getMonth() == Month.JANUARY
            && ((date.getDayOfMonth() == DAY_OF_MONTH && date.getDayOfWeek() != DayOfWeek.SUNDAY)
            || (date.getDayOfMonth() == (DAY_OF_MONTH + 1) && date.getDayOfWeek() == DayOfWeek.MONDAY));
    }

    /**
     * {@inheritDoc}
     * This method will return the 1st of January for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        return LocalDate.of(year, Month.JANUARY, DAY_OF_MONTH);
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 1th of January for the argument year if it falls on a
     * weekday or a Saturday. It will be the 2rd of January if the 1st falls on a Sunday.
     */
    @Override
    public LocalDate observedDateForYear(final int year) {
        LocalDate date = LocalDate.of(year, Month.JANUARY, DAY_OF_MONTH);
        if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return  date.plusDays(1);
        } else {
            return date;
        }
    }
}
