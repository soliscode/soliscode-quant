/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Collection;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/// A cash flow of a swap's leg as the engine sees it (F-002 design section 8.2): its amount on what is outstanding of
/// the leg, positive if the holder receives it. It repays none of the swap's own notional, since the swap has none.
///
/// Its scheduled date is its payment date: a party to a swap is owed a payment until it is made, and not only until its
/// period ends.
///
/// @param cashflow    the leg's cash flow.
/// @param outstanding what is outstanding of the leg before it.
/// @param sign        1 if the holder receives it, and −1 if the holder pays it.
record SignedCashflow(Cashflow cashflow, double outstanding, double sign) implements Cashflow {

    @Override
    public LocalDate getDate() {
        return cashflow.getDate();
    }

    @Override
    public double getCashAmount(final Scenario scenario, final double notional) {
        return sign * cashflow.getCashAmount(scenario, outstanding);
    }

    @Override
    public double getNotionalAmount(final Scenario scenario, final double notional) {
        return 0.0;
    }

    @Override
    public boolean isPrincipal() {
        return false;
    }

    @Override
    public boolean isInterest() {
        return cashflow.isInterest();
    }

    @Override
    public boolean isCertain() {
        return cashflow.isCertain();
    }

    @Override
    public boolean isLimited() {
        return cashflow.isLimited();
    }

    @Override
    public Collection<Symbol<?>> getScenarioSymbols() {
        return cashflow.getScenarioSymbols();
    }
}
