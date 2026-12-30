/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.rate.InterestRateBasis;

/// What a [YieldView] gives for one settlement date (F-002 design section 5). With V(y) the present value of the
/// cash flows at the yield y, A_v the accrued interest, u the unit and A the accrued interest in money
/// ([PricingTerms#accruedInterest]):
/// - a clean price is Q = V(y) &minus; A_v, and the present value in money is u&middot;Q + A;
/// - a dirty price is Q = V(y), and the present value in money is u&middot;Q.
///
/// Build one with [#of(CashflowSchedule, double)] and the `with` methods.
///
/// @param cashflows       the cash flows that the yield discounts.
/// @param accruedInterest the accrued interest that a clean price leaves out, in the quote's unit.
/// @param unit            the money that one unit of the quote is worth, u.
/// @param exerciseScale   what an option's exercise price is multiplied by at an exercise date on the yield's walk,
///                        positive and finite where the walk reads it.
/// @param basis           the yield basis in place of the terms', or empty for the terms'.
/// @param referenceRate   the rate that a margin is measured from, or NaN for none.
/// @param notionalScale   the instrument's own notional for one of the notional of these cash flows, where they are of
///                        a part of it that is outstanding. An option is asked in the instrument's own notional.
public record YieldFlows(CashflowSchedule cashflows, double accruedInterest, double unit,
        PricingTerms.DateAmount exerciseScale, Optional<InterestRateBasis> basis, double referenceRate,
        double notionalScale) {

    /// Checks the components.
    ///
    /// @param cashflows       the cash flows that the yield discounts.
    /// @param accruedInterest the accrued interest that a clean price leaves out, in the quote's unit.
    /// @param unit            the money that one unit of the quote is worth.
    /// @param exerciseScale   what an option's exercise price is multiplied by at an exercise date.
    /// @param basis           the yield basis in place of the terms', or empty.
    /// @param referenceRate   the rate that a margin is measured from, or NaN.
    /// @param notionalScale   the instrument's own notional for one of the notional of these cash flows.
    /// @throws NullPointerException if a component is `null`.
    /// @throws IllegalArgumentException naming `accruedInterest` if it is not finite, `unit` or `notionalScale` if it
    ///         is not positive and finite, or `referenceRate` if it is infinite.
    public YieldFlows {
        Objects.requireNonNull(cashflows, "cashflows");
        Objects.requireNonNull(exerciseScale, "exerciseScale");
        Objects.requireNonNull(basis, "basis");
        if (!Double.isFinite(accruedInterest)) {
            throw new IllegalArgumentException("accruedInterest must be finite: " + accruedInterest);
        }
        if (!(unit > 0.0) || Double.isInfinite(unit)) {
            throw new IllegalArgumentException("unit must be positive and finite: " + unit);
        }
        if (Double.isInfinite(referenceRate)) {
            throw new IllegalArgumentException("referenceRate must be finite, or NaN for none: " + referenceRate);
        }
        if (!(notionalScale > 0.0) || Double.isInfinite(notionalScale)) {
            throw new IllegalArgumentException("notionalScale must be positive and finite: " + notionalScale);
        }
    }

    /// Returns a view with a unit of 1, an exercise scale of 1 at every date, no basis, no reference rate and a
    /// notional scale of 1.
    ///
    /// @param cashflows       the cash flows that the yield discounts.
    /// @param accruedInterest the accrued interest that a clean price leaves out.
    /// @return the view.
    /// @throws NullPointerException if `cashflows` is `null`.
    /// @throws IllegalArgumentException if `accruedInterest` is not finite.
    public static YieldFlows of(final CashflowSchedule cashflows, final double accruedInterest) {
        return new YieldFlows(cashflows, accruedInterest, 1.0, (date, scenario) -> 1.0, Optional.empty(), Double.NaN,
                1.0);
    }

    /// Returns this view with another unit.
    ///
    /// @param newUnit the money that one unit of the quote is worth.
    /// @return the view.
    /// @throws IllegalArgumentException if `newUnit` is not positive and finite.
    public YieldFlows withUnit(final double newUnit) {
        return new YieldFlows(cashflows, accruedInterest, newUnit, exerciseScale, basis, referenceRate,
                notionalScale);
    }

    /// Returns this view with another exercise scale.
    ///
    /// @param newScale what an option's exercise price is multiplied by at an exercise date.
    /// @return the view.
    /// @throws NullPointerException if `newScale` is `null`.
    public YieldFlows withExerciseScale(final PricingTerms.DateAmount newScale) {
        return new YieldFlows(cashflows, accruedInterest, unit, newScale, basis, referenceRate, notionalScale);
    }

    /// Returns this view with one exercise scale for every date.
    ///
    /// @param newScale what an option's exercise price is multiplied by.
    /// @return the view.
    public YieldFlows withExerciseScale(final double newScale) {
        return withExerciseScale((date, scenario) -> newScale);
    }

    /// Returns this view with a yield basis in place of the terms'.
    ///
    /// @param newBasis the yield basis.
    /// @return the view.
    /// @throws NullPointerException if `newBasis` is `null`.
    public YieldFlows withBasis(final InterestRateBasis newBasis) {
        return new YieldFlows(cashflows, accruedInterest, unit, exerciseScale, Optional.of(newBasis), referenceRate,
                notionalScale);
    }

    /// Returns this view with a rate that a margin is measured from.
    ///
    /// @param newRate the rate, or NaN for none.
    /// @return the view.
    /// @throws IllegalArgumentException if `newRate` is infinite.
    public YieldFlows withReferenceRate(final double newRate) {
        return new YieldFlows(cashflows, accruedInterest, unit, exerciseScale, basis, newRate, notionalScale);
    }

    /// Returns this view with another notional scale. Where the cash flows are what is outstanding of an instrument,
    /// divided by the share s that it is of the original notional, the scale is s: an option whose amount is of the
    /// instrument's own notional, such as a partial call, then redeems what it does of the instrument.
    ///
    /// @param newNotionalScale the instrument's own notional for one of the notional of these cash flows.
    /// @return the view.
    /// @throws IllegalArgumentException if `newNotionalScale` is not positive and finite.
    public YieldFlows withNotionalScale(final double newNotionalScale) {
        return new YieldFlows(cashflows, accruedInterest, unit, exerciseScale, basis, referenceRate, newNotionalScale);
    }
}
