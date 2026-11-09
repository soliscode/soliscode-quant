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

import java.util.Objects;

/// A price and yield, and the redemption they were computed to, which MSRB Rule G-15(a)(i)(A)(5)(c)(vi) requires a
/// confirmation to name when it is not maturity at par.
///
/// @param yieldRate       the yield, a decimal
/// @param price           the clean price per 100 of par
/// @param accruedInterest the accrued interest per 100 of par
/// @param redemption      the redemption the price and yield are to
public record YieldResult(double yieldRate, double price, double accruedInterest, Redemption redemption) {

    /// Refuses a null redemption.
    ///
    /// @param yieldRate       the yield, a decimal
    /// @param price           the clean price per 100 of par
    /// @param accruedInterest the accrued interest per 100 of par
    /// @param redemption      the redemption the price and yield are to
    public YieldResult {
        Objects.requireNonNull(redemption, "redemption");
    }
}
