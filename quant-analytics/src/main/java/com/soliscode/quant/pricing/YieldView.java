/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;

import com.soliscode.quant.model.Scenario;

/// How an instrument is quoted where its price and yield are not of its money cash flows (F-002 requirements R-30,
/// design section 5): for a settlement date, the cash flows its yield discounts, the accrued interest its clean price
/// leaves out, and the money that one unit of the quote is worth. An index-linked bond quoted at a real price has the
/// real cash flows and a unit of the index ratio, for one; a bond whose market's formula counts accrued interest
/// otherwise than it is paid has its own cash flows and the formula's accrued interest.
///
/// The engine asks it once for a call. It should be a pure function of its arguments.
///
/// @see PricingTerms.Builder#setYieldView(YieldView)
@FunctionalInterface
public interface YieldView {

    /// Returns what the quote is of, at a settlement date.
    ///
    /// @param settleDate the settlement date.
    /// @param scenario   the scenario, which an index is read from.
    /// @return the view.
    /// @throws IllegalArgumentException if there is no quote for the date.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has not what the view needs.
    YieldFlows at(LocalDate settleDate, Scenario scenario);
}
