/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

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
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.catalog.Calendars;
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
 *   not carry the clipped day on: regular date k is {@code anchor.plus(period.multipliedBy(k))}, k periods from the
 *   anchor rather than one period from the date before it. A period that mixes months and days ({@code P1M15D})
 *   adds the months, then the days: from 15 January 2025 its dates run 2 March, then 14 April.</li>
 *   <li>For periods in months or years, the {@link RollConvention} then moves each regular date within its month:
 *   {@link RollConventions#END_OF_MONTH} to the month's last day when the anchor is a month end,
 *   {@link RollConventions#dayOfMonth(int)} to its roll day. The anchor must be on the day its convention gives.
 *   Periods in days or weeks are not rolled, and nor are periods that mix months and days: a roll convention set with
 *   one is accepted and has no effect, as in the imported code.</li>
 *   <li>If the regular dates do not reach the far end exactly, the period left over is a stub at that end: short, or
 *   joined to the regular period next to it if the convention is long. This is allowed under every convention but
 *   {@link StubConvention#NONE}, which refuses it. Going forward, a far end that the roll carries a date past is
 *   still regular if it is a whole number of periods from the anchor before the roll (28 February 2018 to 28 February
 *   2024, every 2 years, end of month: the roll gives 29 February 2024, past the end). Going backward a roll never
 *   carries a date past the far end, since it only moves a date later in its month.</li>
 *   <li>An explicit regular date at the far end that the regular dates do not reach (off the grid) gets the stub
 *   left over beside it, so that end has two stubs. Going backward to an explicit first regular date F: the explicit
 *   stub, from the effective date to F, is measured against F &minus; period to F, and the stub left
 *   over, from F to the first regular date the dates reach, against the regular period the dates overshot F by.
 *   Going forward to an explicit last regular date L: the stub left over, from the last regular date reached to L,
 *   is measured against the period the dates overshot L by, and the explicit stub, from L to the termination date,
 *   against L to L + period. F &minus; period and L + period are rolled only where F or L is on the roll
 *   convention's day (a month end under {@link RollConventions#END_OF_MONTH}); under a day-of-month roll whose day
 *   F or L is not on, they are one period from it, unrolled. These are the reference periods of the imported code's
 *   {@code BackwardPeriodicSchedule} and {@code ForwardPeriodicSchedule}. No source defines a coupon date off the
 *   grid; {@link #couponPeriodDayCount(DayCount, CouponPeriodDayCount.PeriodLength,
 *   CouponPeriodDayCount.ShortFirstPeriod)} measures the stubs as its description says.</li>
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
 * <h2>Subclasses</h2>
 * <p>The class may be extended to generate the periods another way. A subclass passes the builder's values to the
 * {@linkplain #PeriodicSchedule(LocalDate, LocalDate, Period, Calendar, DateAdjustment, RollConvention,
 * StubConvention, Optional, Optional) protected constructor}, which validates them as the builder does and then calls
 * {@link #generatePeriods()}; a subclass overrides that method, and may use {@link #adjust(LocalDate)} in it.
 * {@link #getPeriods()} and {@link #getDates()} are final, and the constructor refuses periods that are not in order
 * and contiguous. A subclass must be immutable, as every schedule is.</p>
 *
 * <p>Instances are immutable.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class PeriodicSchedule implements Schedule {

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

    /**
     * Creates a schedule from the builder's values, for a subclass; {@link #builder()} builds this class. The values
     * are validated as {@link Builder#build()} says, then {@link #generatePeriods()} generates the periods.
     *
     * @param effectiveDateArg    the effective date, where the first period starts.
     * @param terminationDateArg  the termination date, where the last period ends.
     * @param periodArg           the length of a regular period.
     * @param calendarArg         the holiday calendar of the business-day adjustment.
     * @param dateAdjustmentArg   the business-day adjustment.
     * @param rollConventionArg   the roll convention of the regular dates.
     * @param stubConventionArg   the stub convention.
     * @param firstRegularDateArg the explicit first regular date, if there is one.
     * @param lastRegularDateArg  the explicit last regular date, if there is one.
     * @throws NullPointerException if an argument is {@code null}, or {@link #generatePeriods()} returns
     *     {@code null} or a list holding one.
     * @throws IllegalArgumentException if the values do not make a schedule, as {@link Builder#build()} says, or
     *     {@link #generatePeriods()} returns no periods, or periods that are not in order and contiguous.
     */
    protected PeriodicSchedule(final LocalDate effectiveDateArg, final LocalDate terminationDateArg,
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
        final List<SchedulePeriod> generated = checked(generatePeriods());
        this.periods = generated;
        this.dates = generated.stream().map(SchedulePeriod::getEndDate).toList();
        final LocalDate anchor = anchor(stubConventionArg, effectiveDateArg, terminationDateArg, firstRegularDateArg,
            lastRegularDateArg);
        this.regularStartDate = firstRegularDateArg.orElseGet(() -> generated.stream()
            .filter(SchedulePeriod::isRegular).findFirst().map(SchedulePeriod::getStartDate).orElse(anchor));
        this.regularEndDate = lastRegularDateArg.orElseGet(() -> generated.reversed().stream()
            .filter(SchedulePeriod::isRegular).findFirst().map(SchedulePeriod::getEndDate).orElse(anchor));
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
        if (period.isNegative() || period.isZero()) {
            throw new IllegalArgumentException("period " + period + " must be positive");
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
     * The anchor the regular dates are generated from: the end of the regular periods for the backward stub
     * conventions, their start for the others.
     */
    private static LocalDate anchor(final StubConvention stub, final LocalDate effective, final LocalDate termination,
            final Optional<LocalDate> first, final Optional<LocalDate> last) {
        return stub.isBackward() ? last.orElse(termination) : first.orElse(effective);
    }

    /**
     * The periods a subclass generated, copied unmodifiable, refused if there are none or they are not in order and
     * contiguous.
     */
    private static List<SchedulePeriod> checked(final List<SchedulePeriod> generated) {
        final List<SchedulePeriod> copy = List.copyOf(Objects.requireNonNull(generated, "generatePeriods"));
        if (copy.isEmpty()) {
            throw new IllegalArgumentException("generatePeriods returned no periods");
        }
        for (int i = 0; i + 1 < copy.size(); i++) {
            final LocalDate end = copy.get(i).getEndDate();
            final LocalDate nextStart = copy.get(i + 1).getStartDate();
            if (!end.equals(nextStart)) {
                throw new IllegalArgumentException("generatePeriods returned periods that are not in order and "
                    + "contiguous: period " + i + " ends on " + end + " and period " + (i + 1) + " starts on "
                    + nextStart);
            }
        }
        return copy;
    }

    /**
     * Generates the periods, in order, by the steps in the class description.
     */
    private static List<SchedulePeriod> generate(final LocalDate effective, final LocalDate termination,
            final Period period, final Calendar calendar, final DateAdjustment adjustment,
            final RollConvention roll, final StubConvention stub, final Optional<LocalDate> first,
            final Optional<LocalDate> last) {
        return new Generator(effective, termination, period, calendar, adjustment, roll, stub, first, last).periods();
    }

    /**
     * The far end of the reference period of an explicit stub beside an explicit regular date off the grid: one period
     * before the date ({@code k = -1}) or after it ({@code k = 1}), as the imported code's {@code moveBackward} and
     * {@code moveForward} gave it. It is rolled only where the date is on the roll convention's day (the roll leaves
     * it as it is, as {@link RollConventions#END_OF_MONTH} leaves a month end), so that a {@code dayOfMonth} roll whose
     * day the date is not on does not stretch or shrink the period.
     */
    private static LocalDate offGridReference(final LocalDate date, final Period period, final RollConvention roll,
            final int k) {
        final RollConvention onItsDay = roll.adjust(date, isLastDayOfMonth(date)).equals(date)
            ? roll : RollConventions.NONE;
        return new RegularDates(date, period, onItsDay).at(k);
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
     * Generates the schedule's periods, in order and contiguous, by the steps in the class description. A subclass
     * overrides it to generate them another way.
     *
     * <p>It is called once, by the constructor, after the constructor's arguments are validated and set but before a
     * subclass's own fields are, so a subclass's implementation may use only the getters of those arguments:
     * {@link #getEffectiveDate()}, {@link #getTerminationDate()}, {@link #getPeriod()}, {@link #getCalendar()},
     * {@link #getDateAdjustment()}, {@link #getRollConvention()}, {@link #getStubConvention()},
     * {@link #getFirstRegularDateOption()} and {@link #getLastRegularDateOption()}, and {@link #adjust(LocalDate)}.
     * {@link #getPeriods()}, {@link #getDates()}, {@link #getFirstRegularDate()}, {@link #getLastRegularDate()} and
     * the coupon-period day counts are not set yet.</p>
     *
     * @return the periods; the constructor refuses an empty list, or one whose periods are not in order and
     *     contiguous.
     * @throws IllegalArgumentException if the values do not make a schedule, as {@link Builder#build()} says.
     */
    protected List<SchedulePeriod> generatePeriods() {
        return generate(effectiveDate, terminationDate, period, calendar, dateAdjustment, rollConvention,
            stubConvention, firstRegularDate, lastRegularDate);
    }

    /**
     * Adjusts a date to a business day by the schedule's {@link DateAdjustment} and {@link Calendar}, for a subclass's
     * {@link #generatePeriods()}. It does not roll the date: a subclass that rolls one does so with
     * {@code getRollConvention().adjust(...)} first, as the imported code's two-argument {@code adjust} did.
     *
     * @param date the unadjusted date.
     * @return the date adjusted to a business day.
     * @throws NullPointerException if {@code date} is {@code null}.
     */
    protected final LocalDate adjust(final LocalDate date) {
        return dateAdjustment.adjust(Objects.requireNonNull(date, "date"), calendar);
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
     * Returns the first regular date for the schedule: the explicit first regular date if one was set; otherwise the
     * unadjusted start of the first regular period, which is the end of an initial stub, or the effective date if
     * there is none; with no regular period, the anchor the dates are generated from (the termination date, or the
     * explicit last regular date, for the backward stub conventions, the effective date for the others). A subclass
     * may override it.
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
     * Returns the last regular date for the schedule: the explicit last regular date if one was set; otherwise the
     * unadjusted end of the last regular period, which is the start of a final stub, or the termination date if there
     * is none; with no regular period, the anchor the dates are generated from, as for
     * {@link #getFirstRegularDate()}. A subclass may override it.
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
     * The day count that measures time in this schedule's coupon periods (F-006 design section 3.1): its regular
     * periods, continued by quasi-coupon periods of the same length before the first regular date and after the last,
     * on the dates the schedule's roll convention gives them. Its grid is anchored where the schedule's regular dates
     * are generated from (the last regular date for the backward stub conventions, the first for the others), and
     * its roll day is the latest day of the month the regular dates fall on, so a date clipped to the end of a short
     * month does not carry the clipped day on and an end-of-month schedule stays on month ends. An explicit regular
     * date off the grid, and the stub left over beside it, are measured on the grid.
     *
     * @param innerDayCount the day count that counts the days in and of each period.
     * @param length how the length of each period is found.
     * @return the coupon-period day count.
     * @throws NullPointerException if an argument is {@code null}.
     * @throws IllegalArgumentException if the schedule's period is not a whole number of months from 1 to 12; a
     *     period that mixes months and days is refused.
     */
    public CouponPeriodDayCount couponPeriodDayCount(final DayCount innerDayCount,
            final CouponPeriodDayCount.PeriodLength length) {
        final long months = period.toTotalMonths();
        if (months < 1 || months > MONTHS_IN_YEAR || period.get(ChronoUnit.DAYS) != 0) {
            throw new IllegalArgumentException("the schedule's period " + period
                + " must be a whole number of months from 1 to 12 to measure time in coupon periods");
        }
        final LocalDate anchor = anchor(stubConvention, effectiveDate, terminationDate, firstRegularDate,
            lastRegularDate);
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
     * ends at the first coupon, or in its own length from the schedule's effective date, the dated date, to the
     * period's end ({@link CouponPeriodDayCount#withOwnLengthFirstPeriod(LocalDate, LocalDate)}). A first period that
     * is not short is measured on the grid either way.
     *
     * <p>Where an explicit first regular date F is off the grid (see the class description), the short explicit stub
     * from the dated date to F is the first period: in its own length A and E are counted from the dated date to F,
     * and the position is continuous at F (pos(d) = pos(F) &minus; 1 + A/E, E the days from the dated date to F).
     * The stub left over after F is measured on the grid either way, as SSCM's odd period (F-006 requirements R-04
     * and R-05). No source defines a coupon date off the grid; this is the reading of R-17 the design takes.</p>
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
            && first.getLength() == PeriodLength.SHORT
            ? grid.withOwnLengthFirstPeriod(first.getStartDate(), first.getEndDate()) : grid;
    }

    @Override
    public String toString() {
        return "PeriodicSchedule[" + effectiveDate + " to " + terminationDate + ", " + period + ", " + rollConvention
            + ", " + stubConvention + ", " + dateAdjustment + "]";
    }

    /**
     * The regular dates a whole number of periods from the anchor: {@code at(k)} is {@code k} periods after it, or
     * before it for a negative {@code k}, rolled by the roll convention for periods in months. A period that mixes
     * months and days is {@code anchor.plus(period.multipliedBy(k))}, months then days, and is not rolled.
     *
     * @param anchor the anchor date.
     * @param period the period.
     * @param roll the roll convention.
     */
    private record RegularDates(LocalDate anchor, Period period, RollConvention roll) {

        LocalDate unrolled(final long k) {
            final long months = period.toTotalMonths();
            final long days = period.get(ChronoUnit.DAYS);
            if (months != 0 && days != 0) {
                return anchor.plus(period.multipliedBy(Math.toIntExact(k)));
            }
            return months != 0 ? anchor.plusMonths(months * k) : anchor.plusDays(days * k);
        }

        LocalDate at(final long k) {
            final LocalDate date = unrolled(k);
            return period.toTotalMonths() != 0 && period.get(ChronoUnit.DAYS) == 0
                ? roll.adjust(date, isLastDayOfMonth(anchor)) : date;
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
         *     the termination date is not after the effective date, the period is not positive, a regular date is
         *     outside the schedule or the first is after the last, the anchor is not on the roll convention's day, or
         *     a period is left over under {@link StubConvention#NONE}. The message names the argument.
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

    /**
     * One generation of periods, by the steps in the class description: the regular dates from the anchor towards
     * the far end, then the periods in chronological order. Mutable, and used once.
     */
    private static final class Generator {

        private final LocalDate effective;
        private final LocalDate termination;
        private final Period period;
        private final Calendar calendar;
        private final DateAdjustment adjustment;
        private final RollConvention roll;
        private final StubConvention stub;
        private final Optional<LocalDate> first;
        private final Optional<LocalDate> last;
        private final LocalDate regularStart;
        private final LocalDate regularEnd;
        private final boolean backward;
        private final LocalDate anchor;
        private final LocalDate far;
        private final boolean farIsExplicit;
        private final int step;
        private final RegularDates regular;
        /** The regular dates from the anchor towards the far end, in the order they are generated. */
        private final List<LocalDate> generated = new ArrayList<>();
        private long index;
        private @Nullable LocalDate overshoot;

        Generator(final LocalDate effectiveArg, final LocalDate terminationArg, final Period periodArg,
                final Calendar calendarArg, final DateAdjustment adjustmentArg, final RollConvention rollArg,
                final StubConvention stubArg, final Optional<LocalDate> firstArg, final Optional<LocalDate> lastArg) {
            this.effective = effectiveArg;
            this.termination = terminationArg;
            this.period = periodArg;
            this.calendar = calendarArg;
            this.adjustment = adjustmentArg;
            this.roll = rollArg;
            this.stub = stubArg;
            this.first = firstArg;
            this.last = lastArg;
            this.regularStart = firstArg.orElse(effectiveArg);
            this.regularEnd = lastArg.orElse(terminationArg);
            this.backward = stubArg.isBackward();
            this.anchor = backward ? regularEnd : regularStart;
            this.far = backward ? regularStart : regularEnd;
            this.farIsExplicit = backward ? firstArg.isPresent() : lastArg.isPresent();
            this.step = backward ? -1 : 1;
            this.regular = new RegularDates(anchor, periodArg, rollArg);
        }

        /** Generates the periods, in order. */
        List<SchedulePeriod> periods() {
            if (!regular.at(0).equals(anchor)) {
                throw new IllegalArgumentException("rollConvention " + roll + " does not fall on "
                    + (backward ? "the end of the regular periods, " : "the start of the regular periods, ") + anchor);
            }
            walk();

            // The boundary dates in chronological order, and the stub left over, if any.
            final @Nullable SchedulePeriod implicitStub = leftOver();
            // An explicit far end off the grid: its stub is measured against one period from it (offGridReference).
            final boolean farOffGrid = overshoot != null && farIsExplicit;
            if (backward) {
                Collections.reverse(generated);
            }

            final List<SchedulePeriod> result = new ArrayList<>();
            firstStub(result, farOffGrid);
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
            lastStub(result, farOffGrid);
            return result;
        }

        /** Generates the regular dates from the anchor towards the far end, and the date past it, if any. */
        private void walk() {
            generated.add(anchor);
            if (anchor.equals(far)) {
                return;
            }
            while (true) {
                index += step;
                final LocalDate date = regular.at(index);
                if (date.equals(far)) {
                    generated.add(far);
                    return;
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
                    return;
                }
                generated.add(date);
            }
        }

        /** The stub left over at the far end, if the regular dates overshot it. */
        private @Nullable SchedulePeriod leftOver() {
            final LocalDate past = overshoot;
            if (past == null) {
                return null;
            }
            if (!stub.allowsStub()) {
                throw new IllegalArgumentException("the regular periods from " + regularStart + " to " + regularEnd
                    + " are not a whole number of " + period + "; stubConvention is NONE");
            }
            return implicitStub(generated, past, far, backward, stub.isLong(), calendar, adjustment);
        }

        /** Adds the explicit stub before the first regular date, if there is one. */
        private void firstStub(final List<SchedulePeriod> result, final boolean farOffGrid) {
            if (first.isPresent() && effective.isBefore(first.get())) {
                final long firstIndex = backward ? index : 0;
                final LocalDate refStart = backward && farOffGrid
                    ? offGridReference(first.get(), period, roll, -1) : regular.at(firstIndex - 1);
                result.add(period(effective, first.get(), refStart, first.get(),
                    PeriodLength.basedOnStartDate(refStart, effective), calendar, adjustment));
            }
        }

        /** Adds the explicit stub after the last regular date, if there is one. */
        private void lastStub(final List<SchedulePeriod> result, final boolean farOffGrid) {
            if (last.isPresent() && last.get().isBefore(termination)) {
                final long lastIndex = backward ? 0 : index;
                final LocalDate refEnd = !backward && farOffGrid
                    ? offGridReference(last.get(), period, roll, 1) : regular.at(lastIndex + 1);
                result.add(period(last.get(), termination, last.get(), refEnd,
                    PeriodLength.basedOnEndDate(refEnd, termination), calendar, adjustment));
            }
        }
    }
}
