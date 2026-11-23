/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

/// Why a measure has no value (F-001 requirements R-31, design section 15).
public enum MeasureErrorKind {

    /// The measure has no meaning for this instrument or model: a yield measure for terms with no yield basis, or a
    /// measure that needs the model for an instrument whose rate-dependent options the model cannot value.
    NOT_APPLICABLE,

    /// The scenario lacks a factor the measure needs (`MissingFactorException`).
    MISSING_DATA,

    /// A solve the measure needs did not converge (`SolverException`).
    NOT_CONVERGED,

    /// The model could not be calibrated (`LatticeCalibrationException`).
    CALIBRATION_FAILED,

    /// A calculation refused its input (`IllegalArgumentException`): settlement on or after the last cash flow, say.
    INVALID_INPUT
}
