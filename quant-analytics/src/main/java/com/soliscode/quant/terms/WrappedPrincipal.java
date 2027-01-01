/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Collection;

import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/// A principal payment that answers as another does, but for what an implementation changes.
interface WrappedPrincipal extends PrincipalPayment {

    /// The payment that answers.
    PrincipalPayment payment();

    @Override
    default LocalDate getDate() {
        return payment().getDate();
    }

    @Override
    default LocalDate getScheduledDate() {
        return payment().getScheduledDate();
    }

    @Override
    default double getCashAmount(final Scenario scenario, final double notional) {
        return payment().getCashAmount(scenario, notional);
    }

    @Override
    default double getNotionalAmount(final Scenario scenario, final double notional) {
        return payment().getNotionalAmount(scenario, notional);
    }

    @Override
    default boolean isFinalRedemption() {
        return payment().isFinalRedemption();
    }

    @Override
    default double getIndexUplift(final Scenario scenario, final double notional) {
        return payment().getIndexUplift(scenario, notional);
    }

    @Override
    default boolean isCertain() {
        return payment().isCertain();
    }

    @Override
    default boolean isCertainBeforeUplift() {
        return payment().isCertainBeforeUplift();
    }

    @Override
    default boolean isLimited() {
        return payment().isLimited();
    }

    @Override
    default Collection<Symbol<?>> getScenarioSymbols() {
        return payment().getScenarioSymbols();
    }
}
