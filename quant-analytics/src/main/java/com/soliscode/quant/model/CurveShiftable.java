/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import com.soliscode.quant.model.curve.CurveShift;

/// A factor that moves with the discount curve (F-002 requirements R-53). Where every factor that an instrument's cash
/// flows read is one, the engine gives the measures that shift the curve: it values the cash flows of the shifted
/// factors on the shifted curve. A factor that is not leaves them `NOT_APPLICABLE`, since a value whose coupons stayed
/// where they were would be wrong.
public interface CurveShiftable {

    /// Returns the factor as it is after a shift of the curve: its projections move, and what is already known does
    /// not. It must be of the type that the factor's symbol names.
    ///
    /// @param shift the shift.
    /// @return the shifted factor, or this one where the shift does not move it.
    FactorPath<?> shifted(CurveShift shift);
}
