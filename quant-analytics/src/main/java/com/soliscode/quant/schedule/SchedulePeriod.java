package com.soliscode.quant.schedule;

import java.time.LocalDate;

import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * One period in a periodic schedule.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class SchedulePeriod {

    private final LocalDate startDate;
    private final LocalDate endDate;
    private final LocalDate refStartDate;
    private final LocalDate refEndDate;
    private final PeriodLength length;

    /**
     * Fields constructor for {@code SchedulePeriod} objects.
     *
     * @param startDateArg  The start date for the period.
     * @param endDateArg    The end date for the period.
     * @param refStartDateArg  The start date of the regular period for this time period.
     * @param refEndDateArg The end date of the regular period for this time period.
     * @param lengthArg     The period length type.
     */
    public SchedulePeriod(final LocalDate startDateArg, final LocalDate endDateArg, final LocalDate refStartDateArg,
            final LocalDate refEndDateArg, final PeriodLength lengthArg) {
        Preconditions.notNull(startDateArg, endDateArg, refStartDateArg, refEndDateArg, lengthArg);
        Preconditions.nonEmptyDateRange(startDateArg, endDateArg);
        Preconditions.nonEmptyDateRange(refStartDateArg, refEndDateArg);
        this.startDate = startDateArg;
        this.endDate = endDateArg;
        this.refStartDate = refStartDateArg;
        this.refEndDate = refEndDateArg;
        this.length = lengthArg;
    }

    /**
     * Determines if this is a regular period.
     *
     * @return {@code true} if this is a regular period, {@code false} if it is not.
     */
    public boolean isRegular() {
        return length == PeriodLength.REGULAR;
    }

    /**
     * Determines if this is the period for a given date.
     *
     * @param settleDate  the date to check if it is contained in this period.
     * @return {@code true} if the date is in this period, {@code false} if it is not.
     */
    public boolean isCurrentPeriod(final LocalDate settleDate) {
        return !startDate.isAfter(settleDate) && endDate.isAfter(settleDate);
    }

    /**
     * Calculates how many standard period lengths that this period is.
     * @param dayCounter The day counting methodology to use to calculate the period length.
     * @return The number of standard period lengths.
     */
    public double periodFraction(final DayCount dayCounter) {
        int periodDays = dayCounter.daysBetween(startDate, endDate);
        int referenceDays = dayCounter.daysBetween(refStartDate, refEndDate);
        return (double) periodDays / (double) referenceDays;
    }

    /**
     * Gets the start date for this period.
     *
     * @return the start date for this period.
     */
    public LocalDate getStartDate() {
        return startDate;
    }

    /**
     * Gets the end date for this period.
     *
     * @return the end date for this period.
     */
    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * Gets the start date for the reference period or this one.
     *
     * @return the start date for this regular period.
     */
    public LocalDate getRefStartDate() {
        return refStartDate;
    }

    /**
     * Gets the end date for the reference period or this one.
     *
     * @return the end date for this regular period.
     */
    public LocalDate getRefEndDate() {
        return refEndDate;
    }

    /**
     * Gets the period length type.
     *
     * @return the length type.
     */
    public PeriodLength getLength() {
        return length;
    }
}
