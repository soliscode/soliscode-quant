package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.Calendar;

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
     * Fields constructor for {@code AtTerminationSchedule} objects. To be called by subclasses.
     * @param effectiveDateArg The effective (starting) date for the schedule.
     * @param terminationDateArg  The termination date for the schedule.
     * @param calendar         The holiday calendar associated with the schedule.
     * @param dateAdjustmentArg   The date adjustment methodology used for dates that fall on holidays.
     */
    protected AtTerminationSchedule(final LocalDate effectiveDateArg, final LocalDate terminationDateArg,
            final Calendar calendar, final DateAdjustment dateAdjustmentArg) {
        Preconditions.notNull(effectiveDateArg, terminationDateArg, calendar, dateAdjustmentArg);
        this.effectiveDate = effectiveDateArg;
        this.terminationDate = terminationDateArg;
        this.holidayCalendar = calendar;
        this.dateAdjustment = dateAdjustmentArg;
        this.periods = Collections.singletonList(new SchedulePeriod(effectiveDateArg, terminationDateArg,
                effectiveDateArg,
                terminationDateArg, PeriodLength.NONPERIODIC));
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
