/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRate;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The implementation base class for cashflow classes that implement the
 * {@link FixedRate} and {@link FloatingRate} interfaces.
 * <p>
 * A coupon has two day counts (F-006 design section 3.3): the day count of its amount, its accrual rate's basis's,
 * and its accrual day count, by which its accrued interest at a date is counted. The accrual day count defaults to
 * the amount's. A market may give another: the coupon-period measure for the street convention, so that accrued
 * interest is (A/E)&middot;(R/M), or 30/360 for municipals, so that it is R &times; days / 360 (MSRB Rule G-33(a)).
 *
 * @param <R> The subclass of {@link InterestRate} to use to represent the interest accrual rate.
 * @author evanbergstrom
 * @since 1.0.0
 * @see InterestRate
 * @see InterestPayment
 */
public abstract class AbstractCoupon<R extends InterestRate> implements InterestPayment {

    /** A remainder of days past whole months from which a period's length rounds up to the next month. */
    private static final int HALF_MONTH_DAYS = 15;

    private final R accrualRate;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final LocalDate paymentDate;
    private final LocalDate refStartDate;
    private final LocalDate refEndDate;
    private final Optional<LocalDate> exCouponDate;
    private final double periodFraction;
    private final DayCount accrualDayCount;
    private final boolean ownAccrualDayCount;
    private final boolean regular;
    private final long periodMonths;

    /**
     * The fields constructor for the `AbstractCoupon` class. This version allows the use of a
     * {@link SchedulePeriod} instead of a start and end date for convenience when constructing periodic cashflows.
     * The period's regular (reference) period is the one the coupon accrues against, so a short or long stub
     * accrues as its day count defines (Actual/Actual (ICMA) measures it against the regular periods it covers).
     * Interest accrues between the period's unadjusted dates, and the coupon is paid on its adjusted end date.
     * This will be called from the constructors of the subclasses.
     *
     * @param accrualRateArg   The interest accrual rate for the coupon payment.
     * @param period        The period over which the interest accrues.
     * @param exCouponDateArg  The ex-coupon date for the coupon payment if one exists.
     */
    protected AbstractCoupon(final R accrualRateArg, final SchedulePeriod period,
        final Optional<LocalDate> exCouponDateArg) {
        this(accrualRateArg, period, exCouponDateArg, accrualRateArg.getBasis().getDayCount(), false);
    }

    /**
     * The fields constructor for a coupon of a schedule period with an accrual day count of its own, by which its
     * accrued interest is counted; otherwise as {@link #AbstractCoupon(InterestRate, SchedulePeriod, Optional)}.
     *
     * @param accrualRateArg     The interest accrual rate for the coupon payment.
     * @param period             The period over which the interest accrues.
     * @param exCouponDateArg    The ex-coupon date for the coupon payment if one exists.
     * @param accrualDayCountArg The day count by which the coupon's accrued interest is counted.
     * @throws NullPointerException if {@code accrualDayCountArg} is {@code null}.
     */
    protected AbstractCoupon(final R accrualRateArg, final SchedulePeriod period,
        final Optional<LocalDate> exCouponDateArg, final DayCount accrualDayCountArg) {
        this(accrualRateArg, period, exCouponDateArg, Objects.requireNonNull(accrualDayCountArg, "accrualDayCount"),
            true);
    }

    private AbstractCoupon(final R accrualRateArg, final SchedulePeriod period,
        final Optional<LocalDate> exCouponDateArg, final DayCount accrualDayCountArg, final boolean ownArg) {
        this.accrualDayCount = accrualDayCountArg;
        this.ownAccrualDayCount = ownArg;
        this.regular = period.isRegular();
        this.periodMonths = roundedMonths(period.getStartDate(), period.getEndDate());
        this.accrualRate = accrualRateArg;
        this.startDate = period.getStartDate();
        this.endDate = period.getEndDate();
        this.paymentDate = period.getAdjustedEndDate();
        this.refStartDate = period.getRefStartDate();
        this.refEndDate = period.getRefEndDate();
        this.exCouponDate = exCouponDateArg;
        this.periodFraction = accrualRateArg.getBasis().getDayCount()
            .yearFraction(startDate, endDate, refStartDate, refEndDate, endDate);
    }

    /**
     * The fields constructor for the {@code AbstractCoupon} class. The coupon period is its own regular (reference)
     * period, and it is paid on its end date. This will be called from the constructors of the subclasses.
     *
     * @param accrualRateArg   The interest accrual rate for the coupon payment.
     * @param startDateArg  The date that the interest starts accruing.
     * @param endDateArg    The date that the interest stops accruing.
     * @param exCouponDateArg  The ex-coupon date for the coupon payment if one exists.
     */
    protected AbstractCoupon(final R accrualRateArg, final LocalDate startDateArg, final LocalDate endDateArg,
            final Optional<LocalDate> exCouponDateArg) {
        this(accrualRateArg, startDateArg, endDateArg, exCouponDateArg, accrualRateArg.getBasis().getDayCount(),
            false);
    }

    /**
     * The fields constructor for a coupon of a date range paid on a date of its own, such as its end date adjusted to
     * a business day; otherwise as {@link #AbstractCoupon(InterestRate, LocalDate, LocalDate, Optional)}. Interest
     * accrues between the start and end dates, and the coupon's scheduled date is its end date.
     *
     * @param accrualRateArg   The interest accrual rate for the coupon payment.
     * @param startDateArg     The date that the interest starts accruing.
     * @param endDateArg       The date that the interest stops accruing.
     * @param paymentDateArg   The date that the coupon is paid.
     * @param exCouponDateArg  The ex-coupon date for the coupon payment if one exists.
     * @throws NullPointerException if {@code paymentDateArg} is {@code null}.
     */
    protected AbstractCoupon(final R accrualRateArg, final LocalDate startDateArg, final LocalDate endDateArg,
            final LocalDate paymentDateArg, final Optional<LocalDate> exCouponDateArg) {
        this(accrualRateArg, startDateArg, endDateArg, Objects.requireNonNull(paymentDateArg, "paymentDate"),
            exCouponDateArg, accrualRateArg.getBasis().getDayCount(), false);
    }

    /**
     * The fields constructor for a coupon of a date range with an accrual day count of its own, by which its accrued
     * interest is counted; otherwise as {@link #AbstractCoupon(InterestRate, LocalDate, LocalDate, Optional)}. The
     * coupon is not a regular coupon period of a schedule.
     *
     * @param accrualRateArg     The interest accrual rate for the coupon payment.
     * @param startDateArg       The date that the interest starts accruing.
     * @param endDateArg         The date that the interest stops accruing.
     * @param exCouponDateArg    The ex-coupon date for the coupon payment if one exists.
     * @param accrualDayCountArg The day count by which the coupon's accrued interest is counted.
     * @throws NullPointerException if {@code accrualDayCountArg} is {@code null}.
     */
    protected AbstractCoupon(final R accrualRateArg, final LocalDate startDateArg, final LocalDate endDateArg,
            final Optional<LocalDate> exCouponDateArg, final DayCount accrualDayCountArg) {
        this(accrualRateArg, startDateArg, endDateArg, exCouponDateArg,
            Objects.requireNonNull(accrualDayCountArg, "accrualDayCount"), true);
    }

    private AbstractCoupon(final R accrualRateArg, final LocalDate startDateArg, final LocalDate endDateArg,
            final Optional<LocalDate> exCouponDateArg, final DayCount accrualDayCountArg, final boolean ownArg) {
        this(accrualRateArg, startDateArg, endDateArg, endDateArg, exCouponDateArg, accrualDayCountArg, ownArg);
    }

    private AbstractCoupon(final R accrualRateArg, final LocalDate startDateArg, final LocalDate endDateArg,
            final LocalDate paymentDateArg, final Optional<LocalDate> exCouponDateArg,
            final DayCount accrualDayCountArg, final boolean ownArg) {
        this.accrualDayCount = accrualDayCountArg;
        this.ownAccrualDayCount = ownArg;
        this.regular = false;
        this.periodMonths = 0;
        this.accrualRate = accrualRateArg;
        this.startDate = startDateArg;
        this.endDate = endDateArg;
        this.paymentDate = paymentDateArg;
        this.refStartDate = startDateArg;
        this.refEndDate = endDateArg;
        this.exCouponDate = exCouponDateArg;
        this.periodFraction = accrualRateArg.getBasis().getDayCount()
            .yearFraction(startDateArg, endDateArg, startDateArg, endDateArg, endDateArg);
    }

    /**
     * Gets the date that the coupon will be paid: the end of the interest accrual period, adjusted to a business day.
     *
     * @return The date of the coupon payment.
     */
    @Override
    public final LocalDate getDate() {
        return paymentDate;
    }

    /**
     * Gets the interest accrual rate used to calculate the coupon payment.
     *
     * @return the interest accrual rate. This will be a subclass of {@link InterestRate}.
     * @see InterestRate
     */
    public final R getAccrualRate() {
        return accrualRate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean hasExCouponDate() {
        return exCouponDate.isPresent();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final LocalDate getExCouponDate() {
        return exCouponDate.orElse(endDate);
    }

    /**
     * Gets the date that the interest for the coupon payment starts accruing.
     *
     * @return The start of the interest accrual for the coupon payment.
     */
    @Override
    public LocalDate getAccrualStartDate() {
        return startDate;
    }

    /**
     * Gets the date that the interest for the coupon payment stops accruing.
     *
     * @return The end of the interest accrual for the coupon payment.
     */
    @Override
    public LocalDate getAccrualEndDate() {
        return endDate;
    }

    /**
     * Gets the day count by which the coupon's accrued interest is counted: the one it was given, or the day count of
     * its accrual rate's basis.
     *
     * @return The accrual day count.
     */
    public final DayCount getAccrualDayCount() {
        return accrualDayCount;
    }

    /**
     * Whether the coupon was given an accrual day count of its own, rather than taking its amount's.
     *
     * @return {@code true} if an accrual day count was given.
     */
    protected final boolean hasOwnAccrualDayCount() {
        return ownAccrualDayCount;
    }

    /**
     * Whether the coupon is a regular period of its schedule; a coupon of a date range is not.
     *
     * @return {@code true} for a regular period.
     */
    protected final boolean isRegular() {
        return regular;
    }

    /**
     * The length of the coupon's period in whole months, rounded to the nearest month (a remainder of 15 days or more
     * rounds up), so that a regular period's months give the coupon frequency M = 12 / months. It is zero for a
     * coupon of a date range, and for a period shorter than half a month.
     *
     * @return The months.
     */
    protected final long getPeriodMonths() {
        return periodMonths;
    }

    /**
     * The year fraction by the accrual day count from the accrual start date to a date, measured against the
     * coupon's reference period.
     *
     * @param date The date.
     * @return The year fraction.
     */
    protected final double accrualFraction(final LocalDate date) {
        return accrualDayCount.yearFraction(startDate, date, refStartDate, refEndDate, endDate);
    }

    /**
     * Gets the year fraction for the time between the start and end date of the coupon period.
     * <p>
     * A subclass may override it to give its own fraction. {@link FixedCoupon}'s constructors read it to find the
     * coupon's amount, so an override runs during construction, before the subclass's own fields are set: it may use
     * only what this class's constructor has set.
     *
     * @return The year fraction for the coupon period.
     */
    protected double getPeriodFraction() {
        return periodFraction;
    }

    /**
     * Calculates the share of the coupon period's interest that has accrued by the settlement date: the year
     * fraction from the accrual start date to the settlement date over the year fraction of the whole period, each
     * by the coupon's day count and measured against its reference period. Under Actual/Actual (ICMA), a part of a
     * regular period is its share by actual days, and a part of a long stub is measured against the regular periods
     * it covers (ICMA Rule 251.3).
     *
     * @param settleDate The date the bond trade settles.
     * @return The share of the period's interest accrued by the settlement date, from 0 to 1.
     */
    protected double accruedPeriodFraction(final LocalDate settleDate) {
        if (settleDate.isBefore(startDate) || settleDate.isAfter(endDate) || periodFraction == 0.0) {
            return 0.0;
        }
        DayCount dayCount = getAccrualRate().getBasis().getDayCount();
        return dayCount.yearFraction(startDate, settleDate, refStartDate, refEndDate, endDate) / periodFraction;
    }

    private static long roundedMonths(final LocalDate start, final LocalDate end) {
        final long months = ChronoUnit.MONTHS.between(start, end);
        final long remainder = ChronoUnit.DAYS.between(start.plusMonths(months), end);
        return months + (remainder >= HALF_MONTH_DAYS ? 1 : 0);
    }
}
