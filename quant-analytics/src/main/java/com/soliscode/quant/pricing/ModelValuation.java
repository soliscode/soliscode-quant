/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// A [ValuationModel] prepared for one instrument at one settlement (F-001 design sections 6 and 19.5): it values the
/// instrument at a spread. It is immutable and safe to share.
///
/// The engine solves the model's spread from a present value. Where the valuation has a derivative
/// ([#hasDerivative()]) and the solver's method is Newton with bisection, it solves by Newton on
/// [#presentValue(double, double\[\])], with no allocation; otherwise by Brent's method on [#presentValue(double)].
public interface ModelValuation {

    /// Returns the present value at a spread.
    ///
    /// @param spread the spread.
    /// @return the present value at settlement.
    double presentValue(double spread);

    /// Returns whether [#presentValue(double, double\[\])] gives the derivative in the spread. By default it does
    /// not.
    ///
    /// @return `true` if it does.
    default boolean hasDerivative() {
        return false;
    }

    /// Returns the present value at a spread, and puts dPV/ds in `derivative[0]`. By default there is none.
    ///
    /// @param spread     the spread.
    /// @param derivative an array of at least one element, for the derivative.
    /// @return the present value at settlement.
    /// @throws UnsupportedOperationException if the valuation has no derivative.
    default double presentValue(final double spread, final double[] derivative) {
        throw new UnsupportedOperationException("the valuation has no derivative in its spread");
    }

    /// Returns the spread nearest a bound of the solve, between it and 0, at which the valuation is defined (F-001
    /// design section 20.4). The engine solves the spread within the spreads this gives for the solver's bounds, and
    /// refuses a present value that needs one beyond a bound so narrowed. By default the valuation is defined at
    /// every spread, and this is the bound itself; a model with a bounded domain overrides it. Where the solver's
    /// bounds do not hold 0, a narrowed bound can lie outside them, toward 0.
    ///
    /// @param bound a bound of the solve.
    /// @return the spread nearest it at which the valuation is defined.
    default double getAllowedSpread(final double bound) {
        return bound;
    }

    /// Returns the present value at a spread, with its first and second derivatives in it.
    ///
    /// @param spread the spread.
    /// @return the sensitivity.
    ModelSensitivity sensitivity(double spread);

    /// Returns the average and maximum life at a spread.
    ///
    /// @param spread the spread.
    /// @return the lives.
    ModelLives lives(double spread);
}
