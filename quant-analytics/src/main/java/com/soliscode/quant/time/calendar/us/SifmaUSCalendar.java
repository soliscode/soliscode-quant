package com.soliscode.quant.time.calendar.us;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;

import java.util.List;

/**
 * Holiday schedule of recommended holidays for trading of U.S. dollar-denominated securities in the U.S. market.
 * These recommended holidays apply to the trading of government securities, mortgage or asset backed securities,
 * over-the-counter investment-grade and high-yield corporate bonds, municipal bonds and secondary money market
 * trading in bankers' acceptances, commercial paper and Yankee and Euro certificates of deposit.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class SifmaUSCalendar extends AbstractCalendar {

    /** The name of the calendar. */
    static final String NAME = "SIFMA U.S. Holiday Calendar";

    /** List of holidays for the SIFMA US calendar. */
    private static final List<Holiday> HOLIDAYS = List.of(
        USHolidays.NEW_YEARS_DAY,
        USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY,
        USHolidays.WASHINGTONS_BIRTHDAY,
        USHolidays.MEMORIAL_DAY,
        USHolidays.INDEPENDENCE_DAY,
        USHolidays.JUNETEENTH,
        USHolidays.LABOR_DAY,
        USHolidays.COLUMBUS_DAY,
        USHolidays.VETERANS_DAY,
        USHolidays.THANKSGIVING_DAY,
        USHolidays.CHRISTMAS_DAY
        );

    /**
     * Create an instance of {@code SifmaUSCalendar}.
     */
    public SifmaUSCalendar() {
        super(NAME);
    }

    /**
     * {@inheritDoc}
     * Returns the list of holidays for the SIFMA US calendar.
     */
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
