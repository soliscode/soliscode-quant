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
 *      Compounding Period, unless such number would be 31, in which case D2, will be 30; and
 * <li> "D2" is the calendar day, expressed as a number, immediately following the last day included
 *      in the Calculation Period or Compounding Period, unless such number would be 31 and D1, is
 *      greater than 29, in which case D2 will be 30;
 * </ul>
 */
public final class Thirty360ISDADayCount implements DayCount {

    private static final int DAYS_IN_YEAR = 360;
    private static final int DAYS_IN_MONTH = 30;

    /**
     * Creates a new {@code Thirty360ISDADayCount}.
     */
    public Thirty360ISDADayCount() {
    }

    /**
     * Returns the name of the day count convention.
     * @return The name "ISDA 30/360".
     */
    @Override
    public String name() {
        return "ISDA 30/360";
    }

    /**
     * All day count instances are stateless, so this method will return true for any
     * other instance of the same class.
     * @return {@code true} if the other object is an instance of {@code Thirty360ISDADayCount} {@code false}
     *      otherwise.
     */
    @Override
    public boolean equals(final Object obj) {
        return obj instanceof Thirty360ISDADayCount;
    }

    /**
     * Returns a hash code based upon the name of the day count convention.
     * @return A hash code based upon the name.
     */
    @Override
    public int hashCode() {
        return name().hashCode();
    }

    /**
     * Converts this object to a string. The string will be the name of the day count convention
     * as described for {@link Thirty360ISDADayCount#name()}.
     */
    @Override
    public String toString() {
        return name();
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
            return -1 * daysBetween(secondDate, firstDate);
        }

        int firstDay = firstDate.getDayOfMonth();
        int firstMonth = firstDate.getMonthValue();
        int firstYear = firstDate.getYear();

        int secondDay = secondDate.getDayOfMonth();
        int secondMonth = secondDate.getMonthValue();
        int secondYear = secondDate.getYear();

        if (firstDay > DAYS_IN_MONTH) {
            firstDay = DAYS_IN_MONTH;
        }
        if (secondDay > DAYS_IN_MONTH && (firstDay >= DAYS_IN_MONTH)) {
            secondDay = DAYS_IN_MONTH;
        }
        return DAYS_IN_YEAR * (secondYear - firstYear) + DAYS_IN_MONTH * (secondMonth - firstMonth)
            + (secondDay - firstDay);
    }

    /**
     * {@inheritDoc}
     * <p>
     * Based on the ISDA 30/360 ISDA count convention, the number of days in the month will always be 30. so if the
     * first and second date are the same day of the month the number of days will always be a multiple of 30,
     * regardless of the actual number of days due to the differing number of days on a month (<i>i.e.</i> 28,29,30,31)
     * </p>
     * <p>
     * The number of days in a year will always be 360.
     * </p>
     */
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / (double) DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return daysBetween(firstDate, secondDate) / (double) DAYS_IN_YEAR;
    }
}
