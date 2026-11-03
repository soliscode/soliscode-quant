package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.soliscode.quant.core.builder.Builder;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;

import static com.soliscode.quant.time.Dates.isLastDayOfMonth;

/**
 * The implementation base class for periodic date schedules.
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class PeriodicSchedule implements Schedule {

    private final LocalDate effectiveDate;
    private final LocalDate terminationDate;
    private final Period period;
    private final Calendar calendar;
    private final DateAdjustment dateAdjustment;
    private final RollConvention rollConvention;
    private final Optional<LocalDate> firstRegularDate;
    private final Optional<LocalDate> lastRegularDate;
    private final List<LocalDate> dates;
    private final List<SchedulePeriod> periods;

    /**
     * Fields constructor for {@code PeriodicSchedule} objects.
     *
     * @param effectiveDateArg The effective (starting) date for the schedule.
     * @param terminationDateArg  The termination date for the schedule. No periods will go past this date.
     * @param periodArg        The standard period length
     * @param calendarArg      The holiday calendar associated with the schedule.
     * @param dateAdjustmentArg   The date adjustment methodology used for dates that fall on holidays.
     * @param rollConventionArg   The end of month roll convention.
     * @param firstRegularDateArg The first regular period end date. For scheduled with odd (long/short) first periods.
     * @param lastRegularDateArg  The last regular period end date. For scheduled with odd (long/short) last periods.
     */
    protected PeriodicSchedule(final LocalDate effectiveDateArg, final LocalDate terminationDateArg,
            final Period periodArg,
            final Calendar calendarArg, final DateAdjustment dateAdjustmentArg, final RollConvention rollConventionArg,
            final Optional<LocalDate> firstRegularDateArg, final Optional<LocalDate> lastRegularDateArg) {
        this.effectiveDate = effectiveDateArg;
        this.terminationDate = terminationDateArg;
        this.period = periodArg;
        this.calendar = calendarArg;
        this.dateAdjustment = dateAdjustmentArg;
        this.rollConvention = rollConventionArg;
        this.firstRegularDate = firstRegularDateArg;
        this.lastRegularDate = lastRegularDateArg;
        this.periods = generatePeriods();
        this.dates = periods.stream().map(SchedulePeriod::getEndDate).collect(Collectors.toList());
    }

    /**
     * This function will be implemented by subclasses to generate the periods for the schedule.
     * @return A list of the periods for the schedule.
     */
    protected abstract List<SchedulePeriod> generatePeriods();

    /**
     * Get the effective date for the schedule.
     * @return The effective date.
     */
    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    /**
     * Gets the termination date for the schedule.
     * @return The termination date.
     */
    public LocalDate getTerminationDate() {
        return terminationDate;
    }

    /**
     * Gets the period for the schedule.
     * @return the period.
     */
    public Period getPeriod() {
        return period;
    }

    /**
     * Gets the holiday calendar for the schedule.
     * @return The holiday calendar.
     */
    public Calendar getCalendar() {
        return calendar;
    }

    /**
     * Gets the date adjustment methodology for the schedule.
     * @return The date adjustment methodology.
     */
    public DateAdjustment getDateAdjustment() {
        return dateAdjustment;
    }

    /**
     * Gets the date roll convention for the schedule.
     * @return The date roll convention.
     */
    public RollConvention getRollConvention() {
        return rollConvention;
    }

    /**
     * Returns the first regular coupon date for the schedule if it has been set explicitly.
     * @return The first regular coupon date.
     */
    public Optional<LocalDate> getFirstRegularDateOption() {
        return firstRegularDate;
    }

    /**
     * Returns the first regular coupon date for the schedule. IF the first regular date was not set explicitly
     * it will return the calculated first regular coupon date.
     * @return The first regular coupon date.
     */
    public LocalDate getFirstRegularDate() {
        return firstRegularDate.orElseGet(() -> periods.getFirst().getEndDate());
    }

    /**
     * Returns the last regular coupon date for the schedule if it has been set explicitly.
     * @return The last regular coupon date.
     */
    public Optional<LocalDate> getLastRegularDateOption() {
        return lastRegularDate;
    }

    /**
     * Returns the last regular coupon date for the schedule. If the last regular date was not set explicitly
     * it will return the calculated last regular coupon date.
     * @return The last regular coupon date.
     */
    public LocalDate getLastRegularDate() {
        return lastRegularDate.orElseGet(() -> periods.getLast().getEndDate());
    }

    /**
     * Gets the periodic dates for the schedule.
     * @return The list of dates for the schedule.
     */
    @Override
    public final List<LocalDate> getDates() {
        return dates;
    }

    /**
     * Gets the periods for the schedule.
     * @return The list of periods for the schedule.
     * @see SchedulePeriod
     */
    @Override
    public final List<SchedulePeriod> getPeriods() {
        return periods;
    }

    /**
     * Adjusts a date based upon the end of month roll convention.
     *
     * @param date the date to adjust.
     * @param regularStartDate the regular start date for the period.
     * @return the adjusted date.
     */
    protected final LocalDate adjust(final LocalDate date, final LocalDate regularStartDate) {
        return rollConvention.adjust(dateAdjustment.adjust(date, calendar), isLastDayOfMonth(regularStartDate));
    }

    /**
     * A builder for {@code PeriodicSchedule} objects. This class provides partial implementation for the builder of
     * subclasses of {@link PeriodicSchedule}.
     *
     * @param <B> the type of the builder.
     * @param <C> the type of schedule built by the builder.
     */
    public abstract static class BuilderBase<B extends PeriodicSchedule.BuilderBase<B, C>, C extends PeriodicSchedule>
            implements Builder<B, C> {

        private Optional<LocalDate> effectiveDateOption;
        private Optional<LocalDate> terminationDateOption;
        private Optional<Period> periodOption;
        private Optional<Calendar> calendarOption;
        private Optional<DateAdjustment> dateAdjustmentOption;
        private Optional<RollConvention> rollConventionOption;
        private Optional<LocalDate> firstRegularDateOption;
        private Optional<LocalDate> lastRegularDateOption;

        /**
         * Default constructor for the builder.
         */
        protected BuilderBase() {
            this.effectiveDateOption = Optional.empty();
            this.terminationDateOption = Optional.empty();
            this.periodOption = Optional.empty();
            this.calendarOption = Optional.empty();
            this.dateAdjustmentOption = Optional.empty();
            this.rollConventionOption = Optional.empty();
            this.firstRegularDateOption = Optional.empty();
            this.lastRegularDateOption = Optional.empty();
        }

        /**
         * Copy constructor for the builder.
         *
         * @param other the builder to copy.
         */
        protected BuilderBase(final BuilderBase<B, C> other) {
            this.effectiveDateOption = other.effectiveDateOption;
            this.terminationDateOption = other.terminationDateOption;
            this.periodOption = other.periodOption;
            this.calendarOption = other.calendarOption;
            this.dateAdjustmentOption = other.dateAdjustmentOption;
            this.rollConventionOption = other.rollConventionOption;
            this.firstRegularDateOption = other.firstRegularDateOption;
            this.lastRegularDateOption = other.lastRegularDateOption;
        }

        /**
         * Sets the effective date for the schedule into the builder.
         * @param effectiveDate The effective date.
         * @return An instance of the builder.
         */
        public final B setEffectiveDate(final LocalDate effectiveDate) {
            this.effectiveDateOption = Optional.of(effectiveDate);
            return self();
        }

        /**
         * Returns the effective date for the schedule if it has been set into the builder.
         * @return The effective date.
         */
        public Optional<LocalDate> getEffectiveDate() {
            return effectiveDateOption;
        }

        /**
         * Sets the termination date for the schedule into the builder.
         * @param terminationDate The termination date.
         * @return An instance of the builder.
         */
        public final B setTerminationDate(final LocalDate terminationDate) {
            this.terminationDateOption = Optional.of(terminationDate);
            return self();
        }

        /**
         * Gets the termination date for the schedule if it has been set into the builder.
         * @return The termination date.
         */
        public Optional<LocalDate> getTerminationDate() {
            return terminationDateOption;
        }

        /**
         * Sets the period for the schedule into the builder.
         * @param period The period for the schedule.
         * @return An instance of the builder.
         * @see Period
         */
        public final B setPeriod(final Period period) {
            this.periodOption = Optional.of(period);
            return self();
        }

        /**
         * Gets the period for the schedule if it has been set into the builder.
         * @return The period for the schedule.
         */
        public Optional<Period> getPeriod() {
            return periodOption;
        }

        /**
         * Sets the period for the schedule into the builder. Possible values for the frequency can be found
         * in {@link Frequency}.
         * @param frequency The frequency of the periods
         * @return An instance of the builder.
         * @see Frequency
         */
        public final B setPeriod(final Frequency frequency) {
            this.periodOption = Optional.of(frequency.getPeriod());
            return self();
        }

        /**
         * Set the holiday calendar for the schedule into the builder. Possible values for the holiday calendar
         * can be found in {@link Calendars}.
         * @param calendar The holiday calendar.
         * @return An instance of the builder.
         */
        public final B setCalendar(final Calendar calendar) {
            this.calendarOption = Optional.of(calendar);
            return self();
        }

        /**
         * Get the holiday calendar for the schedule if it has been set into the builder.
         * @return The holiday calendar.
         */
        public Optional<Calendar> getCalendar() {
            return calendarOption;
        }

        /**
         * Set the date adjustment methodology for the schedule into the builder. Possible values for the date
         * adjustment methodologies can be found in {@link DateAdjustments}.
         * @param dateAdjustment The date adjustment methodology for the schedule.
         * @return An instance of the builder.
         * @see DateAdjustment
         */
        public final B setDateAdjustment(final DateAdjustment dateAdjustment) {
            this.dateAdjustmentOption = Optional.of(dateAdjustment);
            return self();
        }

        /**
         * Gets the date adjustment for the schedule if it has been set into the builder.
         * @return the date adjustment if it has been set into the builder.
         */
        public Optional<DateAdjustment> getDateAdjustment() {
            return dateAdjustmentOption;
        }

        /**
         * Set the date roll convention for the schedule into the builder. Possible values for the roll convention can
         * be found in {@link RollConventions}.
         * @param rollConvention The date roll convention for the schedule
         * @return The date roll convention.
         * @see RollConvention
         */
        public final B setRollConvention(final RollConvention rollConvention) {
            this.rollConventionOption = Optional.of(rollConvention);
            return self();
        }

        /**
         * Gets the date roll convention for the schedule if it has been set into the builder.
         * @return The date roll convention.
         */
        public Optional<RollConvention> getRollConvention() {
            return rollConventionOption;
        }

        /**
         * Set the first regular coupon date for the schedule into the builder.
         * @param firstRegularDate The first regular coupon date.
         * @return An instance of the builder.
         */
        public final B setFirstRegularDateOption(final LocalDate firstRegularDate) {
            this.firstRegularDateOption = Optional.of(firstRegularDate);
            return self();
        }

        /**
         * Gets the first regular coupon date for the schedule if it has been set into the builder.
         * @return The first regular coupon date.
         */
        public Optional<LocalDate> getFirstRegularDate() {
            return firstRegularDateOption;
        }

        /**
         * Set the last regular coupon date for the schedule into the builder.
         * @param lastRegularDate The last regular coupon date.
         * @return An instance of the builder.
         */
        public final B setLastRegularDate(final LocalDate lastRegularDate) {
            this.lastRegularDateOption = Optional.of(lastRegularDate);
            return self();
        }

        /**
         * Gets the last regular coupon date for the schedule if it has been set into the builder.
         * @return The last regular coupon date.
         */
        public Optional<LocalDate> getLastRegularDate() {
            return lastRegularDateOption;
        }
    }
}
