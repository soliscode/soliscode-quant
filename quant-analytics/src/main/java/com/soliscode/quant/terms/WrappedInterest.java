/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Collection;

import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/// An interest payment that answers as another does, but for what an implementation changes. The amount
/// taken off from an ex-coupon date is not passed on: it is this payment's own, less its uplift.
/// An implementation that changes the accrued interest overrides it too.
interface WrappedInterest extends InterestPayment {

    /// The payment that answers.
    InterestPayment payment();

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
    default double accruedInterest(final Scenario scenario, final LocalDate settleDate, final double notional) {
        return payment().accruedInterest(scenario, settleDate, notional);
    }

    @Override
    default boolean hasExCouponDate() {
        return payment().hasExCouponDate();
    }

    @Override
    default LocalDate getExCouponDate() {
        return payment().getExCouponDate();
    }

    @Override
    default LocalDate getAccrualStartDate() {
        return payment().getAccrualStartDate();
    }

    @Override
    default LocalDate getAccrualEndDate() {
        return payment().getAccrualEndDate();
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
