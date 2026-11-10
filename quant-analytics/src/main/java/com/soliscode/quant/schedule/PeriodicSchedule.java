package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;

import static com.soliscode.quant.time.Dates.isLastDayOfMonth;

/**
 * A periodic date schedule: regular periods of a fixed length from the effective date to the termination date, with
 * a stub at one or both ends where the dates do not divide into whole periods. Build one with {@link #builder()}.
 *
 * <h2>How the dates are generated</h2>
 * <ol>
 *   <li>The regular periods run from the first regular date (the effective date if none is set) to the last regular
 *   date (the termination date if none is set). An explicit first regular date makes the period from the effective
 *   date to it the initial stub, and an explicit last regular date makes the period from it to the termination date
 *   the final stub, whatever their lengths.</li>
 *   <li>The {@link StubConvention} picks the anchor: the end of the regular periods for {@link StubConvention#NONE}
 *   and the initial stubs, which are generated backward from it, and their start for the final stubs, generated
 *   forward. Each regular date is a whole number of periods from the anchor, so a date clipped to a short month does
 *   not carry the clipped day on.</li>
 *   <li>For periods in months or years, the {@link RollConvention} then moves each regular date within its month:
 *   {@link RollConventions#END_OF_MONTH} to the month's last day when the anchor is a month end,
 *   {@link RollConventions#dayOfMonth(int)} to its roll day. The anchor must be on the day its convention gives.
 *   Periods in days or weeks are not rolled.</li>
 *   <li>If the regular dates do not reach the far end exactly, the period left over is a stub at that end: short, or
 *   joined to the regular period next to it if the convention is long. This is allowed only where the convention puts
 *   its stub and that end has no explicit regular date. Going forward, a far end that the roll carries a date past is
 *   still regular if it is a whole number of periods from the anchor before the roll (28 February 2018 to 28 February
 *   2024, every 2 years, end of month: the roll gives 29 February 2024, past the end). Going backward a roll never
 *   carries a date past the far end, since it only moves a date later in its month.</li>
 *   <li>Last, each date is adjusted to a business day by the schedule's {@link DateAdjustment} and {@link Calendar}.
 *   Interest accrues between the unadjusted dates; payments are made on the adjusted ones
 *   ({@link SchedulePeriod#getAdjustedEndDate()}).</li>
 * </ol>
 *
 * <p>The rules are those of OpenGamma Strata's {@code PeriodicSchedule} (stub conventions, roll conventions applied
 * to unadjusted dates, then the business-day adjustment) and QuantLib's {@code Schedule} with its backward and forward
 * date generation; the tests take their expected dates from both. US Treasury notes and bonds pay a coupon that falls
 * on a non-business day on the next business day, without additional interest (31 CFR 356.30(a)), so they accrue on
 * the unadjusted dates.</p>
 *
 * <p>Instances are immutable.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class PeriodicSchedule implements Schedule {

    private static final int MONTHS_IN_YEAR = 12;

    private final LocalDate effectiveDate;
    private final LocalDate terminationDate;
    private final Period period;
    private final Calendar calendar;
    private final DateAdjustment dateAdjustment;
    private final RollConvention rollConvention;
    private final StubConvention stubConvention;
    private final Optional<LocalDate> firstRegularDate;
    private final Optional<LocalDate> lastRegularDate;
    private final List<SchedulePeriod> periods;
    private final List<LocalDate> dates;
    private final LocalDate regularStartDate;
    private final LocalDate regularEndDate;

    private PeriodicSchedule(final LocalDate effectiveDateArg, final LocalDate terminationDateArg,
            final Period periodArg, final Calendar calendarArg, final DateAdjustment dateAdjustmentArg,
            final RollConvention rollConventionArg, final StubConvention stubConventionArg,
            final Optional<LocalDate> firstRegularDateArg, final Optional<LocalDate> lastRegularDateArg) {
        this.effectiveDate = Objects.requireNonNull(effectiveDateArg, "effectiveDate");
        this.terminationDate = Objects.requireNonNull(terminationDateArg, "terminationDate");
        this.period = Objects.requireNonNull(periodArg, "period");
        this.calendar = Objects.requireNonNull(calendarArg, "calendar");
        this.dateAdjustment = Objects.requireNonNull(dateAdjustmentArg, "dateAdjustment");
        this.rollConvention = Objects.requireNonNull(rollConventionArg, "rollConvention");
        this.stubConvention = Objects.requireNonNull(stubConventionArg, "stubConvention");
        this.firstRegularDate = Objects.requireNonNull(firstRegularDateArg, "firstRegularDate");
        this.lastRegularDate = Objects.requireNonNull(lastRegularDateArg, "lastRegularDate");
        validate(effectiveDateArg, terminationDateArg, periodArg, firstRegularDateArg, lastRegularDateArg);
        final Generated generated = generatePeriods(effectiveDateArg, terminationDateArg, periodArg, calendarArg,
            dateAdjustmentArg, rollConventionArg, stubConventionArg, firstRegularDateArg, lastRegularDateArg);
        this.periods = Collections.unmodifiableList(generated.periods());
        this.regularStartDate = generated.regularStart();
        this.regularEndDate = generated.regularEnd();
        this.dates = periods.stream().map(SchedulePeriod::getEndDate).toList();
    }

    /**
     * Gets a builder for a periodic schedule.
     *
     * @return a new builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    private static void validate(final LocalDate effectiveDate, final LocalDate terminationDate, final Period period,
            final Optional<LocalDate> firstRegularDate, final Optional<LocalDate> lastRegularDate) {
        if (!terminationDate.isAfter(effectiveDate)) {
            throw new IllegalArgumentException("terminationDate " + terminationDate + " must be after effectiveDate "
                + effectiveDate);
        }
        final boolean monthsAndDays = period.toTotalMonths() != 0 && period.get(ChronoUnit.DAYS) != 0;
        if (period.isNegative() || period.isZero() || monthsAndDays) {
            throw new IllegalArgumentException("period " + period
                + " must be a positive whole number of months (or years), or of days (or weeks)");
        }
        firstRegularDate.ifPresent(first -> {
            if (first.isBefore(effectiveDate) || first.isAfter(terminationDate)) {
                throw new IllegalArgumentException("firstRegularDate " + first + " must be from effectiveDate "
                    + effectiveDate + " to terminationDate " + terminationDate);
            }
        });
        lastRegularDate.ifPresent(last -> {
            if (last.isBefore(effectiveDate) || last.isAfter(terminationDate)) {
                throw new IllegalArgumentException("lastRegularDate " + last + " must be from effectiveDate "
                    + effectiveDate + " to terminationDate " + terminationDate);
            }
        });
        if (firstRegularDate.isPresent() && lastRegularDate.isPresent()
                && firstRegularDate.get().isAfter(lastRegularDate.get())) {
            throw new IllegalArgumentException("firstRegularDate " + firstRegularDate.get()
                + " must not be after lastRegularDate " + lastRegularDate.get());
        }
    }

    /**
     * Generates the periods, in order, by the steps in the class description.
     */
    private static Generated generatePeriods(final LocalDate effective, final LocalDate termination,
            final Period period, final Calendar calendar, final DateAdjustment adjustment,
            final RollConvention roll, final StubConvention stub, final Optional<LocalDate> first,
            final Optional<LocalDate> last) {
        final LocalDate regularStart = first.orElse(effective);
        final LocalDate regularEnd = last.orElse(termination);
        final boolean backward = stub.isBackward();
        final LocalDate anchor = backward ? regularEnd : regularStart;
        final LocalDate far = backward ? regularStart : regularEnd;
        final boolean farIsExplicit = backward ? first.isPresent() : last.isPresent();
        final int step = backward ? -1 : 1;
        final RegularDates regular = new RegularDates(anchor, period, roll);

        if (!regular.at(0).equals(anchor)) {
            throw new IllegalArgumentException("rollConvention " + roll + " does not fall on "
                + (backward ? "the end of the regular periods, " : "the start of the regular periods, ") + anchor);
        }

        // The regular dates from the anchor towards the far end, in the order they are generated.
        final List<LocalDate> generated = new ArrayList<>();
        generated.add(anchor);
        long index = 0;
        @Nullable LocalDate overshoot = null;
        if (!anchor.equals(far)) {
            while (true) {
                index += step;
                final LocalDate date = regular.at(index);
                if (date.equals(far)) {
                    generated.add(far);
                    break;
                }
                if (backward ? date.isBefore(far) : date.isAfter(far)) {
                    // The rolls in RollConventions only move a date later in its month, so with them this can hold
                    // only going forward: the roll carried the date past a far end that is a whole number of
                    // periods from the anchor.
                    if (regular.unrolled(index).equals(far)) {
                        generated.add(far);
                    } else {
                        overshoot = date;
                    }
                    break;
                }
                generated.add(date);
            }
        }

        // The boundary dates in chronological order, and the stub left over, if any.
        @Nullable SchedulePeriod implicitStub = null;
        if (overshoot != null) {
            if (farIsExplicit || !stub.allowsStub()) {
                throw new IllegalArgumentException("the regular periods from " + regularStart + " to " + regularEnd
                    + " are not a whole number of " + period + (stub.allowsStub()
                        ? "; " + (backward ? "firstRegularDate" : "lastRegularDate") + " must be a regular date"
                        : "; stubConvention is NONE"));
            }
            implicitStub = implicitStub(generated, overshoot, far, backward, stub.isLong(), calendar, adjustment);
        }
        if (backward) {
            Collections.reverse(generated);
        }

        final List<SchedulePeriod> result = new ArrayList<>();
        final long firstIndex = backward ? index : 0;
        final long lastIndex = backward ? 0 : index;
        if (first.isPresent() && effective.isBefore(first.get())) {
            final LocalDate refStart = regular.at(firstIndex - 1);
            result.add(period(effective, first.get(), refStart, first.get(),
                PeriodLength.basedOnStartDate(refStart, effective), calendar, adjustment));
        }
        if (implicitStub != null && backward) {
            result.add(implicitStub);
        }
        for (int i = 0; i + 1 < generated.size(); i++) {
            final LocalDate start = generated.get(i);
            final LocalDate end = generated.get(i + 1);
            result.add(period(start, end, start, end, PeriodLength.REGULAR, calendar, adjustment));
        }
        if (implicitStub != null && !backward) {
            result.add(implicitStub);
        }
        if (last.isPresent() && last.get().isBefore(termination)) {
            final LocalDate refEnd = regular.at(lastIndex + 1);
            result.add(period(last.get(), termination, last.get(), refEnd,
                PeriodLength.basedOnEndDate(refEnd, termination), calendar, adjustment));
        }
        return new Generated(result, generated.getFirst(), generated.getLast());
    }

    /**
     * The stub left over at the far end. The last date in {@code generated} is the last regular date before the far
     * end; a long stub is joined to the regular period that ends (going backward) or starts (going forward) there, so
     * that date is removed.
     */
    private static SchedulePeriod implicitStub(final List<LocalDate> generated, final LocalDate overshoot,
            final LocalDate far, final boolean backward, final boolean longStub, final Calendar calendar,
            final DateAdjustment adjustment) {
        LocalDate near = generated.getLast();
        LocalDate refFar = overshoot;
        if (longStub && generated.size() >= 2) {
            refFar = generated.removeLast();
            near = generated.getLast();
        }
        if (backward) {
            return period(far, near, refFar, near, PeriodLength.basedOnStartDate(refFar, far), calendar, adjustment);
        }
        return period(near, far, near, refFar, PeriodLength.basedOnEndDate(refFar, far), calendar, adjustment);
    }

    private static SchedulePeriod period(final LocalDate start, final LocalDate end, final LocalDate refStart,
            final LocalDate refEnd, final PeriodLength length, final Calendar calendar,
            final DateAdjustment adjustment) {
        return new SchedulePeriod(start, end, adjustment.adjust(start, calendar), adjustment.adjust(end, calendar),
            refStart, refEnd, length);
    }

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
     * Gets the stub convention for the schedule.
     * @return The stub convention.
     */
    public StubConvention getStubConvention() {
        return stubConvention;
    }

    /**
     * Returns the first regular date for the schedule if it has been set explicitly.
     * @return The first regular date, if it was set.
     */
    public Optional<LocalDate> getFirstRegularDateOption() {
        return firstRegularDate;
    }

    /**
     * Returns the first regular date for the schedule: the unadjusted start of the regular periods, which is the end of
     * an initial stub, or the effective date if there is none. If the date was set explicitly, it is that date. A
     * schedule with no regular period has the same first and last regular dates.
     * @return The first regular date.
     */
    public LocalDate getFirstRegularDate() {
        return regularStartDate;
    }

    /**
     * Returns the last regular date for the schedule if it has been set explicitly.
     * @return The last regular date, if it was set.
     */
    public Optional<LocalDate> getLastRegularDateOption() {
        return lastRegularDate;
    }

    /**
     * Returns the last regular date for the schedule: the unadjusted end of the regular periods, which is the start of
     * a final stub, or the termination date if there is none. If the date was set explicitly, it is that date. A
     * schedule with no regular period has the same first and last regular dates.
     * @return The last regular date.
     */
    public LocalDate getLastRegularDate() {
        return regularEndDate;
    }

    /**
     * Gets the unadjusted end dates of the periods, in order.
     * @return The list of dates for the schedule.
     */
    @Override
    public List<LocalDate> getDates() {
        return dates;
    }

    /**
     * Gets the periods for the schedule.
     * @return The list of periods for the schedule.
     * @see SchedulePeriod
     */
    @Override
    public List<SchedulePeriod> getPeriods() {
        return periods;
    }

    /**
     * The day count that measures time in this schedule's coupon periods (F-006 design section 3.1): its regular
     * periods, continued by quasi-coupon periods of the same length before the first regular date and after the last,
     * on the dates the schedule's roll convention gives them. Its grid is anchored where the schedule's regular dates
     * are generated from (the last regular date for the backward stub conventions, the first for the others), and
     * its roll day is the latest day of the month the regular dates fall on, so a date clipped to the end of a short
     * month does not carry the clipped day on and an end-of-month schedule stays on month ends.
     *
     * @param innerDayCount the day count that counts the days in and of each period.
     * @param length how the length of each period is found.
     * @return the coupon-period day count.
     * @throws NullPointerException if an argument is {@code null}.
     * @throws IllegalArgumentException if the schedule's period is not a whole number of months from 1 to 12.
     */
    public CouponPeriodDayCount couponPeriodDayCount(final DayCount innerDayCount,
            final CouponPeriodDayCount.PeriodLength length) {
        final long months = period.toTotalMonths();
        if (months < 1 || months > MONTHS_IN_YEAR || period.get(ChronoUnit.DAYS) != 0) {
            throw new IllegalArgumentException("the schedule's period " + period
                + " must be a whole number of months from 1 to 12 to measure time in coupon periods");
        }
        final LocalDate anchor = stubConvention.isBackward() ? regularEndDate : regularStartDate;
        final RegularDates regular = new RegularDates(anchor, period, rollConvention);
        int rollDay = 1;
        // Four years either way holds every month's length, 29 February among them, for any period of months.
        final long span = 4L * MONTHS_IN_YEAR / months + 1;
        for (long k = -span; k <= span; k++) {
            rollDay = Math.max(rollDay, regular.at(k).getDayOfMonth());
        }
        return new CouponPeriodDayCount(anchor, Math.toIntExact(months), rollDay, innerDayCount, length);
    }

    /**
     * The day count of {@link #couponPeriodDayCount(DayCount, CouponPeriodDayCount.PeriodLength)}, with a short first
     * period measured as {@code shortFirstPeriod} says (F-006 design section 3.1): in the quasi-coupon period that
     * ends at the first coupon, or in its own length from the schedule's effective date, the dated date
     * ({@link CouponPeriodDayCount#withOwnLengthFirstPeriod(LocalDate)}). A first period that is not short is
     * measured on the grid either way.
     *
     * @param innerDayCount the day count that counts the days in and of each period.
     * @param length how the length of each period is found.
     * @param shortFirstPeriod how a short first period is measured.
     * @return the coupon-period day count.
     * @throws NullPointerException if an argument is {@code null}.
     * @throws IllegalArgumentException if the schedule's period is not a whole number of months from 1 to 12.
     */
    public CouponPeriodDayCount couponPeriodDayCount(final DayCount innerDayCount,
            final CouponPeriodDayCount.PeriodLength length,
            final CouponPeriodDayCount.ShortFirstPeriod shortFirstPeriod) {
        Objects.requireNonNull(shortFirstPeriod, "shortFirstPeriod");
        final CouponPeriodDayCount grid = couponPeriodDayCount(innerDayCount, length);
        final SchedulePeriod first = periods.getFirst();
        return shortFirstPeriod == CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH
            && first.getLength() == PeriodLength.SHORT ? grid.withOwnLengthFirstPeriod(first.getStartDate()) : grid;
    }

    @Override
    public String toString() {
        return "PeriodicSchedule[" + effectiveDate + " to " + terminationDate + ", " + period + ", " + rollConvention
            + ", " + stubConvention + ", " + dateAdjustment + "]";
    }

    /**
     * The generated periods, and the unadjusted start and end of the regular periods: the ends of the stubs, or the
     * effective and termination dates where there are none. With no regular period, the two are the same date.
     *
     * @param periods the periods, in order.
     * @param regularStart the start of the regular periods.
     * @param regularEnd the end of the regular periods.
     */
    private record Generated(List<SchedulePeriod> periods, LocalDate regularStart, LocalDate regularEnd) {
    }

    /**
     * The regular dates a whole number of periods from the anchor: {@code at(k)} is {@code k} periods after it, or
     * before it for a negative {@code k}, rolled by the roll convention for periods in months.
     *
     * @param anchor the anchor date.
     * @param period the period, in months or in days.
     * @param roll the roll convention.
     */
    private record RegularDates(LocalDate anchor, Period period, RollConvention roll) {

        LocalDate unrolled(final long k) {
            final long months = period.toTotalMonths();
            return months != 0 ? anchor.plusMonths(months * k) : anchor.plusDays(period.get(ChronoUnit.DAYS) * k);
        }

        LocalDate at(final long k) {
            final LocalDate date = unrolled(k);
            return period.toTotalMonths() != 0 ? roll.adjust(date, isLastDayOfMonth(anchor)) : date;
        }
    }

    /**
     * A builder for {@code PeriodicSchedule} objects. The effective date, termination date and period are required.
     * The defaults: no holiday calendar ({@link Calendars#NONE}); no business-day adjustment without a calendar, and
     * {@link DateAdjustments#FOLLOWING} with one; {@link RollConventions#DEFAULT}; {@link StubConvention#DEFAULT}; no
     * explicit first or last regular date.
     */
    public static final class Builder
            implements com.soliscode.common.core.builder.Builder<Builder, PeriodicSchedule> {

        private Optional<LocalDate> effectiveDateOption;
        private Optional<LocalDate> terminationDateOption;
        private Optional<Period> periodOption;
        private Optional<Calendar> calendarOption;
        private Optional<DateAdjustment> dateAdjustmentOption;
        private Optional<RollConvention> rollConventionOption;
        private Optional<StubConvention> stubConventionOption;
        private Optional<LocalDate> firstRegularDateOption;
        private Optional<LocalDate> lastRegularDateOption;

        /**
         * Default constructor for the builder. Use {@link PeriodicSchedule#builder()}.
         */
        private Builder() {
            this.effectiveDateOption = Optional.empty();
            this.terminationDateOption = Optional.empty();
            this.periodOption = Optional.empty();
            this.calendarOption = Optional.empty();
            this.dateAdjustmentOption = Optional.empty();
            this.rollConventionOption = Optional.empty();
            this.stubConventionOption = Optional.empty();
            this.firstRegularDateOption = Optional.empty();
            this.lastRegularDateOption = Optional.empty();
        }

        private Builder(final Builder other) {
            this.effectiveDateOption = other.effectiveDateOption;
            this.terminationDateOption = other.terminationDateOption;
            this.periodOption = other.periodOption;
            this.calendarOption = other.calendarOption;
            this.dateAdjustmentOption = other.dateAdjustmentOption;
            this.rollConventionOption = other.rollConventionOption;
            this.stubConventionOption = other.stubConventionOption;
            this.firstRegularDateOption = other.firstRegularDateOption;
            this.lastRegularDateOption = other.lastRegularDateOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /**
         * Builds the schedule from the fields set into the builder.
         * @return A new schedule.
         * @throws IncompleteBuilderException if the effective date, termination date or period is not set.
         * @throws IllegalArgumentException if the fields do not make a schedule, as {@link PeriodicSchedule} describes:
         *     the termination date is not after the effective date, the period is not a positive whole number of
         *     months or of days, a regular date is outside the schedule or the first is after the last, the anchor is
         *     not on the roll convention's day, or a period is left over where no stub may be. The message names the
         *     argument.
         */
        @Override
        public PeriodicSchedule build() {
            if (effectiveDateOption.isEmpty() || terminationDateOption.isEmpty() || periodOption.isEmpty()) {
                throw new IncompleteBuilderException("effectiveDate, terminationDate and period are required");
            }
            final DateAdjustment defaultAdjustment = calendarOption.isEmpty()
                ? DateAdjustments.NONE : DateAdjustments.FOLLOWING;
            return new PeriodicSchedule(effectiveDateOption.get(), terminationDateOption.get(), periodOption.get(),
                calendarOption.orElse(Calendars.NONE), dateAdjustmentOption.orElse(defaultAdjustment),
                rollConventionOption.orElse(RollConventions.DEFAULT),
                stubConventionOption.orElse(StubConvention.DEFAULT), firstRegularDateOption, lastRegularDateOption);
        }

        /**
         * Sets the effective date for the schedule into the builder.
         * @param effectiveDate The effective date.
         * @return An instance of the builder.
         */
        public Builder setEffectiveDate(final LocalDate effectiveDate) {
            this.effectiveDateOption = Optional.of(Objects.requireNonNull(effectiveDate, "effectiveDate"));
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
        public Builder setTerminationDate(final LocalDate terminationDate) {
            this.terminationDateOption = Optional.of(Objects.requireNonNull(terminationDate, "terminationDate"));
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
        public Builder setPeriod(final Period period) {
            this.periodOption = Optional.of(Objects.requireNonNull(period, "period"));
            return self();
        }

        /**
         * Sets the period for the schedule into the builder from a frequency, one of the values in {@link Frequency}.
         * @param frequency The frequency of the periods
         * @return An instance of the builder.
         * @see Frequency
         */
        public Builder setPeriod(final Frequency frequency) {
            this.periodOption = Optional.of(Objects.requireNonNull(frequency, "frequency").getPeriod());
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
         * Set the holiday calendar for the schedule into the builder. Possible values for the holiday calendar
         * can be found in {@link Calendars}.
         * @param calendar The holiday calendar.
         * @return An instance of the builder.
         */
        public Builder setCalendar(final Calendar calendar) {
            this.calendarOption = Optional.of(Objects.requireNonNull(calendar, "calendar"));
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
         * Set the business-day adjustment for the schedule into the builder. Possible values can be found in
         * {@link DateAdjustments}.
         * @param dateAdjustment The date adjustment methodology for the schedule.
         * @return An instance of the builder.
         * @see DateAdjustment
         */
        public Builder setDateAdjustment(final DateAdjustment dateAdjustment) {
            this.dateAdjustmentOption = Optional.of(Objects.requireNonNull(dateAdjustment, "dateAdjustment"));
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
         * be found in {@link RollConventions}; a roll day is {@link RollConventions#dayOfMonth(int)}.
         * @param rollConvention The date roll convention for the schedule
         * @return An instance of the builder.
         * @see RollConvention
         */
        public Builder setRollConvention(final RollConvention rollConvention) {
            this.rollConventionOption = Optional.of(Objects.requireNonNull(rollConvention, "rollConvention"));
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
         * Set the stub convention for the schedule into the builder.
         * @param stubConvention The stub convention for the schedule.
         * @return An instance of the builder.
         * @see StubConvention
         */
        public Builder setStubConvention(final StubConvention stubConvention) {
            this.stubConventionOption = Optional.of(Objects.requireNonNull(stubConvention, "stubConvention"));
            return self();
        }

        /**
         * Gets the stub convention for the schedule if it has been set into the builder.
         * @return The stub convention.
         */
        public Optional<StubConvention> getStubConvention() {
            return stubConventionOption;
        }

        /**
         * Set the first regular date for the schedule into the builder: the end of an initial stub, which runs from
         * the effective date.
         * @param firstRegularDate The first regular date.
         * @return An instance of the builder.
         */
        public Builder setFirstRegularDate(final LocalDate firstRegularDate) {
            this.firstRegularDateOption = Optional.of(Objects.requireNonNull(firstRegularDate, "firstRegularDate"));
            return self();
        }

        /**
         * Set the first regular date for the schedule into the builder, or clear it.
         * @param firstRegularDate The first regular date, if there is one.
         * @return An instance of the builder.
         */
        public Builder setFirstRegularDate(final Optional<LocalDate> firstRegularDate) {
            this.firstRegularDateOption = Objects.requireNonNull(firstRegularDate, "firstRegularDate");
            return self();
        }

        /**
         * Gets the first regular date for the schedule if it has been set into the builder.
         * @return The first regular date.
         */
        public Optional<LocalDate> getFirstRegularDate() {
            return firstRegularDateOption;
        }

        /**
         * Set the last regular date for the schedule into the builder: the start of a final stub, which runs to the
         * termination date.
         * @param lastRegularDate The last regular date.
         * @return An instance of the builder.
         */
        public Builder setLastRegularDate(final LocalDate lastRegularDate) {
            this.lastRegularDateOption = Optional.of(Objects.requireNonNull(lastRegularDate, "lastRegularDate"));
            return self();
        }

        /**
         * Set the last regular date for the schedule into the builder, or clear it.
         * @param lastRegularDate The last regular date, if there is one.
         * @return An instance of the builder.
         */
        public Builder setLastRegularDate(final Optional<LocalDate> lastRegularDate) {
            this.lastRegularDateOption = Objects.requireNonNull(lastRegularDate, "lastRegularDate");
            return self();
        }

        /**
         * Gets the last regular date for the schedule if it has been set into the builder.
         * @return The last regular date.
         */
        public Optional<LocalDate> getLastRegularDate() {
            return lastRegularDateOption;
        }
    }
}
