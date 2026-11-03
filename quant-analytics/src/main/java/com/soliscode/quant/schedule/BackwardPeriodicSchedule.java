package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.core.builder.IncompleteBuilderException;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;

/**
 * Create a periodic schedule by working backwards from the termination date.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class BackwardPeriodicSchedule extends PeriodicSchedule {

    /**
     * Fields constructor for {@code BackwardPeriodicSchedule} objects.
     *
     * @param effectiveDate    The effective (starting) date for the schedule.
     * @param terminationDate  The termination date for the schedule. No periods will go past this date.
     * @param period           The standard period length
     * @param calendar         The holiday calendar associated with the schedule.
     * @param dateAdjustment   The date adjustment methodology used for dates that fall on holidays.
     * @param rollConvention   The end of month roll convention.
     * @param firstRegularDate The first regular period end date. For scheduled with odd (long/short) first periods.
     * @param lastRegularDate  The last regular period end date. For scheduled with odd (long/short) last periods.
     */
    public BackwardPeriodicSchedule(final LocalDate effectiveDate, final LocalDate terminationDate, final Period period,
            final Calendar calendar, final DateAdjustment dateAdjustment, final RollConvention rollConvention,
            final Optional<LocalDate> firstRegularDate, final Optional<LocalDate> lastRegularDate) {
        super(effectiveDate, terminationDate, period, calendar, dateAdjustment, rollConvention, firstRegularDate,
                lastRegularDate);
    }

    @Override
    protected final List<SchedulePeriod> generatePeriods() {
        Calendar moveCalendar = Calendars.NONE;

        List<SchedulePeriod> periods = new ArrayList<>();

        // Handle cases with a specified first period end date, regular or irregular
        LocalDate regularEndDate = getTerminationDate();
        if (getLastRegularDateOption().isPresent()) {
            LocalDate expectedRegularDate = moveCalendar.moveBackward(getTerminationDate(), getPeriod(),
                    getDateAdjustment());
            PeriodLength length = PeriodLength.basedOnStartDate(expectedRegularDate, getLastRegularDate());
            periods.add(new SchedulePeriod(getLastRegularDate(), getTerminationDate(), expectedRegularDate,
                    getTerminationDate(), length));
            regularEndDate = getLastRegularDate();
        }

        // Find the date where regular periods end. If no last regular period date is specified, the last period can
        // only be regular or short. If it is, it could be any length
        LocalDate regularStartDate = getEffectiveDate();
        if (getFirstRegularDateOption().isPresent()) {
            regularStartDate = getFirstRegularDate();
        }

        LocalDate prevDate = regularEndDate;
        int n = 0;

        // breakable {
        while (true) {
            n += 1;
            LocalDate nextDate = Calendars.NONE.moveBackward(regularEndDate, getPeriod().multipliedBy(n),
                    getDateAdjustment());
            if (nextDate.isBefore(regularStartDate)) {
                // If the regular end date is the effective date, it will be handled after this loop. If it is the
                // first regular period date, it must be handled here
                if (getFirstRegularDateOption().isPresent()) {
                    if (!adjust(prevDate, regularStartDate).isEqual(adjust(getFirstRegularDate(), regularStartDate))) {
                        PeriodLength length = PeriodLength.basedOnStartDate(nextDate, getFirstRegularDate());
                        periods.add(new SchedulePeriod(getFirstRegularDate(), prevDate, nextDate, prevDate, length));
                    }
                    prevDate = getFirstRegularDate();
                }
                break;
            } else {
                if (!adjust(prevDate, regularStartDate).isEqual(adjust(nextDate, regularStartDate))) {
                    periods.add(new SchedulePeriod(nextDate, prevDate, nextDate, prevDate, PeriodLength.REGULAR));
                }
                prevDate = nextDate;
            }
        }

        if (!adjust(prevDate, regularStartDate).isEqual(adjust(getEffectiveDate(), regularStartDate))) {
            PeriodLength length = PeriodLength.basedOnStartDate(getEffectiveDate(), prevDate);
            LocalDate nextDate = Calendars.NONE.moveBackward(prevDate, getPeriod(), getDateAdjustment());
            periods.add(new SchedulePeriod(getEffectiveDate(), prevDate, nextDate, prevDate, length));
        }

        Collections.reverse(periods);
        return periods;
    }

    /**
     * Builder class for {@code BackwardPeriodicSchedule} objects.
     */
    public static class Builder extends PeriodicSchedule.BuilderBase<Builder, BackwardPeriodicSchedule> {

        /**
         * Default constructor for {@code BackwardPeriodicSchedule} objects.
         */
        public Builder() {
            super();
        }

        /**
         * Copy constructor for {@code BackwardPeriodicSchedule} objects.
         * @param other the builder to copy.
         */
        protected Builder(final Builder other) {
            super(other);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder self() {
            return this;
        }

        /**
         * Builds an instance of {@code BackwardPeriodicSchedule} based upon the fields set into the builder.
         * @return A new instance of {@code BackwardPeriodicSchedule}.
         * @throws IncompleteBuilderException if all the required fields are not set.
         */
        @Override
        public final @NotNull BackwardPeriodicSchedule build() {
            if (getEffectiveDate().isEmpty() || getTerminationDate().isEmpty() || getPeriod().isEmpty()) {
                throw new IncompleteBuilderException();
            }

            DateAdjustment defaultAdjustment = getCalendar().isEmpty()
                ? DateAdjustments.NONE : DateAdjustments.FOLLOWING;

            DateAdjustment dateAdjustment = getDateAdjustment().orElse(defaultAdjustment);
            Calendar calendar = getCalendar().orElse(Calendars.NONE);
            RollConvention rollConvention = getRollConvention().orElse(RollConventions.NONE);

            return new BackwardPeriodicSchedule(getEffectiveDate().get(), getTerminationDate().get(),
                    getPeriod().get(), calendar, dateAdjustment, rollConvention, getFirstRegularDate(),
                    getLastRegularDate());
        }

        @Override
        public final @NotNull Builder copy() {
            return new Builder(this);
        }
    }
}
