package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.isWeekDay;

/**
 * Independence Day is a federal holiday in the United States commemorating the Declaration of Independence,
 * which was ratified on July 4, 1776. If the holiday falls on a weekend, it is observed on the nearest business
 * day.
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class IndependenceDay implements Holiday {

    /** Day of the month for Independence Day holiday. */
    private static final int DAY_OF_MONTH = 4;

    /**
     * Creates an instance of the IndependenceDay day holiday.
     */
    public IndependenceDay() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Independence Day".
     */
    @Override
    public String getName() {
        return "Independence Day";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the 4th of July and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return date.getMonth() == Month.JULY && date.getDayOfMonth() == DAY_OF_MONTH;
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 4th of July if it falls on a weekday. It will
     * be the 3rd of July if the 4th falls on a Saturday, and the 5th of July if the 4th falls on
     * a Sunday.
     */
    @Override
    public boolean isObserved(final LocalDate date) {
        return date.getMonth() == Month.JULY
        && ((date.getDayOfMonth() == DAY_OF_MONTH && isWeekDay(date))
            || (date.getDayOfMonth() == (DAY_OF_MONTH - 1) && date.getDayOfWeek() == DayOfWeek.FRIDAY)
            || (date.getDayOfMonth() == (DAY_OF_MONTH + 1) && date.getDayOfWeek() == DayOfWeek.MONDAY));
    }

    /**
     * {@inheritDoc}
     * This method will return the 4th of July for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        return LocalDate.of(year, Month.JULY, DAY_OF_MONTH);
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 4th of July for the argument year if it falls on a weekday.
     * It will be the 3rd of July if the 4th falls on a Saturday, and the 5th of July if the 4th falls on a Sunday.
     */
    @Override
    public LocalDate observedDateForYear(final int year) {
        LocalDate date = LocalDate.of(year, Month.JULY, DAY_OF_MONTH);
        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.minusDays(1);
            case SUNDAY -> date.plusDays(1);
            default -> date;
        };
    }
}
