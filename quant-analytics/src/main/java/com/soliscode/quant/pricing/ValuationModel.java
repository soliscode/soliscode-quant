/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// A model that values a [Priceable] under a scenario at a spread added to the model's rates, with the instrument's
/// options exercised by the context's convention (F-001 requirements R-05, R-08, design sections 6 and 19.5). The
/// model is the [PricingContext]'s, so changing it changes nothing in the instrument or the call. A model holds no
/// mutable state.
///
/// The library's models: [DiscountingModel], the curve with the options applied by the convention at settlement,
/// and [LatticeModel], F-007's rate lattice; F-004 adds others behind this interface.
public interface ValuationModel {

    /// Returns the model's name, which an [Analysis] reports.
    ///
    /// @return the name.
    String getName();

    /// Returns what the model's spread is added to.
    ///
    /// @return the spread's kind.
    SpreadKind getSpreadKind();

    /// Returns whether the model can value options whose exercise depends on rates. A model that cannot gives no
    /// spread, and so no value from an OAS, for an instrument with such an option (R-16).
    ///
    /// @return `true` if it can.
    boolean valuesRateDependentOptions();

    /// Returns whether the model has a volatility, which the engine then finds in the scenario.
    ///
    /// @return `true` if it has one.
    boolean hasVolatility();

    /// Prepares the model for one instrument at one settlement: calibrated, and ready to value it at any spread.
    ///
    /// @param request what the model needs.
    /// @return the valuation.
    ModelValuation prepare(ValuationRequest request);
}
