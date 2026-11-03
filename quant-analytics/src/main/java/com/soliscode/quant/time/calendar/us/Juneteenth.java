package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.isWeekDay;

/**
 * Juneteenth is a federal holiday in the United States commemorating the emancipation of enslaved African
 * Americans celebrated on June 19th. It was first observed in 2021.
 *
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Juneteenth">Wikipedia: Juneteenth</a>
 * @since 1.0.0
 */
public final class Juneteenth implements Holiday {

    /** Day of the month for Independence Day holiday. */
    private static final int DAY_OF_MONTH = 19;

    /** The year that the holiday started being observed. */
    private static final int START_YEAR = 2021;

    /**
     * Creates a new {@code Juneteenth}.
     */
    public Juneteenth() {
    }

    /**
     * {@inheritDoc}
     * This method will return the string "Juneteenth".
     */
    @Override
    public String getName() {
        return "Juneteenth";
    }

    /**
     * {@inheritDoc}
     * This method will return {@code true} for the 19th of June and {@code false} for all other dates.
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        return existsInYear(date.getYear())
            && date.getMonth() == Month.JUNE
            && date.getDayOfMonth() == DAY_OF_MONTH
            && date.getYear() >= START_YEAR;
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 19th of June if it falls on a weekday. It will
     * be the 18rd of June if the 4th falls on a Saturday, and the 20th of June if the it falls on
     * a Sunday.
     */
    @Override
    public boolean isObserved(final LocalDate date) {
        return date.getMonth() == Month.JUNE
            && date.getYear() >= START_YEAR
            && ((date.getDayOfMonth() == DAY_OF_MONTH && isWeekDay(date))
                || (date.getDayOfMonth() == (DAY_OF_MONTH - 1) && date.getDayOfWeek() == DayOfWeek.FRIDAY)
                || (date.getDayOfMonth() == (DAY_OF_MONTH + 1) && date.getDayOfWeek() == DayOfWeek.MONDAY));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean existsInYear(final int year) {
        return year >= START_YEAR;
    }

    /**
     * {@inheritDoc}
     * This method will return the 19th of June for any year argument.
     */
    @Override
    public LocalDate dateForYear(final int year) {
        if (year < START_YEAR) {
            throw new IllegalArgumentException("Juneteenth was not observed in " + year);
        }
        return LocalDate.of(year, Month.JUNE, DAY_OF_MONTH);
    }

    /**
     * {@inheritDoc}
     * The observed date for this holiday will be the 4th of July for the argument year if it falls on a weekday.
     * It will be the 3rd of July if the 4th falls on a Saturday, and the 5th of July if the 4th falls on a Sunday.
     */
    @Override
    public LocalDate observedDateForYear(final int year) {
        LocalDate date = dateForYear(year);
        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.minusDays(1);
            case SUNDAY -> date.plusDays(1);
            default -> date;
        };
    }
}
