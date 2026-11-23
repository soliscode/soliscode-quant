/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.io.Serial;

/// Thrown by [Analysis#get] and [Analysis#getDouble] for a measure that has no value (F-001 design section 15): it
/// carries the measure and its [MeasureResult.Failure], and the error's cause is its cause. Neither the measure nor the
/// error is serializable, so a serialized exception keeps its message and cause only; read them before it is.
public final class MeasureException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /// The measure; not serialized, since a measure is not serializable.
    private final transient Measure<?> measure;

    /// The error; not serialized, since its cause need not be.
    private final transient MeasureResult.Failure<?> error;

    /// Makes the exception for a measure's error.
    ///
    /// @param measureArg the measure.
    /// @param errorArg   its error.
    public MeasureException(final Measure<?> measureArg, final MeasureResult.Failure<?> errorArg) {
        super(errorArg.message(), errorArg.cause());
        this.measure = measureArg;
        this.error = errorArg;
    }

    /// Returns the measure that has no value.
    ///
    /// @return the measure; not kept by serialization.
    public Measure<?> getMeasure() {
        return measure;
    }

    /// Returns the measure's error.
    ///
    /// @return the error; not kept by serialization.
    public MeasureResult.Failure<?> getError() {
        return error;
    }

    /// Returns why the measure has no value.
    ///
    /// @return the kind of error; not kept by serialization.
    public MeasureErrorKind getKind() {
        return error.kind();
    }
}
