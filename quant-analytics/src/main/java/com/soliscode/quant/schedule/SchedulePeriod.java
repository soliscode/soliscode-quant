/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.time.daycount.DayCount;

/**
 * One period in a schedule. It holds the unadjusted start and end dates, which interest accrues between, the dates
 * adjusted to business days, the adjusted end date being the date a payment for the period is made, and the regular
 * (reference) period that a stub is measured against.
 *
 * <p>Instances are immutable.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class SchedulePeriod {

    private final LocalDate startDate;
    private final LocalDate endDate;
    private final LocalDate adjustedStartDate;
    private final LocalDate adjustedEndDate;
    private final LocalDate refStartDate;
    private final LocalDate refEndDate;
    private final PeriodLength length;

    /**
     * Fields constructor for a {@code SchedulePeriod} whose dates need no business-day adjustment: the adjusted dates
     * are the unadjusted ones.
     *
     * @param startDateArg     The unadjusted start date for the period.
     * @param endDateArg       The unadjusted end date for the period.
     * @param refStartDateArg  The start date of the regular period for this time period.
     * @param refEndDateArg    The end date of the regular period for this time period.
     * @param lengthArg        The period length type.
     * @throws NullPointerException if any argument is {@code null}.
     * @throws IllegalArgumentException if a period does not end after it starts.
     */
    public SchedulePeriod(final LocalDate startDateArg, final LocalDate endDateArg, final LocalDate refStartDateArg,
            final LocalDate refEndDateArg, final PeriodLength lengthArg) {
        this(startDateArg, endDateArg, startDateArg, endDateArg, refStartDateArg, refEndDateArg, lengthArg);
    }

    /**
     * Fields constructor for {@code SchedulePeriod} objects.
     *
     * @param startDateArg          The unadjusted start date for the period.
     * @param endDateArg            The unadjusted end date for the period.
     * @param adjustedStartDateArg  The start date adjusted to a business day.
     * @param adjustedEndDateArg    The end date adjusted to a business day: the payment date.
     * @param refStartDateArg       The start date of the regular period for this time period.
     * @param refEndDateArg         The end date of the regular period for this time period.
     * @param lengthArg             The period length type.
     * @throws NullPointerException if any argument is {@code null}.
     * @throws IllegalArgumentException if the unadjusted or reference period does not end after it starts, or the
     *     adjusted end date is before the adjusted start date.
     */
    public SchedulePeriod(final LocalDate startDateArg, final LocalDate endDateArg,
            final LocalDate adjustedStartDateArg, final LocalDate adjustedEndDateArg,
            final LocalDate refStartDateArg, final LocalDate refEndDateArg, final PeriodLength lengthArg) {
        this.startDate = Objects.requireNonNull(startDateArg, "startDate");
        this.endDate = Objects.requireNonNull(endDateArg, "endDate");
        this.adjustedStartDate = Objects.requireNonNull(adjustedStartDateArg, "adjustedStartDate");
        this.adjustedEndDate = Objects.requireNonNull(adjustedEndDateArg, "adjustedEndDate");
        this.refStartDate = Objects.requireNonNull(refStartDateArg, "refStartDate");
        this.refEndDate = Objects.requireNonNull(refEndDateArg, "refEndDate");
        this.length = Objects.requireNonNull(lengthArg, "length");
        if (!endDateArg.isAfter(startDateArg)) {
            throw new IllegalArgumentException("endDate " + endDateArg + " must be after startDate " + startDateArg);
        }
        if (!refEndDateArg.isAfter(refStartDateArg)) {
            throw new IllegalArgumentException("refEndDate " + refEndDateArg + " must be after refStartDate "
                + refStartDateArg);
        }
        if (adjustedEndDateArg.isBefore(adjustedStartDateArg)) {
            throw new IllegalArgumentException("adjustedEndDate " + adjustedEndDateArg
                + " must not be before adjustedStartDate " + adjustedStartDateArg);
        }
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
     * Determines if this is the period for a given date, by the unadjusted dates.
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
     * Gets the unadjusted start date for this period, from which interest accrues.
     *
     * @return the start date for this period.
     */
    public LocalDate getStartDate() {
        return startDate;
    }

    /**
     * Gets the unadjusted end date for this period, to which interest accrues.
     *
     * @return the end date for this period.
     */
    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * Gets the start date for this period adjusted to a business day.
     *
     * @return the adjusted start date.
     */
    public LocalDate getAdjustedStartDate() {
        return adjustedStartDate;
    }

    /**
     * Gets the end date for this period adjusted to a business day: the date a payment for the period is made.
     *
     * @return the adjusted end date.
     */
    public LocalDate getAdjustedEndDate() {
        return adjustedEndDate;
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

    @Override
    public boolean equals(final Object other) {
        return other instanceof SchedulePeriod that
            && startDate.equals(that.startDate) && endDate.equals(that.endDate)
            && adjustedStartDate.equals(that.adjustedStartDate) && adjustedEndDate.equals(that.adjustedEndDate)
            && refStartDate.equals(that.refStartDate) && refEndDate.equals(that.refEndDate)
            && length == that.length;
    }

    @Override
    public int hashCode() {
        return Objects.hash(startDate, endDate, adjustedStartDate, adjustedEndDate, refStartDate, refEndDate, length);
    }

    @Override
    public String toString() {
        return "SchedulePeriod[" + startDate + " to " + endDate + ", adjusted " + adjustedStartDate + " to "
            + adjustedEndDate + ", reference " + refStartDate + " to " + refEndDate + ", " + length + "]";
    }
}
