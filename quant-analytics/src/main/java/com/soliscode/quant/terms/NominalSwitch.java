/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// When the quotation of an index-linked bond stops being of a real yield ([Quotations#real(NominalSwitch)] and
/// [Quotations#assumedInflation(double, NominalSwitch)]).
public enum NominalSwitch {

    /// Never.
    NONE,

    /// Once every level of the index that the buyer's remaining cash flows read is published. The yield is then a
    /// nominal one, of the known cash flows, as it is for UK index-linked gilts of both lags (UK Debt Management
    /// Office, *Formulae for Calculating Gilt Prices from Yields*, 4th edition, section 3 and Annex B).
    WHEN_ALL_KNOWN
}
