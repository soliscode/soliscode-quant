/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.calc.convention;

import java.io.Serial;

/// No yield gives a price: no yield above −M does, or the solver did not converge within its bound (F-006 R-08).
/// The message names the redemption date and the price.
public final class YieldNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /// An exception with a message.
    ///
    /// @param message what was not found
    public YieldNotFoundException(final String message) {
        super(message);
    }

    /// An exception with a message and the solver's exception.
    ///
    /// @param message what was not found
    /// @param cause   the solver's exception
    public YieldNotFoundException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
