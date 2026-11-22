/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import com.soliscode.quant.model.Scenario;

/**
 * This is the interface for all principal payment cashflow classes.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface PrincipalPayment extends Cashflow {

    /**
     * Gets the notional amount reduced by this principal payment. This amount could be different from the cash
     * amount for payments that result from the exercise of an option, depending on the options price.
     * @param scenario The market scenario to use.
     * @param notional The remaining notional amount at the time of the cashflow.
     * @return the notional amount reduced by this principal payment.
     */
    @Override
    double getNotionalAmount(Scenario scenario, double notional);

    /**
     * {@inheritDoc}
     * @return {@code true} for all principal payments.
     */
    @Override
    default boolean isPrincipal() {
        return true;
    }

    /**
     * {@inheritDoc}
     * @return {@code false} for all principal payments.
     */
    @Override
    default boolean isInterest() {
        return false;
    }
}
