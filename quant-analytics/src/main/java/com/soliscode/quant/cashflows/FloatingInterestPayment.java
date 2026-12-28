/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;

import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/**
 * Interface for an interest payment cashflow that is based upon a floating rate of accrual.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface FloatingInterestPayment extends InterestPayment {

    /**
     * Gets the amount of cash interest paid by the cashflow.
     * @param benchmarkRatePath The benchmark rate that the accrual rate floats on.
     * @param notional The notional amount during the payment period.
     * @return the amount of the cashflow.
     */
    double getCashAmount(RatePath benchmarkRatePath, double notional);

    /**
     * Gets the amount of cash interest paid by the cashflow.
     * @param scenario The market scenario to use. This must have a facto for the benchmark rate identified
     *                 by the {@link #getBenchmarkRateSymbol()} method.
     * @param notional The notional amount during the payment period.
     * @return the amount of the cashflow.
     */
    @Override
    default double getCashAmount(final Scenario scenario, final double notional) {
        return getCashAmount(scenario.requireFactor(getBenchmarkRateSymbol()), notional);
    }

    /**
     * Calculate the interest accrued from the start of the period to the settlement date, whether or not the coupon
     * is ex-coupon at that date. The purchaser owes it to the seller before the ex-coupon date; from that date the
     * accrued interest of the instrument takes the coupon off it.
     * @param settleDate        The settlement date.
     * @param benchmarkRatePath The benchmark rate that the accrual rate floats on.
     * @param notional          amount the payment is based upon.
     * @return The accrued interest.
     */
    double accruedInterest(LocalDate settleDate, RatePath benchmarkRatePath, double notional);

    /**
     * Calculate the interest accrued from the start of the period to the settlement date, whether or not the coupon
     * is ex-coupon at that date. The purchaser owes it to the seller before the ex-coupon date; from that date the
     * accrued interest of the instrument takes the coupon off it.
     * @param scenario    The market scenario to use. This must have a facto for the benchmark rate identified
     *                    by the {@link #getBenchmarkRateSymbol()} method.
     * @param settleDate  The settlement date.
     * @param notional    amount the payment is based upon.
     * @return The accrued interest.
     */
    @Override
    default double accruedInterest(final Scenario scenario, final LocalDate settleDate, final double notional) {
        return accruedInterest(settleDate, scenario.requireFactor(getBenchmarkRateSymbol()), notional);
    }

    /**
     * Gets the kay that identifies the benchmark rate that is used to calculate the interest rate.
     * @return the key for the benchmark rate.
     */
    Symbol<RatePath> getBenchmarkRateSymbol();

    /**
     * {@inheritDoc}
     * Floating interest payment are not certain (i.e. they are dependent on market conditions).
     */
    @Override
    default boolean isCertain() {
        return false;
    }
}
