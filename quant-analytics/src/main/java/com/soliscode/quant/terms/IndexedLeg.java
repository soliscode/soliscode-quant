/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Objects;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.model.Scenario;

/// The real side of an index-linked leg: its cash flows before indexation, and the ratios that make them money (F-002
/// design section 2.4). A quotation of a real price is made from it.
///
/// @param realCashflows the cash flows as if the index stayed at its base.
/// @param indexation    how the payments follow the index.
public record IndexedLeg(CashflowSchedule realCashflows, IndexationTerms indexation) {

    /// Checks the parts.
    ///
    /// @param realCashflows the cash flows as if the index stayed at its base.
    /// @param indexation    how the payments follow the index.
    /// @throws NullPointerException if an argument is `null`.
    public IndexedLeg {
        Objects.requireNonNull(realCashflows, "realCashflows");
        Objects.requireNonNull(indexation, "indexation");
    }

    /// Returns the index ratio for a settlement on a day. Under the ratchet it is measured from the highest level on a
    /// coupon date up to that day, the day included, and is below 1 where the index has not reached that level: the
    /// decree of Italy's Ministry of Economy and Finance for the BTP Italia puts a floor under the ratio of a coupon's
    /// date alone (Art. 4).
    ///
    /// Under the ratchet a coupon counts from its scheduled date. With [IndexDate#PAYMENT] it does so at the level of
    /// the day it is paid, which may be after the settlement.
    ///
    /// @param settleDate the settlement date.
    /// @param scenario   the scenario that the index is read from.
    /// @return the ratio.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has not a level that it needs.
    /// @throws IllegalArgumentException naming `base` or `reference` if a level that it needs is not positive and
    ///         finite, or `rounding` if the ratio is not once rounded.
    public double settlementRatio(final LocalDate settleDate, final Scenario scenario) {
        Objects.requireNonNull(settleDate, "settleDate");
        return ratio().ofSettlement(settleDate, Objects.requireNonNull(scenario, "scenario"));
    }

    /// Returns the index ratio of a payment on a day that is not one of the leg's own, such as an option's. It is
    /// [#settlementRatio(LocalDate, Scenario)] but where the reference has another level for a payment than for a
    /// settlement ([IndexReference#settlementLevel]).
    ///
    /// @param date     the day.
    /// @param scenario the scenario that the index is read from.
    /// @return the ratio.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has not a level that it needs.
    /// @throws IllegalArgumentException naming `base` or `reference` if a level that it needs is not positive and
    ///         finite, or `rounding` if the ratio is not once rounded.
    public double paymentRatio(final LocalDate date, final Scenario scenario) {
        Objects.requireNonNull(date, "date");
        return ratio().ofPayment(date, Objects.requireNonNull(scenario, "scenario"));
    }

    /// Returns what an option's exercise price, which is for the real notional, is multiplied by on a day to be money:
    /// [#paymentRatio(LocalDate, Scenario)], and at least 1 under the ratchet, whose holder is never repaid below par.
    /// [DeflationFloor#PRINCIPAL] puts no floor under it, since the terms that have that floor give it at the maturity.
    /// No index-linked bond that was read has a call, so both are this library's own rules.
    ///
    /// A [Quotation] of your own whose view is of the money cash flows gives it to the view
    /// ([com.soliscode.quant.pricing.YieldFlows#withExerciseScale]).
    ///
    /// @param date     the exercise date.
    /// @param scenario the scenario that the index is read from.
    /// @return the scale.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has not a level that it needs.
    /// @throws IllegalArgumentException naming `base` or `reference` if a level that it needs is not positive and
    ///         finite, or `rounding` if the ratio is not once rounded.
    public double exerciseScale(final LocalDate date, final Scenario scenario) {
        final double ratio = paymentRatio(date, scenario);
        return IndexRatio.isRatchet(indexation) ? Math.max(ratio, 1.0) : ratio;
    }

    /// The ratio of the interest accrued to a day.
    double accrualRatio(final LocalDate settleDate, final LocalDate couponDate, final Scenario scenario) {
        return ratio().ofAccrued(settleDate, couponDate, scenario);
    }

    private IndexRatio ratio() {
        return IndexRatio.of(indexation, realCashflows);
    }
}
