/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;

import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/**
 * Interface for an interest payment cashflow that is based upon a fixed rate of accrual.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface FixedInterestPayment extends InterestPayment {

    /**
     * Gets the amount of cash interest paid by the cashflow.
     * @param notional The notional amount during the payment period.
     * @return the amount of the cashflow.
     */
    double getCashAmount(double notional);

    /**
     * {@inheritDoc}
     * <p>
     * Fixed interest payments do not depend on the market scenario, so the {@code Scenario} parameter will be
     * ignored.
     */
    @Override
    default double getCashAmount(final Scenario scenario, final double notional) {
        return getCashAmount(notional);
    }

    /**
     * Calculate the accrued interest that is owed to the seller of an instrument by the
     * purchaser at the settlement date.
     * @param settleDate The settlement date.
     * @param notional   The notional amount during the payment period.
     * @return The accrued interest.
     */
    double accruedInterest(LocalDate settleDate, double notional);

    /**
     * {@inheritDoc}
     * <p>
     * Fixed interest payments do not depend on the market scenario, so the {@code Scenario} parameter will be
     * ignored.
     */
    @Override
    default double accruedInterest(final Scenario scenario, final LocalDate settleDate, final double notional) {
        return accruedInterest(settleDate, notional);
    }

    /**
     * {@inheritDoc}
     * Fixed interest payments are certain (i.e. not dependent on market conditions).
     */
    @Override
    default boolean isCertain() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Fixed cashflows do not depend on the market scenario, so this will return an empty collection.
     * @return an empty collection.
     */
    @Override
    default Collection<Symbol<?>> getScenarioSymbols() {
        return Collections.emptyList();
    }
}
