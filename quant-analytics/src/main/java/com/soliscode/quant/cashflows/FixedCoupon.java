package com.soliscode.quant.cashflows;

import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.schedule.SchedulePeriod;

import java.time.LocalDate;
import java.util.Optional;

/**
 * The cashflow that results from the payment of a coupon based upon a fixed coupon rate.
 * @author evanbergstrom
 * @since 1.0.0
 * @see Cashflow
 */
public class FixedCoupon extends AbstractCoupon<FixedRate> implements FixedInterestPayment {

    /**
     * Construct a fixed coupon payment for a schedule period.
     * @param accrualRate  The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period       The period over which the coupon interest accrues.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period) {
        this(accrualRate, period, Optional.empty());
    }

    /**
     * Construct a fixed coupon payment for a schedule period with an optional ex-coupon date.
     * @param accrualRate  The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period       The period over which the coupon interest accrues.
     * @param exCouponDate The ex-coupon date if there is one.
     */
    public FixedCoupon(final FixedRate accrualRate, final SchedulePeriod period,
            final Optional<LocalDate> exCouponDate) {
        super(accrualRate, period, exCouponDate);
    }

    /**
     * Construct a fixed coupon payment for a date range.
     * @param accrualRate   The rate that the coupon interest accrues (i.e. coupon rate).
     * @param startDate     The start date for the coupon period.
     * @param endDate       The end date for the coupon period.
     */
    public FixedCoupon(final FixedRate accrualRate, final LocalDate startDate, final LocalDate endDate) {
        super(accrualRate, startDate, endDate, Optional.empty());
    }

    /**
     * {@inheritDoc}
     * <p>
     * Fixed interest payments do not depend on the market scenario, so the {@code Scenario} parameter will be
     * ignored.
     */
    @Override
    public final double getCashAmount(final double notional) {
        return notional * getAccrualRate().accrualFactor(getPeriodFraction());
    }

    @Override
    public final double accruedInterest(final LocalDate settleDate, final double notional) {
        return getCashAmount(notional) * accruedPeriodFraction(settleDate);
    }
}
