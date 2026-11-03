package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import com.soliscode.quant.time.calendar.Holiday;

import static com.soliscode.quant.time.Dates.isWeekDay;

/**
 * Christmas is an annual festival observed on December 25th. It commemorates the birth of Jesus Christ
 * as a religious and cultural celebration. Christmas was first observed as a U.S. federal holiday in
 * 1870.
 *
 * @author evanbergstrom
 * @see <a href="https://en.wikipedia.org/wiki/Christmas">Wikipedia: Christmas Day</a>
 * @since 1.0.0
 */
public final class ChristmasDay implements Holiday {

    /** The day of the month that the holiday occurs on. */
    private static final int DAY_OF_MONTH = 25;

    /**
     * Creates an instance of the Christmas day holiday.
     */
    public ChristmasDay() {
    }

    @Override
    public String getName() {
        return "Christmas Day";
    }

    @Override
    public boolean isHoliday(final LocalDate date) {
        return date.getMonth() == Month.DECEMBER && date.getDayOfMonth() == DAY_OF_MONTH;
    }

    @Override
    public boolean isObserved(final LocalDate date) {
        return date.getMonth() == Month.DECEMBER
            && ((date.getDayOfMonth() == DAY_OF_MONTH && isWeekDay(date))
                || (date.getDayOfMonth() == (DAY_OF_MONTH + 1) && date.getDayOfWeek() == DayOfWeek.MONDAY)
                || (date.getDayOfMonth() == (DAY_OF_MONTH - 1) && date.getDayOfWeek() == DayOfWeek.FRIDAY));
    }

    @Override
    public LocalDate dateForYear(final int year) {
        return LocalDate.of(year, Month.DECEMBER, DAY_OF_MONTH);
    }

    @Override
    public LocalDate observedDateForYear(final int year) {
        LocalDate date = LocalDate.of(year, Month.DECEMBER, DAY_OF_MONTH);
        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.minusDays(1);
            case SUNDAY -> date.plusDays(1);
            default -> date;
        };
    }
}
