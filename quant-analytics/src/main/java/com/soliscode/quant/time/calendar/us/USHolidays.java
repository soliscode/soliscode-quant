/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.us;

import java.util.List;

import com.soliscode.quant.time.calendar.Holiday;

/**
 * This class contains instance constants for all the Holidays in the United States. all the holiday classes
 * are immutable, so no more than one instance (singleton) is needed. Different combinations of these holidays
 * will be used in holiday calendars for different U.S. markets.
 */
public final class USHolidays {

    /**
     * The first day of the new year on the Gregorian calendar.
     * @see NewYearsDay
     */
    public static final Holiday NEW_YEARS_DAY = new NewYearsDay();

    /**
     * Honors Dr. Martin Luther King Jr. The holiday is observed on the third Monday of January.
     * @see MartinLutherKingsBirthday
     */
    public static final Holiday MARTIN_LUTHER_KINGS_BIRTHDAY = new MartinLutherKingsBirthday();

    /**
     * Washington's Birthday, also called President's Day, is a holiday in the United States
     * celebrated on the third Monday of February.
     * @see WashingtonsBirthday
     */
    public static final Holiday WASHINGTONS_BIRTHDAY = new WashingtonsBirthday();

    /**
     * Memorial Day is a federal holiday in the United States observed on the last Monday of May. It is a day for
     * honoring and mourning the U.S. military personnel who have died while serving in the United States armed
     * forces. It is observed on the last Monday of May.
     * @see MemorialDay
     */
    public static final Holiday MEMORIAL_DAY = new MemorialDay();

    /**
     * Juneteenth is a federal holiday in the United States commemorating the emancipation of enslaved African
     * Americans celebrated on June 19th.
     * @see Juneteenth
     */
    public static final Holiday JUNETEENTH = new Juneteenth();

    /**
     * Independence Day is a federal holiday in the United States commemorating the Declaration of Independence,
     * which was ratified on July 4, 1776.
     * @see IndependenceDay
     */
    public static final Holiday INDEPENDENCE_DAY = new IndependenceDay();

    /**
     * Labor Day is a federal holiday in the United States celebrated on the first Monday in September
     * to honor and recognize the American labor movement.
     * @see LaborDay
     */
    public static final Holiday LABOR_DAY = new LaborDay();

    /**
     * Columbus Day is a federal holiday in the United States, celebrated on the 2nd Monday in October.
     * @see ColumbusDay
     */
    public static final Holiday COLUMBUS_DAY = new ColumbusDay();

    /**
     * Veterans Day is a federal holiday in the United States observed annually on November 11,
     * for honoring military veterans of the United States Armed Forces.
     * @see VeteransDay
     */
    public static final Holiday VETERANS_DAY = new VeteransDay();

    /**
     * Thanksgiving is a federal holiday in the United States celebrated on the fourth Thursday of November.
     * @see ThanksgivingDay
     */
    public static final Holiday THANKSGIVING_DAY = new ThanksgivingDay();

    /**
     * Christmas is an annual festival observed on December 25th.
     * @see ChristmasDay
     */
    public static final Holiday CHRISTMAS_DAY = new ChristmasDay();

    /**
     * List of all the U.S. holidays
     */
    public static final List<Holiday> VALUES = List.of(
        NEW_YEARS_DAY,
        MARTIN_LUTHER_KINGS_BIRTHDAY,
        WASHINGTONS_BIRTHDAY,
        MEMORIAL_DAY,
        JUNETEENTH,
        INDEPENDENCE_DAY,
        LABOR_DAY,
        COLUMBUS_DAY,
        VETERANS_DAY,
        THANKSGIVING_DAY,
        CHRISTMAS_DAY);

    private USHolidays() {
    }
}
