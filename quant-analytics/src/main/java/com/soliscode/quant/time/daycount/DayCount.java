/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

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
     * a portion of a regular interest accrual period, or for an irregular period (a short or long stub).
     * <p>
     * Only the conventions that measure a period against its coupon period use the reference period:
     * Actual/Actual (ICMA), Actual/365L, Actual/365 (Canadian Bond) and 30/Actual. The others give the same result as
     * {@link #yearFraction(LocalDate, LocalDate)}. If {@code firstDate} is after {@code secondDate}, the result is
     * negative.
     * @param firstDate The first calendar day of the Calculation Period.
     * @param secondDate The calendar day immediately following the last day included in the calculation period
     * @param refPeriodStart The first calendar day of the regular interest accrual period.
     * @param refPeriodEnd The calendar day after the last day of the regular interest accrual period.
     * @return The length of the calculation period expressed as a decimal number of years.
     */
    double yearFraction(LocalDate firstDate, LocalDate secondDate, LocalDate refPeriodStart, LocalDate refPeriodEnd);

    /**
     * Calculates the day count fraction as {@link #yearFraction(LocalDate, LocalDate, LocalDate, LocalDate)} does, for
     * a coupon paid on {@code paymentDate}. A stub's reference period ends on a notional date, which may fall in
     * another year than the payment; the conventions whose denominator depends on the year of the coupon payment
     * (Actual/365L) take it from {@code paymentDate}. The others ignore it, which is what this default does.
     *
     * @param firstDate The first calendar day of the Calculation Period.
     * @param secondDate The calendar day immediately following the last day included in the calculation period
     * @param refPeriodStart The first calendar day of the regular interest accrual period.
     * @param refPeriodEnd The calendar day after the last day of the regular interest accrual period.
     * @param paymentDate The date the coupon is paid, the end of its accrual period.
     * @return The length of the calculation period expressed as a decimal number of years.
     */
    default double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd, final LocalDate paymentDate) {
        return yearFraction(firstDate, secondDate, refPeriodStart, refPeriodEnd);
    }

    /**
     * Whether the day count counts thirty-day months in a 360-day year, as the 30/360 family does (2006 ISDA
     * Definitions, Section 4.16(f) to (h); FINRA Rule 11620(b); MSRB Rule G-33(e)). A coupon period of such a count
     * may be given a fixed length of 360/M days ({@link CouponPeriodDayCount.PeriodLength#NOMINAL}).
     *
     * @return {@code true} for a 30/360 count; this default returns {@code false}.
     */
    default boolean isThirty360() {
        return false;
    }

    /**
     * Calculate the number of years, months, and days represented by a year fraction. For some day count
     * convention and time periods, there are multiple valid results, so this method may not be reflexive
     * with the year fraction method.
     * <p>
     * The split ignores the day count: it takes the whole years, then the whole twelfths of a year left, then the
     * rest as days of a 365-day year, rounded up. So 1.5 is one year, six months and no days, and 0.1 is no years, one
     * month and 7 days (0.1 &minus; 1/12 = 1/60 of a year, 6.08 days, rounded up to 7). It is not the inverse of
     * {@link #yearFraction(LocalDate, LocalDate)}; {@link #addYearFraction(LocalDate, double)} searches by the day
     * count instead.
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
     * Finds the date that is a year fraction away from a starting date, by this day count: the date {@code d} whose
     * {@code yearFraction(date, d)} is nearest to {@code yearFraction}, and of those equally near, the one fewest
     * days from {@code date}. A negative year fraction moves backward. Under conventions that count whole days, many
     * year fractions fall between two dates, and under some (30/360 at the end of a month) several dates give the
     * same fraction, so this method is not always the inverse of {@link #yearFraction(LocalDate, LocalDate)}.
     * <p>
     * The search doubles a step of days until it passes the target, bisects, and checks the days either side (three,
     * and one more for each year of the span), so its evaluations of {@code yearFraction} are bounded by about
     * 50 plus twice the span in years.
     *
     * @param date         The date to start counting from.
     * @param yearFraction The year fraction to add to the date.
     * @return The date that is the year fraction away from the starting date.
     * @throws IllegalArgumentException if {@code yearFraction} is not finite, or reaches past the range of
     *      {@link LocalDate}.
     */
    default LocalDate addYearFraction(final LocalDate date, final double yearFraction) {
        return DayCountSearch.addYearFraction(this, date, yearFraction);
    }
}
