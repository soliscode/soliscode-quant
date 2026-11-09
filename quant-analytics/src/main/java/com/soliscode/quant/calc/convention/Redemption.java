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

import java.time.LocalDate;
import java.util.Objects;

/// A redemption a price or yield is computed to: its date, and its price per 100 of par (RV in the formulas).
///
/// @param date  the redemption date
/// @param price the redemption price per 100 of par
public record Redemption(LocalDate date, double price) {

    /// Refuses a null date and a price that is not positive and finite.
    ///
    /// @param date  the redemption date
    /// @param price the redemption price per 100 of par
    /// @throws IllegalArgumentException if the price is not positive and finite
    public Redemption {
        Objects.requireNonNull(date, "date");
        if (!(price > 0.0) || !Double.isFinite(price)) {
            throw new IllegalArgumentException("price must be positive and finite: " + price);
        }
    }

    /// The redemption at par (100) on a date.
    ///
    /// @param date the redemption date
    /// @return a redemption at 100
    public static Redemption atPar(final LocalDate date) {
        return new Redemption(date, 100.0);
    }
}
