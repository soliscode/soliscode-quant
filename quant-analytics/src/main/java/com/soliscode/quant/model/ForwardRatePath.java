/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.CompoundedRates;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.PeriodicCompounding;
import com.soliscode.quant.rate.SimpleFractionCompounding;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.daycount.Bus252DayCount;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.series.DoubleDateSeries;

/// The path of a benchmark rate: its fixings up to today, and the forwards of a projection curve after them (F-002
/// design section 8.1).
///
/// - Before the first projected date, a rate is a fixing. One that is missing is an error, a [MissingFactorException]
///   that names the index and the date, and is never projected.
/// - From that date on, a rate is the fixing where there is one, and otherwise the forward over the rate's tenor,
///   (P(t)/P(t + tenor) − 1)/τ for a simple rate, with P the curve's discount factors. So today's rate is projected
///   until it is published.
///
/// A term rate that is fixed ahead of the deposit it is for, as EURIBOR is two TARGET days before, is dated by its
/// fixing, and its forward starts later: see [#startingAfter(int, Calendar, DateAdjustment)].
///
/// The projection curve moves with a shift of the discount curve, and the fixings do not ([CurveShiftable]).
///
/// [#overnight(Symbol, ZeroRateCurve, DayCount, DoubleDateSeries, Calendar, LocalDate)] makes the path of an overnight
/// rate, and [#stepped(Symbol, ZeroRateCurve, Period, InterestRateBasis, DoubleDateSeries, int, LocalDate)] that of a
/// rate which holds from one auction to the next.
public sealed class ForwardRatePath implements RatePath, CurveShiftable
        permits ForwardRatePath.Overnight, ForwardRatePath.Stepped, ForwardRatePath.FixedAhead {

    private static final LocalDate CYCLE_START = LocalDate.of(2024, 1, 1);

    private final Symbol<RatePath> index;
    private final ZeroRateCurve projection;
    private final Period tenor;
    private final InterestRateBasis basis;
    private final DoubleDateSeries fixings;
    private final LocalDate firstProjected;

    /// Makes a path that is projected from the projection curve's own date. The forward of a date runs from that date:
    /// for a rate fixed ahead of its deposit, as EURIBOR is, go on with
    /// [#startingAfter(int, Calendar, DateAdjustment)].
    ///
    /// @param indexArg      the symbol the scenario holds the path under, which a missing fixing is reported by.
    /// @param projectionArg the curve that its forwards are taken from.
    /// @param tenorArg      the time a rate runs for, such as three months.
    /// @param basisArg      the basis that the rate is quoted on.
    /// @param fixingsArg    the rates published, each by the date it is for.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `tenor` if it is zero or a part of it is negative, or `basis` if it
    ///         compounds by its frequency and that is no times a year.
    public ForwardRatePath(final Symbol<RatePath> indexArg, final ZeroRateCurve projectionArg, final Period tenorArg,
            final InterestRateBasis basisArg, final DoubleDateSeries fixingsArg) {
        this(indexArg, projectionArg, tenorArg, basisArg, fixingsArg,
                Objects.requireNonNull(projectionArg, "projection").getBaseDate());
    }

    /// Makes a path that is projected from a date of the caller's, where fixings are due up to a later date than the
    /// projection curve's: the trade date, for example. The forward of a date runs from that date: for a rate fixed
    /// ahead of its deposit, as EURIBOR is, go on with [#startingAfter(int, Calendar, DateAdjustment)].
    ///
    /// @param indexArg          the symbol the scenario holds the path under, which a missing fixing is reported by.
    /// @param projectionArg     the curve that its forwards are taken from.
    /// @param tenorArg          the time a rate runs for, such as three months.
    /// @param basisArg          the basis that the rate is quoted on.
    /// @param fixingsArg        the rates published, each by the date it is for.
    /// @param firstProjectedArg the first date whose rate may be projected.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `tenor` if it is zero or a part of it is negative, `basis` if it
    ///         compounds by its frequency and that is no times a year, or `firstProjected` if it is before the
    ///         projection curve's date.
    public ForwardRatePath(final Symbol<RatePath> indexArg, final ZeroRateCurve projectionArg, final Period tenorArg,
            final InterestRateBasis basisArg, final DoubleDateSeries fixingsArg, final LocalDate firstProjectedArg) {
        this.index = Objects.requireNonNull(indexArg, "index");
        this.projection = Objects.requireNonNull(projectionArg, "projection");
        this.tenor = Objects.requireNonNull(tenorArg, "tenor");
        this.basis = Objects.requireNonNull(basisArg, "basis");
        this.fixings = Objects.requireNonNull(fixingsArg, "fixings");
        this.firstProjected = Objects.requireNonNull(firstProjectedArg, "firstProjected");
        // Months less days could run forwards from one date and backwards from another.
        if (tenorArg.isZero() || tenorArg.isNegative()) {
            throw new IllegalArgumentException("tenor must be longer than zero, with no negative part: " + tenorArg);
        }
        final Compounding compounding = basisArg.getCompounding();
        if ((compounding instanceof PeriodicCompounding || compounding instanceof SimpleFractionCompounding)
                && !(basisArg.getFrequency().getTimesPerYear() > 0.0)) {
            throw new IllegalArgumentException("basis: " + compounding + " compounding needs a frequency of at least "
                    + "once a year, not " + basisArg.getFrequency());
        }
        if (firstProjectedArg.isBefore(projectionArg.getBaseDate())) {
            throw new IllegalArgumentException("firstProjected: " + firstProjectedArg
                    + " is before the projection curve's date, " + projectionArg.getBaseDate());
        }
    }

    /// Makes the path of an overnight rate, such as SOFR, SONIA, €STR or TONA. The forward of a business day runs to
    /// the next one, three days on from a Friday. A day that is not a business day has the rate of the business day
    /// before it. The path is also a [CompoundedRates].
    ///
    /// @param index          the symbol the scenario holds the path under, which a missing fixing is reported by.
    /// @param projection     the curve that its forwards are taken from.
    /// @param dayCount       the day count that the rate is quoted on. It should give every business day some
    ///                       time, as actual days and the fixing calendar's business days do. A 30/360 one gives none
    ///                       from the 30th to the 31st, and a forward for such a day is refused when it is read, with
    ///                       an `IllegalArgumentException` naming `dayCount`.
    /// @param fixings        the rates published, each by the business day it is for.
    /// @param fixingCalendar the calendar of the days that a rate is published for.
    /// @param firstProjected the first date whose rate may be projected.
    /// @return the path.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `firstProjected` if it is before the projection curve's date.
    public static ForwardRatePath overnight(final Symbol<RatePath> index, final ZeroRateCurve projection,
            final DayCount dayCount, final DoubleDateSeries fixings, final Calendar fixingCalendar,
            final LocalDate firstProjected) {
        final boolean everyNight = countsEveryNight(Objects.requireNonNull(dayCount, "dayCount"),
                Objects.requireNonNull(fixingCalendar, "fixingCalendar"));
        return new Overnight(index, projection, new InterestRateBasis(dayCount, CompoundingMethod.SIMPLE,
                Frequency.DAILY), fixings, fixingCalendar, firstProjected, everyNight);
    }

    /// Makes the path of a rate that is set at auctions and holds until the next: the 13-week Treasury bill's, for a
    /// Treasury floating-rate note. Its rates are dated by the day each takes effect, which for that note is the
    /// calendar day after the auction (31 CFR 356 Appendix B, I.C.2).
    ///
    /// Before the first projected date the latest rate in effect is used, and is missing where it is older than
    /// `maximumDaysHeld`, so that an auction left out is noticed. From then on the latest rate is held while it is no
    /// older than that, and then the forwards follow. A held rate does not move with the curve.
    ///
    /// @param index           the symbol the scenario holds the path under, which a missing rate is reported by.
    /// @param projection      the curve that its forwards are taken from.
    /// @param tenor           the time a rate runs for, such as 91 days.
    /// @param basis           the basis that the rate is quoted on.
    /// @param effectiveRates  the rates set, each by the date it takes effect.
    /// @param maximumDaysHeld the calendar days after that date for which a rate may still be in effect: 7 for a
    ///                        weekly auction, and more where a holiday may delay one.
    /// @param firstProjected  the first date whose rate may be projected.
    /// @return the path.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `tenor` if it is zero or a part of it is negative, `basis` if it
    ///         compounds by its frequency and that is no times a year, `maximumDaysHeld` if it is negative, or
    ///         `firstProjected` if it is before the projection curve's date.
    public static ForwardRatePath stepped(final Symbol<RatePath> index, final ZeroRateCurve projection,
            final Period tenor, final InterestRateBasis basis, final DoubleDateSeries effectiveRates,
            final int maximumDaysHeld, final LocalDate firstProjected) {
        return new Stepped(index, projection, tenor, basis, effectiveRates, maximumDaysHeld, firstProjected);
    }

    /// Returns this path with forwards for a deposit that starts some business days after the rate is fixed. EURIBOR is
    /// fixed two TARGET days ahead (Regulation (EU) 2017/2417, annex, table 1, a start at T+2):
    ///
    /// ```java
    /// path.startingAfter(2, Calendars.TARGET, DateAdjustments.MODIFIED_FOLLOWING)
    /// ```
    ///
    /// The forward of a date t is then over the tenor from s, that many business days after t, to s plus the tenor,
    /// moved by the adjustment on the same calendar. No source was read for how the end of a EURIBOR deposit moves, so
    /// that is the caller's choice; Modified Following is how the periods of a EURIBOR swap move.
    /// Everything else stays by t: the fixings and the first projected date. A second call replaces the first.
    ///
    /// @param businessDays  the business days from the fixing to the deposit's start; 0 for none.
    /// @param calendar      the calendar of those days, and of the deposit's end.
    /// @param endAdjustment how the deposit's end moves to a business day.
    /// @return the path.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `businessDays` if it is negative.
    /// @throws UnsupportedOperationException if the path is an overnight rate's, which runs from its own day, or a
    ///         stepped one, which is dated by the day it takes effect.
    public ForwardRatePath startingAfter(final int businessDays, final Calendar calendar,
            final DateAdjustment endAdjustment) {
        return new FixedAhead(this, projection, businessDays, calendar, endAdjustment);
    }

    /// Returns the rate on a date: a fixing, or a forward.
    ///
    /// @param date the date.
    /// @return the annual rate.
    /// @throws MissingFactorException if the date is before the first projected one and has no fixing.
    /// @throws IllegalArgumentException naming `dayCount` if that of the basis gives the forward's tenor no time.
    @Override
    public Double getAtDate(final LocalDate date) {
        final int fixing = fixings.indexOf(date);
        if (fixing >= 0) {
            return fixings.valueAt(fixing);
        }
        requireProjected(date);
        return termForward(date);
    }

    /// The forward of a date over the rate's tenor.
    double termForward(final LocalDate date) {
        return forward(date, date.plus(tenor));
    }

    @Override
    public boolean isConstant() {
        return false;
    }

    @Override
    public FixedRate getRateAtDate(final LocalDate date) {
        return new FixedRate(getAtDate(date), basis);
    }

    /// Returns the rate a time after the projection curve's date.
    ///
    /// @param years the years, on the day count of the rate's basis.
    /// @return the rate.
    /// @throws MissingFactorException if the date is before the first projected one and has no fixing.
    @Override
    public FixedRate getRateAtYears(final double years) {
        return getRateAtDate(basis.getDayCount().addYearFraction(projection.getBaseDate(), years));
    }

    @Override
    public InterestRateBasis getBasis() {
        return basis;
    }

    /// Returns the symbol of the index.
    ///
    /// @return the symbol.
    public Symbol<RatePath> getIndex() {
        return index;
    }

    /// Returns the curve that the forwards are taken from.
    ///
    /// @return the curve.
    public ZeroRateCurve getProjection() {
        return projection;
    }

    /// Returns the rates published.
    ///
    /// @return the rates by date.
    public DoubleDateSeries getFixings() {
        return fixings;
    }

    /// Returns the first date whose rate may be projected.
    ///
    /// @return the date.
    public LocalDate getFirstProjected() {
        return firstProjected;
    }

    /// Returns the path on the shifted projection curve, with the same fixings.
    ///
    /// @param shift the shift.
    /// @return the shifted path.
    @Override
    public ForwardRatePath shifted(final CurveShift shift) {
        return new ForwardRatePath(index, projection.shifted(shift), tenor, basis, fixings, firstProjected);
    }

    @Override
    public String toString() {
        return "ForwardRatePath[index=" + index.getKey() + ", tenor=" + tenor + ", fixings=" + fixings.size()
                + ", firstProjected=" + firstProjected + "]";
    }

    /// Whether a day count is known to give time to every overnight period of the fixing calendar: it gives some to
    /// every day of a four-year cycle, or it counts that calendar's own business days.
    private static boolean countsEveryNight(final DayCount dayCount, final Calendar fixingCalendar) {
        if (dayCount instanceof Bus252DayCount business) {
            return business.getCalendar().equals(fixingCalendar);
        }
        try {
            return CYCLE_START.datesUntil(CYCLE_START.plusYears(4))
                    .allMatch(day -> dayCount.yearFraction(day, day.plusDays(1)) > 0.0);
        } catch (final YearNotCoveredException e) {
            // A caller's own day count over other years: its nights are read one by one.
            return false;
        }
    }

    /// Refuses a date whose rate should have been published.
    final void requireProjected(final LocalDate date) {
        if (date.isBefore(firstProjected)) {
            throw new MissingFactorException(index, date);
        }
    }

    final double discountFactor(final LocalDate date) {
        return projection.discountFactor(projection.getBaseDate(), date);
    }

    /// The forward from one date to another, refused where the day count gives no time between them.
    final double forward(final LocalDate from, final LocalDate to) {
        final DayCount dayCount = basis.getDayCount();
        if (!(dayCount.yearFraction(from, to) > 0.0)) {
            throw new IllegalArgumentException("dayCount: " + dayCount.name() + " gives no time from " + from + " to "
                    + to + ", so the rate of " + index.getKey() + " has no forward for it");
        }
        return basis.impliedRate(discountFactor(from) / discountFactor(to), from, to);
    }

    /// See [#startingAfter(int, Calendar, DateAdjustment)].
    static final class FixedAhead extends ForwardRatePath {

        private final int businessDays;
        private final Calendar calendar;
        private final DateAdjustment endAdjustment;

        FixedAhead(final ForwardRatePath path, final ZeroRateCurve projection, final int businessDaysArg,
                final Calendar calendarArg, final DateAdjustment endAdjustmentArg) {
            super(path.index, projection, path.tenor, path.basis, path.fixings, path.firstProjected);
            this.businessDays = businessDaysArg;
            this.calendar = Objects.requireNonNull(calendarArg, "calendar");
            this.endAdjustment = Objects.requireNonNull(endAdjustmentArg, "endAdjustment");
            if (businessDaysArg < 0) {
                throw new IllegalArgumentException("businessDays must not be negative: " + businessDaysArg);
            }
        }

        @Override
        double termForward(final LocalDate date) {
            final LocalDate start = calendar.plusBusinessDays(date, businessDays);
            return forward(start, endAdjustment.adjust(start.plus(super.tenor), calendar));
        }

        @Override
        public ForwardRatePath shifted(final CurveShift shift) {
            return new FixedAhead(this, getProjection().shifted(shift), businessDays, calendar, endAdjustment);
        }
    }

    /// See [#overnight(Symbol, ZeroRateCurve, DayCount, DoubleDateSeries, Calendar, LocalDate)].
    static final class Overnight extends ForwardRatePath implements CompoundedRates {

        private final Calendar fixingCalendar;
        private final LocalDate projectedFrom;
        private final boolean everyNight;

        Overnight(final Symbol<RatePath> index, final ZeroRateCurve projection, final InterestRateBasis basis,
                final DoubleDateSeries fixings, final Calendar fixingCalendarArg, final LocalDate firstProjected,
                final boolean everyNightArg) {
            super(index, projection, Period.ofDays(1), basis, fixings, firstProjected);
            this.fixingCalendar = fixingCalendarArg;
            this.everyNight = everyNightArg;
            // One factor would pass over a night with no forward, so the nights are then read one by one.
            this.projectedFrom = everyNightArg ? firstWithoutFixing(fixings, fixingCalendarArg, firstProjected)
                    : LocalDate.MAX;
        }

        /// The first business day, from the first projected on, after the last fixing.
        private static LocalDate firstWithoutFixing(final DoubleDateSeries fixings, final Calendar fixingCalendar,
                final LocalDate firstProjected) {
            final LocalDate first = fixingCalendar.nextBusinessDateIfHoliday(firstProjected);
            final LocalDate afterFixings = fixings.isEmpty() ? first
                    : fixingCalendar.plusBusinessDays(fixings.dateAt(fixings.size() - 1), 1);
            return afterFixings.isAfter(first) ? afterFixings : first;
        }

        @Override
        public ForwardRatePath startingAfter(final int businessDays, final Calendar calendar,
                final DateAdjustment endAdjustment) {
            throw new UnsupportedOperationException("an overnight rate runs from its own day");
        }

        @Override
        public Double getAtDate(final LocalDate date) {
            final LocalDate day = fixingCalendar.previousBusinessDateIfHoliday(date);
            final int fixing = getFixings().indexOf(day);
            if (fixing >= 0) {
                return getFixings().valueAt(fixing);
            }
            requireProjected(day);
            return forward(day, fixingCalendar.plusBusinessDays(day, 1));
        }

        @Override
        public LocalDate projectedFrom() {
            return projectedFrom;
        }

        @Override
        public DayCount dayCount() {
            return getBasis().getDayCount();
        }

        @Override
        public Calendar fixingCalendar() {
            return fixingCalendar;
        }

        @Override
        public double compoundFactor(final LocalDate from, final LocalDate to) {
            if (from.isBefore(projectedFrom) || from.isAfter(to)) {
                throw new IllegalArgumentException("from: " + from + " must be from " + projectedFrom + " to " + to);
            }
            return discountFactor(from) / discountFactor(to);
        }

        @Override
        public ForwardRatePath shifted(final CurveShift shift) {
            return new Overnight(getIndex(), getProjection().shifted(shift), getBasis(), getFixings(), fixingCalendar,
                    getFirstProjected(), everyNight);
        }
    }

    /// See [#stepped(Symbol, ZeroRateCurve, Period, InterestRateBasis, DoubleDateSeries, int, LocalDate)].
    static final class Stepped extends ForwardRatePath {

        private final Period forwardTenor;
        private final int maximumDaysHeld;

        Stepped(final Symbol<RatePath> index, final ZeroRateCurve projection, final Period tenor,
                final InterestRateBasis basis, final DoubleDateSeries effectiveRates, final int maximumDaysHeldArg,
                final LocalDate firstProjected) {
            super(index, projection, tenor, basis, effectiveRates, firstProjected);
            if (maximumDaysHeldArg < 0) {
                throw new IllegalArgumentException("maximumDaysHeld must not be negative: " + maximumDaysHeldArg);
            }
            this.forwardTenor = tenor;
            this.maximumDaysHeld = maximumDaysHeldArg;
        }

        @Override
        public ForwardRatePath startingAfter(final int businessDays, final Calendar calendar,
                final DateAdjustment endAdjustment) {
            throw new UnsupportedOperationException("a stepped rate is dated by the day it takes effect");
        }

        @Override
        public Double getAtDate(final LocalDate date) {
            final int latest = getFixings().floorIndex(date);
            if (latest >= 0
                    && ChronoUnit.DAYS.between(getFixings().dateAt(latest), date) <= maximumDaysHeld) {
                return getFixings().valueAt(latest);
            }
            requireProjected(date);
            return forward(date, date.plus(forwardTenor));
        }

        @Override
        public ForwardRatePath shifted(final CurveShift shift) {
            return new Stepped(getIndex(), getProjection().shifted(shift), forwardTenor, getBasis(), getFixings(),
                    maximumDaysHeld, getFirstProjected());
        }
    }
}
