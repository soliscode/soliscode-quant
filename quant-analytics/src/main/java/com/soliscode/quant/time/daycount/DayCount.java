package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

import static java.lang.Math.ceil;
import static java.lang.Math.floor;

/**
 * Interface for classes that implement day count convention.
 * <p>
 * A day count convention is a system used to calculate the number of days between two dates for the purpose of
 * calculating interest or determining the accrual of interest on financial instruments.
 * <p>
 * Different day count methodologies have been developed and are used in various financial markets around the
 * world. The choice of day count methodology can affect the calculation of interest payments and the yield on
 * financial instruments.
 * <p>
 * The choice of day count methodology depends on the specific financial instrument, market conventions, and
 * regulatory requirements. It is important to understand the day count convention used in a particular context
 * to accurately calculate interest and other related financial calculations.
 * <p>
 * Instances of the standard day count methodologies can be found in the utility class {@link DayCounts}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface DayCount {

    /**
     * Returns the name of the day count convention.
     * @return The name of the day count convention
     */
    String name();

    /**
     * Calculates the number of days in the calculation period based upon the day count convention.
     *
     * @param firstDate The first calendar day of the calculation period.
     * @param secondDate The calendar day immediately following the last day included in the calculation period
     * @return The number of days in the calculation period.
     */
    int daysBetween(LocalDate firstDate, LocalDate secondDate);

    /**
     * Calculates the day count fraction expressed as a decimal number of years for the calculation period
     * based upon the day count convention. This method is used when you are calculating the year fraction for
     * an entire regular interest accrual period.
     *
     * @param firstDate The first calendar day of the Calculation Period.
     * @param secondDate The calendar day immediately following the last day included in the calculation period
     * @return The length of the calculation period expressed as a decimal number of years.
     * @throws NullPointerException if the {@code firstDate} or {@code secondDate} argument is null.
     */
    double yearFraction(LocalDate firstDate, LocalDate secondDate);

    /**
     * Calculates the day count fraction expressed as a decimal number of years for the calculation period
     * based upon the day count convention. This method is used when you are calculating the year fraction for
     * a portion of a regular interest accrual period.
     * @param firstDate The first calendar day of the Calculation Period.
     * @param secondDate The calendar day immediately following the last day included in the calculation period
     * @param refPeriodStart The first calendar day of the regular interest accrual period.
     * @param refPeriodEnd The calendar day after the last day of the regular interest accrual period.
     * @return The length of the calculation period expressed as a decimal number of years.
     */
    double yearFraction(LocalDate firstDate, LocalDate secondDate, LocalDate refPeriodStart, LocalDate refPeriodEnd);

    /**
     * Calculate the number of years, months, and days represented by a year fraction. For some day count
     * convention and time periods, there are multiple valid results, so this method may not be reflexive
     * with the year fraction method.
     * @param yearFraction  The year fraction to convert.
     * @return An array of long of length 3 containing the year, month, and day count.
     */
    default long[] yearFractionToYearsMonthsAndDays(final double yearFraction) {
        long years = (long) floor(yearFraction);
        long months = (long) floor((yearFraction - years) * 12);
        long days = (int) ceil((yearFraction - years - (months * (1.0 / 12.0))) * 365.0);
        long[] ymd = {years, months, days};
        return ymd;
    }

    /**
     * Finds the date that is the year fraction away from the starting date. For some day count conventions
     * and time periods, there may be more than one valid date.
     * @param date         The date to start counting from.
     * @param yearFraction The year fraction to add to the date.
     * @return The date that is the year fraction away from the starting date.
     */
    default LocalDate addYearFraction(final LocalDate date, final Double yearFraction) {
        long[] ymd = yearFractionToYearsMonthsAndDays(yearFraction);
        return date.plusYears(ymd[0]).plusMonths(ymd[1]).plusDays(ymd[2]);
    }
}
