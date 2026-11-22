/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.Derivative;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;

/// A function of one variable whose derivatives come from `DerivativeStructure` arithmetic.
///
/// Hipparchus's `UnivariateDifferentiableFunction` takes any `Derivative`, where the library's calculations
/// (the compoundings and the present values, through `Algebra<DerivativeStructure>`) work on `DerivativeStructure`.
/// A subclass gives the function for a `DerivativeStructure` of one free parameter, in
/// [#valueOfVariable(DerivativeStructure)], and this class answers for any `Derivative` x by the chain rule: it
/// evaluates the function and its derivatives at x's value, to x's order, and composes them with x
/// (`Derivative.compose`). Where x is itself a variable of one free parameter, as the solvers pass it, the result's
/// value and derivatives are the subclass's, exactly.
public abstract class DerivativeStructureFunction implements UnivariateDifferentiableFunction {

    /// Creates a `DerivativeStructureFunction`.
    protected DerivativeStructureFunction() {
    }

    /// Returns the function at `x`, with its derivatives to `x`'s order.
    ///
    /// @param x a `DerivativeStructure` of one free parameter, the variable
    /// @return the function's value and derivatives with respect to that parameter
    protected abstract DerivativeStructure valueOfVariable(DerivativeStructure x);

    /// {@inheritDoc}
    @Override
    public <T extends Derivative<T>> T value(final T x) {
        final DerivativeStructure variable = new DSFactory(1, x.getOrder()).variable(0, x.getValue());
        return x.compose(valueOfVariable(variable).getAllDerivatives());
    }
}
