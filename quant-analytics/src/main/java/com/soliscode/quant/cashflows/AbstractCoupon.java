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
    private final LocalDate paymentDate;
    private final LocalDate refStartDate;
    private final LocalDate refEndDate;
    private final Optional<LocalDate> exCouponDate;
    private final double periodFraction;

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
        this.accrualRate = accrualRateArg;
        this.startDate = startDateArg;
        this.endDate = endDateArg;
        this.paymentDate = endDateArg;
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
     * Gets the year fraction for the time between the start and end date of the coupon period.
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
}
