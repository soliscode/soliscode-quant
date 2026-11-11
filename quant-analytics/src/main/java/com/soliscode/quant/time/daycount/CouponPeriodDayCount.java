/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/// A day count that measures time in a bond's own coupon periods (F-006 design section 3.1): its regular periods,
/// and the quasi-coupon periods that continue them, by the same number of months, before the first regular coupon
/// date and after the last.
///
/// The coupon dates form a grid g(k) for every whole number k: g(0) is the anchor, a regular coupon date, and g(k) is
/// `k` periods of `months` from it, on the roll day, or on the last day of a month shorter than the roll day (a roll
/// day of 31 puts every date on the end of its month). A date d in the k-th period, g(k) &le; d &lt; g(k + 1), has
/// the position
///
/// pos(d) = k + A / E
///
/// where A is the days from g(k) to d and E the period's length, both counted by the inner day count. The year
/// fraction is `yearFraction(a, b) = (pos(b) - pos(a)) / M`, M = 12 / months the coupon periods in a year. A whole
/// coupon period is 1/M, and part of one its share by the inner day count; a short or long first period, or an odd
/// last one, spans whole and part quasi-coupon periods and counts each part by its own period's length.
///
/// Sources: *Standard Securities Calculation Methods* (J. Mayle, SIA, 1993), as MSRB Rule G-33(b)(i)(B) states its
/// periodic formula: a payment K periods after the start of settlement's period is discounted over
/// "K &minus; 1 + (E &minus; A)/E" periods, A "the number of days from the beginning of the interest payment period to
/// the settlement date" and E "the number of days in the interest payment period in which the settlement date
/// falls". For odd periods, SSCM's rules as the user gave them (F-006 `sources.md`): an odd long first coupon is
/// split "into 'quasi-coupon' periods", accrued "across each one", and discounted "over the combined fraction"; an odd
/// last period is "a fractional final period".
///
/// ## The period length E
///
/// [PeriodLength#COUNTED] counts E by the inner day count: the period's actual days for Treasuries (31 CFR Part 356,
/// Appendix B, "s", the days of the full semiannual period), its 30/360 days for municipals (G-33(e)).
/// [PeriodLength#NOMINAL] takes E as the nominal 360/M days, FINRA Rule 11620(b)'s "Basis of Interest" for corporates
/// and agencies; it applies only with a 30/360 inner day count ([DayCount#isThirty360()]). With any other inner day
/// count E is counted, so that a position never passes the end of its period. Under 30/360 a period's counted days
/// can differ from 360/M (28 February to 31 August is 183 days by 30/360 ISDA), so with [PeriodLength#NOMINAL] a date
/// late in such a period can have A &gt; E; the market's month-end inner day count (30/360 PSA) avoids that for bonds
/// paying on month ends.
///
/// ## A short first period
///
/// [ShortFirstPeriod#QUASI_COUPON_PERIOD], the default, measures a short first period, from the dated date to the
/// first coupon, as part of the quasi-coupon period that ends at the first coupon (SSCM: "Discount it using the
/// fractional period DSC/E"). [ShortFirstPeriod#OWN_LENGTH] measures it in its own length
/// ([#withOwnLengthFirstPeriod(LocalDate, LocalDate)]): a date d before the end F of the first period, with d0 the
/// dated date, has the position pos(F) &minus; 1 + A/E, A the days from d0 to d and E the days from d0 to F, both by
/// the inner day count, and pos(F) the grid's position of F. That is MSRB Rule G-33(b) applied to the short first
/// period, with "A" counted "from the beginning of the interest payment period" and "E" "the number of days in the
/// interest payment period in which the settlement date falls", the period beginning on the dated date (F-006
/// requirements R-17, the user's decision of 2026-11-10). From F on, the positions are the grid's.
///
/// Where F is a coupon date of the grid, the first after d0, pos(F) is its index and the first period counts as one
/// whole period. Where F is off the grid (an explicit first regular date that the regular dates do not reach, the
/// schedule design of #44), pos(F) is fractional, and the position is still continuous at F: the first period counts
/// as one period, ending where the grid puts F. No source defines a coupon date off the grid; this is the reading of
/// R-17 the design takes.
///
/// With actual days and E counted this is Actual/Actual (ICMA) measured against the bond's own coupon periods, which
/// [ActualActualICMADayCount] gives only with a reference period.
///
/// [#daysBetween(LocalDate, LocalDate)] is the inner day count's. The reference period of
/// [#yearFraction(LocalDate, LocalDate, LocalDate, LocalDate)] plays no part: the day count carries its own periods.
///
/// Instances are immutable.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class CouponPeriodDayCount extends AbstractDayCount {

    private static final int MONTHS_IN_YEAR = 12;

    /// The last day a month can have: a roll day that puts every date on the end of its month.
    private static final int LAST_ROLL_DAY = 31;

    private final LocalDate anchor;
    private final int months;
    private final int rollDay;
    private final DayCount innerDayCount;
    private final PeriodLength periodLength;
    private final boolean nominalLength;
    private final @Nullable FirstPeriod firstPeriod;

    /// The number of days E in the coupon period, which the days accrued are a share of.
    public enum PeriodLength {

        /// The period's days, counted by the inner day count: actual days for Treasuries (31 CFR Part 356,
        /// Appendix B, "s"), 30/360 days for municipals (MSRB Rule G-33(e)).
        COUNTED,

        /// The nominal 360/M days of a period, whatever its counted days (FINRA Rule 11620(b), "Basis of Interest"),
        /// where the inner day count is a 30/360 count; with any other inner day count E is counted.
        NOMINAL
    }

    /// The period a short first coupon period, from the dated date to the first coupon, is a share of (F-006 design
    /// section 3.1).
    public enum ShortFirstPeriod {

        /// The quasi-coupon period that ends at the first coupon: the short period is the fraction DSC/E of a regular
        /// period (SSCM, requirements R-03).
        QUASI_COUPON_PERIOD,

        /// The short period itself: A is counted from the dated date and E is the short period's own days (MSRB Rule
        /// G-33(b), requirements R-17).
        OWN_LENGTH
    }

    /// Creates a coupon-period day count.
    ///
    /// @param anchorArg        a regular (or quasi-) coupon date, g(0)
    /// @param monthsArg        the months in a coupon period, from 1 to 12
    /// @param rollDayArg       the day of the month the coupon dates fall on, from 1 to 31; a month shorter than it
    ///                         ends on its last day, so 31 puts every coupon date on the end of its month
    /// @param innerDayCountArg the day count that counts A and E
    /// @param periodLengthArg  how E is found
    /// @throws NullPointerException if `anchorArg`, `innerDayCountArg` or `periodLengthArg` is `null`
    /// @throws IllegalArgumentException if `monthsArg` is not from 1 to 12, `rollDayArg` is not from 1 to 31, or
    ///      the anchor is not on the roll day (or the end of its month, where the month is shorter)
    public CouponPeriodDayCount(final LocalDate anchorArg, final int monthsArg, final int rollDayArg,
            final DayCount innerDayCountArg, final PeriodLength periodLengthArg) {
        this(anchorArg, monthsArg, rollDayArg, innerDayCountArg, periodLengthArg, null);
    }

    private CouponPeriodDayCount(final LocalDate anchorArg, final int monthsArg, final int rollDayArg,
            final DayCount innerDayCountArg, final PeriodLength periodLengthArg,
            final @Nullable FirstPeriod firstPeriodArg) {
        super(name(monthsArg, innerDayCountArg, periodLengthArg));
        this.anchor = Objects.requireNonNull(anchorArg, "anchor");
        this.innerDayCount = Objects.requireNonNull(innerDayCountArg, "innerDayCount");
        this.periodLength = Objects.requireNonNull(periodLengthArg, "periodLength");
        if (monthsArg < 1 || monthsArg > MONTHS_IN_YEAR) {
            throw new IllegalArgumentException("months must be from 1 to 12: " + monthsArg);
        }
        if (rollDayArg < 1 || rollDayArg > LAST_ROLL_DAY) {
            throw new IllegalArgumentException("rollDay must be from 1 to 31: " + rollDayArg);
        }
        if (anchorArg.getDayOfMonth() != Math.min(rollDayArg, anchorArg.lengthOfMonth())) {
            throw new IllegalArgumentException("anchor " + anchorArg + " is not on rollDay " + rollDayArg);
        }
        this.months = monthsArg;
        this.rollDay = rollDayArg;
        this.nominalLength = periodLengthArg == PeriodLength.NOMINAL && innerDayCountArg.isThirty360();
        this.firstPeriod = firstPeriodArg;
    }

    /// This day count with a short first period measured in its own length ([ShortFirstPeriod#OWN_LENGTH]), from the
    /// dated date to the period's end, as the class description says: the first coupon date after the dated date on
    /// the grid, or an explicit first regular date off it.
    ///
    /// @param datedDate      the dated date, where the first period begins
    /// @param firstPeriodEnd the end of the first period
    /// @return the day count with the first period measured from the dated date
    /// @throws NullPointerException if `datedDate` or `firstPeriodEnd` is `null`
    /// @throws IllegalArgumentException if `firstPeriodEnd` is not after `datedDate`
    public CouponPeriodDayCount withOwnLengthFirstPeriod(final LocalDate datedDate, final LocalDate firstPeriodEnd) {
        Objects.requireNonNull(datedDate, "datedDate");
        Objects.requireNonNull(firstPeriodEnd, "firstPeriodEnd");
        if (!firstPeriodEnd.isAfter(datedDate)) {
            throw new IllegalArgumentException("firstPeriodEnd " + firstPeriodEnd + " must be after datedDate "
                + datedDate);
        }
        return new CouponPeriodDayCount(anchor, months, rollDay, innerDayCount, periodLength,
            new FirstPeriod(datedDate, firstPeriodEnd));
    }

    /// The dated date from which a short first period is measured in its own length, if it is.
    ///
    /// @return the dated date, or empty when the first period is measured in its quasi-coupon period
    public Optional<LocalDate> getOwnLengthFirstPeriodStart() {
        return Optional.ofNullable(firstPeriod).map(FirstPeriod::start);
    }

    private static String name(final int months, final DayCount inner, final PeriodLength periodLength) {
        return "Coupon periods (" + months + "M, " + Objects.requireNonNull(inner, "innerDayCount").name()
            + (Objects.requireNonNull(periodLength, "periodLength") == PeriodLength.NOMINAL ? ", E = 360/M" : "") + ")";
    }

    /// The coupon date g(k): `k` periods from the anchor, on the roll day or the end of a shorter month.
    ///
    /// @param k the index of the coupon date, negative before the anchor
    /// @return the coupon date
    public LocalDate couponDate(final long k) {
        final LocalDate date = anchor.plusMonths(k * months);
        return date.withDayOfMonth(Math.min(rollDay, date.lengthOfMonth()));
    }

    /// The position of a date: k + A/E for a date in the k-th period, as the class description says.
    ///
    /// @param date the date
    /// @return its position, in coupon periods from the anchor
    /// @throws NullPointerException if `date` is `null`
    public double position(final LocalDate date) {
        Objects.requireNonNull(date, "date");
        if (firstPeriod != null && date.isBefore(firstPeriod.end())) {
            final double days = innerDayCount.daysBetween(firstPeriod.start(), date);
            return gridPosition(firstPeriod.end()) - 1
                + days / innerDayCount.daysBetween(firstPeriod.start(), firstPeriod.end());
        }
        return gridPosition(date);
    }

    // The position on the grid, k + A/E, with no own-length first period.
    private double gridPosition(final LocalDate date) {
        final long k = index(date);
        final LocalDate start = couponDate(k);
        final double days = innerDayCount.daysBetween(start, date);
        final double periodDays = nominalLength ? (double) THIRTY_360_DAYS_IN_MONTH * months
            : innerDayCount.daysBetween(start, couponDate(k + 1));
        return k + days / periodDays;
    }

    // The index k of the period [g(k), g(k + 1)) that holds the date.
    private long index(final LocalDate date) {
        // An estimate within one period of the index, corrected by stepping: each step moves one period.
        long k = Math.floorDiv(ChronoUnit.MONTHS.between(anchor, date), months);
        while (couponDate(k).isAfter(date)) {
            k--;
        }
        while (!couponDate(k + 1).isAfter(date)) {
            k++;
        }
        return k;
    }

    /// The days by the inner day count.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @return the inner day count's days from the first date to the second
    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return innerDayCount.daysBetween(firstDate, secondDate);
    }

    /// The coupon periods from the first date to the second over M: (pos(second) &minus; pos(first)) / M, negative if
    /// the second date is earlier.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @return the year fraction
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return (position(secondDate) - position(firstDate)) * months / MONTHS_IN_YEAR;
    }

    /// The year fraction of [#yearFraction(LocalDate, LocalDate)]: the day count carries its own coupon periods, so
    /// the reference period plays no part.
    ///
    /// @param firstDate the first date
    /// @param secondDate the second date
    /// @param refPeriodStart not used
    /// @param refPeriodEnd not used
    /// @return the year fraction
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }

    /// The anchor, g(0).
    ///
    /// @return the anchor
    public LocalDate getAnchor() {
        return anchor;
    }

    /// The months in a coupon period.
    ///
    /// @return the months
    public int getMonths() {
        return months;
    }

    /// The day of the month the coupon dates fall on; 31 puts them on the end of each month.
    ///
    /// @return the roll day
    public int getRollDay() {
        return rollDay;
    }

    /// The day count that counts A and E.
    ///
    /// @return the inner day count
    public DayCount getInnerDayCount() {
        return innerDayCount;
    }

    /// How the number of days E in a coupon period is found, as given; [PeriodLength#NOMINAL] applies only with a
    /// 30/360 inner day count.
    ///
    /// @return the period-length rule
    public PeriodLength getPeriodLength() {
        return periodLength;
    }

    /// Two coupon-period day counts are equal when they have the same anchor, months, roll day, inner day count,
    /// period-length rule and own-length first period (its start and end), if any.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is an equal coupon-period day count
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof CouponPeriodDayCount other && anchor.equals(other.anchor) && months == other.months
            && rollDay == other.rollDay && innerDayCount.equals(other.innerDayCount)
            && periodLength == other.periodLength
            && Objects.equals(firstPeriod, other.firstPeriod);
    }

    /// The hash code of the fields [#equals(Object)] compares.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return Objects.hash(anchor, months, rollDay, innerDayCount, periodLength, firstPeriod);
    }

    /// The name, with the anchor and roll day.
    ///
    /// @return the string
    @Override
    public String toString() {
        return name() + " from " + anchor + " on day " + rollDay
            + (firstPeriod == null ? "" : ", first period from " + firstPeriod.start() + " to " + firstPeriod.end());
    }

    /// A first period measured in its own length.
    ///
    /// @param start the dated date, where it begins
    /// @param end   where it ends
    private record FirstPeriod(LocalDate start, LocalDate end) {
    }
}
