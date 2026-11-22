/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.us;

import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/**
 * Holiday schedule of recommended holidays for trading of U.S. dollar-denominated securities in the U.S. market.
 * These recommended holidays apply to the trading of government securities, mortgage or asset backed securities,
 * over-the-counter investment-grade and high-yield corporate bonds, municipal bonds and secondary money market
 * trading in bankers' acceptances, commercial paper and Yankee and Euro certificates of deposit.
 * <p>
 * Sources: SIFMA, <i>Holiday Schedule</i> (U.S. holiday recommendations for 2026 and 2027, issued in the press release
 * <i>SIFMA Issues 2026 and 2027 Fixed Income Recommendations for Full &amp; Early Holiday Closes in the U.S., U.K.,
 * and Japan</i>, 17 December 2025), its <i>U.S. Holiday Archive</i> (2015 to 2025) and its <i>Historical Holiday
 * Recommendations</i> (1996 to 2019). The calendar's days are the days that are not good settlement days:
 * <ul>
 * <li>the federal holidays of {@link USHolidays}, by their own weekend rules except Veterans Day's, which SIFMA's
 * dates follow from 1998 to 2027: Independence Day, Juneteenth and Christmas on a Saturday close the Friday before;
 * New Year's Day on a Saturday closes no weekday (31 December is an early close only);</li>
 * <li>Veterans Day on a Sunday closes the Monday after, and on a Saturday no weekday
 * ({@link Holidays#observedSundayToMonday(Holiday)}), where the federal rule of {@link USHolidays#VETERANS_DAY} closes
 * the Friday before: <i>Historical Holiday Recommendations</i> gives a full close on Monday, November 12 for 2001,
 * 2007, 2012 and 2018, and "None (holiday occurs on a Saturday)" for 2006, and the archive no close on Friday,
 * November 10, 2017 or 2023;</li>
 * <li>Juneteenth from 2022: SIFMA recommended no close on Friday, June 18, 2021, and added it to its schedule from
 * Monday, June 20, 2022 (press release <i>SIFMA Revises 2022 Fixed Income Market Close Recommendations in the U.S. to
 * Include Full Close for Juneteenth National Independence Day</i>, 14 July 2021);</li>
 * <li>Good Friday in every year. In most years SIFMA recommends a full close. In the years the employment report is
 * published that day (2007, 2010, 2012, 2015, 2021, 2023 and 2026) it recommends an early close instead, and that the
 * day "not be treated as a good settlement day" (press release <i>SIFMA Recommends Early Market Close on April 3 ...
 * in Observance of the Good Friday Holiday</i>, 9 March 2015; the same for 3 April 2026, press release of
 * 20 March 2026). So Good Friday is never a business day for settlement.</li>
 * </ul>
 * Unscheduled closes, such as 30 October 2012 (Hurricane Sandy) and 5 December 2018 (a national day of mourning), are
 * not rules and are not in the calendar.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class SifmaUSCalendar extends AbstractCalendar {

    /** The name of the calendar. */
    static final String NAME = "SIFMA U.S. Holiday Calendar";

    /** The first year SIFMA recommended a close for Juneteenth. */
    private static final int JUNETEENTH_START_YEAR = 2022;

    /** List of holidays for the SIFMA US calendar. */
    private static final List<Holiday> HOLIDAYS = List.of(
        USHolidays.NEW_YEARS_DAY,
        USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY,
        USHolidays.WASHINGTONS_BIRTHDAY,
        WesternHolidays.GOOD_FRIDAY,
        USHolidays.MEMORIAL_DAY,
        USHolidays.INDEPENDENCE_DAY,
        Holidays.startingIn(USHolidays.JUNETEENTH, JUNETEENTH_START_YEAR),
        USHolidays.LABOR_DAY,
        USHolidays.COLUMBUS_DAY,
        Holidays.observedSundayToMonday(USHolidays.VETERANS_DAY),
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
