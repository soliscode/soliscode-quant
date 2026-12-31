/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import com.soliscode.quant.model.curve.CurveShift;

/// A [ValuationModel] prepared for one instrument at one settlement (F-001 design sections 6 and 19.5): it values the
/// instrument at a spread. It is immutable and safe to share.
///
/// The engine solves the model's spread from a present value. Where the valuation has a derivative
/// ([#hasDerivative()]) and the solver's method is Newton with bisection, it solves by Newton on
/// [#presentValue(double, double\[\])], with no allocation; otherwise by Brent's method on [#presentValue(double)].
///
/// The bump measures (R-19 to R-23) revalue it recalibrated, by [#withCurveShift(CurveShift)] and
/// [#withVolatilityShift(double)]. A valuation that does not override them has none of those measures: the engine
/// reports them not applicable.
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
    /// @throws UnsupportedOperationException if the instrument is perpetual and no option redeems it at the spread, so
    ///         that it has none; the engine reports them not applicable.
    ModelLives lives(double spread);

    /// Returns the valuation recalibrated to the discount curve shifted (F-001 requirements R-19 to R-21, design
    /// section 21.4): the same instrument, dates, option convention and volatility, on the curve whose zero rates are
    /// this one's plus the shift. By default there is none.
    ///
    /// @param shift the shift to the curve's zero rates.
    /// @return the recalibrated valuation.
    /// @throws UnsupportedOperationException if the valuation cannot be recalibrated so.
    default ModelValuation withCurveShift(final CurveShift shift) {
        throw new UnsupportedOperationException("the valuation cannot be recalibrated to a shifted curve");
    }

    /// Returns the valuation recalibrated with every volatility of its path shifted (F-001 requirements R-23, design
    /// section 21.4). By default there is none, as for a model with no volatility.
    ///
    /// @param shift the shift to every volatility, in the units of the model's volatility.
    /// @return the recalibrated valuation.
    /// @throws UnsupportedOperationException if the valuation cannot be recalibrated so.
    /// @throws IllegalArgumentException if a volatility shifted would be outside the model's domain, as
    ///         [#allowsVolatilityShift(double)] says.
    default ModelValuation withVolatilityShift(final double shift) {
        throw new UnsupportedOperationException("the valuation has no volatility to shift");
    }

    /// Returns whether every volatility the valuation reads, shifted, is in the model's domain: at least 0 (F-007
    /// R-08a). Where the shift down is not, vega is the forward difference (D-9). By default it is.
    ///
    /// @param shift the shift to every volatility.
    /// @return `true` if [#withVolatilityShift(double)] accepts it.
    default boolean allowsVolatilityShift(final double shift) {
        return true;
    }
}
