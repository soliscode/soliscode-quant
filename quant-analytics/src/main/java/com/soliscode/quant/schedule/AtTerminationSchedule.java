/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;

/**
 * A non-periodic schedule with a single period that ends at the termination date.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class AtTerminationSchedule implements Schedule {

    private final LocalDate effectiveDate;
    private final LocalDate terminationDate;
    private final Calendar holidayCalendar;
    private final DateAdjustment dateAdjustment;
    private final List<SchedulePeriod> periods;

    /**
     * Fields constructor for {@code AtTerminationSchedule} objects. To be called by subclasses. The period's payment
     * date is the termination date adjusted to a business day.
     * @param effectiveDateArg The effective (starting) date for the schedule.
     * @param terminationDateArg  The termination date for the schedule.
     * @param calendar         The holiday calendar associated with the schedule.
     * @param dateAdjustmentArg   The date adjustment methodology used for dates that fall on holidays.
     * @throws NullPointerException if any argument is {@code null}.
     * @throws IllegalArgumentException if the termination date is not after the effective date.
     */
    protected AtTerminationSchedule(final LocalDate effectiveDateArg, final LocalDate terminationDateArg,
            final Calendar calendar, final DateAdjustment dateAdjustmentArg) {
        this.effectiveDate = Objects.requireNonNull(effectiveDateArg, "effectiveDate");
        this.terminationDate = Objects.requireNonNull(terminationDateArg, "terminationDate");
        this.holidayCalendar = Objects.requireNonNull(calendar, "calendar");
        this.dateAdjustment = Objects.requireNonNull(dateAdjustmentArg, "dateAdjustment");
        if (!terminationDateArg.isAfter(effectiveDateArg)) {
            throw new IllegalArgumentException("terminationDate " + terminationDateArg
                + " must be after effectiveDate " + effectiveDateArg);
        }
        this.periods = Collections.singletonList(new SchedulePeriod(effectiveDateArg, terminationDateArg,
                dateAdjustmentArg.adjust(effectiveDateArg, calendar),
                dateAdjustmentArg.adjust(terminationDateArg, calendar),
                effectiveDateArg, terminationDateArg, PeriodLength.NONPERIODIC));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final List<LocalDate> getDates() {
        return Collections.singletonList(terminationDate);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final List<SchedulePeriod> getPeriods() {
        return periods;
    }

    /**
     * Gets the effective date for the schedule.
     *
     * @return the effective date.
     */
    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    /**
     * Gets the termination date for the schedule.
     *
     * @return the termination date.
     */
    public LocalDate getTerminationDate() {
        return terminationDate;
    }

    /**
     * Gets the holiday calendar for the schedule.
     *
     * @return the holiday calendar.
     */
    public Calendar getHolidayCalendar() {
        return holidayCalendar;
    }

    /**
     * Gets the date adjustment methodology for the schedule.
     *
     * @return the date adjustment.
     */
    public DateAdjustment getDateAdjustment() {
        return dateAdjustment;
    }

}
