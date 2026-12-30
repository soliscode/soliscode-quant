/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;

import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.schedule.SchedulePeriod;

/**
 * The cashflow that results from the payment of a coupon based upon a floating coupon rate.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see Cashflow
 */
public class FloatingCoupon extends AbstractCoupon<FloatingRate> implements FloatingInterestPayment {

    private final Symbol<RatePath> benchmarkKey;

    /**
     * Construct a floating coupon payment for a schedule period.
     * @param accrualRate  The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period       The period over which the coupon interest accrues.
     */
    public FloatingCoupon(final FloatingRate accrualRate, final SchedulePeriod period) {
        this(accrualRate, period, Optional.empty());
    }

    /**
     * Construct a fixed coupon payment for a schedule period with an optional ex-coupon date.
     * @param accrualRate  The rate that the coupon interest accrues (i.e. coupon rate).
     * @param period       The period over which the coupon interest accrues.
     * @param exCouponDate The ex-coupon date if there is one.
     */
    public FloatingCoupon(final FloatingRate accrualRate, final SchedulePeriod period,
            final Optional<LocalDate> exCouponDate) {
        super(accrualRate, period, exCouponDate);
        this.benchmarkKey = Symbol.of(accrualRate.getBenchmarkSymbol(), RatePath.class);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final double getCashAmount(final RatePath benchmarkRatePath, final double notional) {
        FixedRate averageRate = getAccrualRate().toAverageFixedRate(benchmarkRatePath, getAccrualStartDate(),
                getAccrualEndDate());
        return notional * averageRate.accrualFactor(getPeriodFraction());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double accruedInterest(final LocalDate settleDate, final RatePath benchmarkRatePath,
            final double notional) {
        FixedRate averageRate = getAccrualRate().toAverageFixedRate(benchmarkRatePath, getAccrualStartDate(),
                getAccrualEndDate());
        // The rate accrues over the year fraction to the settlement date, not the share of the period accrued.
        double accruedYears = accruedPeriodFraction(settleDate) * getPeriodFraction();
        return notional * averageRate.accrualFactor(accruedYears);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Symbol<RatePath> getBenchmarkRateSymbol() {
        return benchmarkKey;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<Symbol<?>> getScenarioSymbols() {
        return Collections.singletonList(benchmarkKey);
    }

    /** {@inheritDoc} A floating coupon is limited where its rate has a cap or a floor. */
    @Override
    public boolean isLimited() {
        return getAccrualRate().getRateCap().isPresent() || getAccrualRate().getRateFloor().isPresent();
    }
}
