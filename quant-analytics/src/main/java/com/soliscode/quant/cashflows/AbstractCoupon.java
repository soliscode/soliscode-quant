package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRate;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The implementation base class for cashflow classes that implement the
 * {@link FixedRate} and {@link FloatingRate} interfaces.
 *
 * @param <R> The subclass of {@link InterestRate} to use to represent the interest accrual rate.
 * @author evanbergstrom
 * @since 1.0.0
 * @see InterestRate
 * @see InterestPayment
 */
public abstract class AbstractCoupon<R extends InterestRate> implements InterestPayment {

    private final R accrualRate;
    private final LocalDate startDate;
    private final LocalDate endDate;
    private final Optional<LocalDate> exCouponDate;
    private final double periodFraction;

    /**
     * The fields constructor for the `AbstractCoupon` class. This version allows the use of a
     * {@link SchedulePeriod} instead of a start and end date for convenience when constructing periodic cashflows.
     * This will be called from the constructors of the subclasses.
     *
     * @param accrualRateArg   The interest accrual rate for the coupon payment.
     * @param period        The period over which the interest accrues.
     * @param exCouponDateArg  The ex-coupon date for the coupon payment if one exists.
     */
    protected AbstractCoupon(final R accrualRateArg, final SchedulePeriod period,
        final Optional<LocalDate> exCouponDateArg) {
        this.accrualRate = accrualRateArg;
        this.startDate = period.getStartDate();
        this.endDate = period.getEndDate();
        this.exCouponDate = exCouponDateArg;
        this.periodFraction = period.periodFraction(accrualRateArg.getBasis().getDayCount())
            * accrualRateArg.getBasis().getFrequency().getYearFraction();
    }

    /**
     * The fields constructor for the {@code AbstractCoupon} class. This will be called from the constructors of the
     * subclasses.
     *
     * @param accrualRateArg   The interest accrual rate for the coupon payment.
     * @param startDateArg  The date that the interest starts accruing.
     * @param endDateArg    The date that the interest stops accruing.
     * @param exCouponDateArg  The ex-coupon date for the coupon payment if one exists.
     */
    protected AbstractCoupon(final R accrualRateArg, final LocalDate startDateArg, final LocalDate endDateArg,
            final Optional<LocalDate> exCouponDateArg) {
        this.accrualRate = accrualRateArg;
        this.startDate = startDateArg;
        this.endDate = endDateArg;
        this.exCouponDate = exCouponDateArg;
        this.periodFraction = accrualRateArg.getBasis().getDayCount().yearFraction(startDateArg, endDateArg);
    }

    /**
     * Gets the date that the coupon will be paid. This is the end of the interest accrual period.
     *
     * @return The date of the coupon payment.
     */
    @Override
    public final LocalDate getDate() {
        return endDate;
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
     * Gets the year fraction for the time between the start and end date of the coupon period.
     *
     * @return The year fraction for the coupon period.
     */
    protected double getPeriodFraction() {
        return periodFraction;
    }

    /**
     * Calculates the fractional number of years between the accrual start date and the settlement date.
     *
     * @param settleDate The date the bond trade settles.
     * @return The fractional number of years that the interest accrues until the settlement date.
     */
    protected double accruedPeriodFraction(final LocalDate settleDate) {
        if (settleDate.isBefore(startDate) || settleDate.isAfter(endDate)) {
            return 0.0;
        }
        DayCount dayCount = getAccrualRate().getBasis().getDayCount();
        double accruedDays = dayCount.daysBetween(getAccrualStartDate(), settleDate);
        double periodDays = dayCount.daysBetween(getAccrualStartDate(), getAccrualEndDate());
        return accruedDays / periodDays;
    }
}
