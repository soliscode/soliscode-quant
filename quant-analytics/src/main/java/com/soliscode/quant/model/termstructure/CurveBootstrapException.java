/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import java.io.Serial;

/// A zero curve could not be bootstrapped: no zero rate within the bootstrap's range reprices one of its input
/// instruments, its solver did not converge within its bound, or the built curve does not reprice an input to within
/// the bootstrap's tolerance ([CurveBootstrapCalculations#REPRICING_TOLERANCE]). The message names the date of the
/// instrument's term.
public final class CurveBootstrapException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /// An exception with a message.
    ///
    /// @param message what could not be bootstrapped
    public CurveBootstrapException(final String message) {
        super(message);
    }

    /// An exception with a message and the solver's exception.
    ///
    /// @param message what could not be bootstrapped
    /// @param cause   the solver's exception
    public CurveBootstrapException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
