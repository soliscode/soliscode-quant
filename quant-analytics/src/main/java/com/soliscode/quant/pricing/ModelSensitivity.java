/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// A model's present value at a spread, with its first and second derivatives in the spread (F-001 design section
/// 6), as [ModelValuation#sensitivity] gives them.
public final class ModelSensitivity {

    private final double value;
    private final double firstDerivative;
    private final double secondDerivative;

    /// Makes the sensitivity.
    ///
    /// @param valueArg            the present value.
    /// @param firstDerivativeArg  dPV/ds.
    /// @param secondDerivativeArg d²PV/ds².
    public ModelSensitivity(final double valueArg, final double firstDerivativeArg,
            final double secondDerivativeArg) {
        this.value = valueArg;
        this.firstDerivative = firstDerivativeArg;
        this.secondDerivative = secondDerivativeArg;
    }

    /// Returns the present value.
    ///
    /// @return the present value.
    public double getValue() {
        return value;
    }

    /// Returns the first derivative in the spread, dPV/ds.
    ///
    /// @return the first derivative.
    public double getFirstDerivative() {
        return firstDerivative;
    }

    /// Returns the second derivative in the spread, d²PV/ds².
    ///
    /// @return the second derivative.
    public double getSecondDerivative() {
        return secondDerivative;
    }
}
