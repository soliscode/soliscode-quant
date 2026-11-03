package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.core.builder.IncompleteBuilderException;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;

/**
 * Create a periodic schedule by working forwards from the effective date.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class ForwardPeriodicSchedule extends PeriodicSchedule {

    /**
     * Fields constructor for {@code ForwardPeriodicSchedule} objects.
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
    public ForwardPeriodicSchedule(final LocalDate effectiveDate, final LocalDate terminationDate, final Period period,
            final Calendar calendar, final DateAdjustment dateAdjustment, final RollConvention rollConvention,
            final Optional<LocalDate> firstRegularDate, final Optional<LocalDate> lastRegularDate) {
        super(effectiveDate, terminationDate, period, calendar, dateAdjustment, rollConvention, firstRegularDate,
                lastRegularDate);
    }

    @Override
    protected List<SchedulePeriod> generatePeriods() {
        Calendar moveCalendar = Calendars.NONE;
        List<SchedulePeriod> periods = new ArrayList<>();

        // Handle cases with a specified first period end date, regular or irregular
        LocalDate regularStartDate = getEffectiveDate();
        if (getFirstRegularDateOption().isPresent()) {
            // Figure out if it is a regular first period
            LocalDate expectedRegularDate = moveCalendar.moveForward(getEffectiveDate(), getPeriod(),
                    getDateAdjustment());
            PeriodLength length = PeriodLength.basedOnEndDate(expectedRegularDate, getFirstRegularDate());
            LocalDate prevDate = moveCalendar.moveBackward(getFirstRegularDate(), getPeriod(), getDateAdjustment());
            periods.add(new SchedulePeriod(getEffectiveDate(), getFirstRegularDate(), prevDate, getFirstRegularDate(),
                    length));
            regularStartDate = getFirstRegularDate();
        }

        // Find the date where regular periods end. If no last regular period date is
        // specified, the last period can only
        // be regular or short. If it is, it could be any length
        LocalDate regularEndDate = getTerminationDate();
        if (getLastRegularDateOption().isPresent()) {
            regularEndDate = getLastRegularDate();
        }

        LocalDate prevDate = regularStartDate;
        int n = 0;
        while (true) {
            n += 1;
            LocalDate nextDate = Calendars.NONE.moveForward(regularStartDate, getPeriod().multipliedBy(n),
                    getDateAdjustment());
            if (nextDate.isAfter(regularEndDate)) {
                // If the regular end date is the termination date, it will be handled after
                // this loop. If it is the last
                // regular period date, it must be handled here
                if (getLastRegularDateOption().isPresent()) {
                    if (!adjust(prevDate, regularStartDate).isEqual(adjust(getLastRegularDate(), regularStartDate))) {
                        PeriodLength length = PeriodLength.basedOnEndDate(nextDate, getLastRegularDate());
                        periods.add(new SchedulePeriod(prevDate, getLastRegularDate(), prevDate, nextDate, length));
                    }
                    prevDate = getLastRegularDate();
                }
                break;
            } else {
                if (!adjust(prevDate, regularStartDate).isEqual(adjust(nextDate, regularStartDate))) {
                    periods.add(new SchedulePeriod(prevDate, nextDate, prevDate, nextDate, PeriodLength.REGULAR));
                }
                prevDate = nextDate;
            }
        }

        if (!adjust(prevDate, regularStartDate).isEqual(adjust(getTerminationDate(), regularStartDate))) {
            LocalDate nextDate = Calendars.NONE.moveForward(regularStartDate, getPeriod().multipliedBy(n + 1),
                    getDateAdjustment());
            PeriodLength length = PeriodLength.basedOnEndDate(nextDate, getTerminationDate());
            periods.add(new SchedulePeriod(prevDate, getTerminationDate(), prevDate, nextDate, length));
        }

        return periods;
    }

    /**
     * Builder class for {@code ForwardPeriodicSchedule} objects.
     */
    public static class Builder extends PeriodicSchedule.BuilderBase<Builder, ForwardPeriodicSchedule> {

        /**
         * Default constructor for {@code ForwardPeriodicSchedule} objects.
         */
        public Builder() {
            super();
        }

        /**
         * Copy constructor for {@code ForwardPeriodicSchedule} objects.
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
         * {@inheritDoc}
         */
        @Override
        public final @NotNull Builder copy() {
            return new Builder(this);
        }

        /**
         * Builds an instance of {@code ForwardPeriodicSchedule} based upon the fields set into the builder.
         * @return A new instance of {@code ForwardPeriodicSchedule}.
         * @throws IncompleteBuilderException if all the required fields are not set.
         */
        @Override
        public final @NotNull ForwardPeriodicSchedule build() {
            if (getEffectiveDate().isEmpty() || getTerminationDate().isEmpty() || getPeriod().isEmpty()) {
                throw new IncompleteBuilderException();
            }

            DateAdjustment defaultAdjustment = getCalendar().isEmpty()
                    ? DateAdjustments.NONE : DateAdjustments.FOLLOWING;

            DateAdjustment dateAdjustment = getDateAdjustment().orElse(defaultAdjustment);
            Calendar calendar = getCalendar().orElse(Calendars.NONE);
            RollConvention rollConvention = getRollConvention().orElse(RollConventions.NONE);

            return new ForwardPeriodicSchedule(getEffectiveDate().get(), getTerminationDate().get(),
                    getPeriod().get(), calendar, dateAdjustment, rollConvention, getFirstRegularDate(),
                    getLastRegularDate());
        }
    }
}
