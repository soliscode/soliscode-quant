/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

/**
 * <p>This class implements a method for counting the number of days between dates and the year fraction
 * (Day Count Fraction) based upon the 30/360 ISDA day count convention. </p>
 *
 * <p>These rules are defined in 2006 ISDA definitions. The relevant section (4.16f) is included below: </p>
 *
 * <p>(f) if "30/360, "360/360" or "Bond Basis" is specified, the number of days in the Calculation
 * Period or Compounding Period in respect of which payment is being made divided by 360, calculated
 * on a formula basis as follows: </p>
 * <p>Day Count Fraction = ([360 x (Y2-Y1)] + [30 x (M2 - M1)] + (D2 - D1)) /360 </p>
 * <p>where: </p>
 * <ul>
 * <li> "Y1" is the year, expressed as a number, in which the first day of the Calculation Period
 *      or Compounding Period falls;
 * <li> "Y2" is the year, expressed as a number, in which the day immediately following the last day
 *      included in the Calculation Period or Compounding Period falls;
 * <li> "M1," is the calendar month, expressed as a number, in which the first day of the Calculation
 *      Period or Compounding Period falls;
 * <li> 'M2" is the calendar month, expressed as number, in which the day immediately following the
 *      last day included in the Calculation Period or Compounding Period falls;
 * <li> "D1" is the first calendar day, expressed as a number, of the Calculation Period or
 *      Compounding Period, unless such number would be 31, in which case D1 will be 30; and
 * <li> "D2" is the calendar day, expressed as a number, immediately following the last day included
 *      in the Calculation Period or Compounding Period, unless such number would be 31 and D1, is
 *      greater than 29, in which case D2 will be 30;
 * </ul>
 * <p>The reference period plays no part. Instances have no state; use {@link DayCounts#THIRTY_360_ISDA}.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class Thirty360ISDADayCount extends AbstractDayCount {

    /**
     * Creates a new {@code Thirty360ISDADayCount}. {@link DayCounts#THIRTY_360_ISDA} is the shared instance.
     */
    public Thirty360ISDADayCount() {
        super("30/360 (ISDA)");
    }

    /**
     * {@inheritDoc}
     * <p>
     * Based on the ISDA 30/360 ISDA count convention, the number of days in the month will always be 30. so if the
     * first and second date are the same day of the month the number of days will always be a multiple of 30,
     * regardless of the actual number of days due to the differing number of days on a month (<i>i.e.</i> 28,29,30,31)
     * </p>
     */
    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        final int day1 = Math.min(firstDate.getDayOfMonth(), THIRTY_360_DAYS_IN_MONTH);
        int day2 = secondDate.getDayOfMonth();
        if (day2 > THIRTY_360_DAYS_IN_MONTH && firstDate.getDayOfMonth() > 29) {
            day2 = THIRTY_360_DAYS_IN_MONTH;
        }
        return thirty360Days(firstDate, day1, secondDate, day2);
    }

    /**
     * A 30/360 count: thirty-day months and a 360-day year.
     *
     * @return {@code true}
     */
    @Override
    public boolean isThirty360() {
        return true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * The number of days in a year will always be 360.
     * </p>
     */
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / (double) THIRTY_360_DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
