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
package com.soliscode.quant.market.us;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/// MSRB Rule G-33(d)'s truncation and rounding of the results of a municipal price, yield or accrued-interest
/// computation (F-006 design section 3.8, requirements R-20): a separate step on decimals, applied by a caller to a
/// result, since the calculations return unrounded values.
///
/// Source: MSRB Rule G-33(d), "Standards of Accuracy; Truncation" (F-006 `sources.md`):
///
/// > (i) Intermediate Values. All values used in computations of accrued interest, yield, and dollar price shall be
/// > computed to not less than ten decimal places.
/// >
/// > (ii) Results of Computations. Results of computations shall be presented in accordance with the following:
/// >
/// > (A) Accrued interest shall be truncated to three decimal places, and rounded to two decimal places immediately
/// > prior to presentation of total accrued interest amount on the confirmation;
/// >
/// > (B) Dollar prices shall be truncated to three decimal places immediately prior to presentation of dollar price
/// > on the confirmation and computation of extended principal; and
/// >
/// > (C) Yields shall be truncated to four decimal places, and rounded to three decimal places, [...]
/// >
/// > Numbers shall be rounded, where required, in the following manner: if the last digit after truncation is five
/// > or above, the preceding digit shall be increased to the next highest number, and the last digit shall be
/// > discarded.
///
/// Truncation discards the digits past the place ([RoundingMode#DOWN]); the rounding that follows looks only at the
/// last digit kept by the truncation, five or above rounding up ([RoundingMode#HALF_UP] on the truncated value), so
/// 2.3449 is truncated to 2.344 and rounded to 2.34, not 2.35. A negative value is truncated and rounded by its
/// magnitude. The calculations' doubles carry about fifteen significant digits, more than the ten decimal places of
/// (d)(i) for any price or yield of a municipal security.
///
/// A yield is taken in percent, as the confirmation shows it (5.1234 for 5.1234%): the places of (d)(ii)(C) are
/// places of a percent (F-006 design section 3.7).
///
/// @author evanbergstrom
/// @since 0.1.1
public final class MsrbRounding {

    private static final int ACCRUED_TRUNCATED_PLACES = 3;
    private static final int ACCRUED_ROUNDED_PLACES = 2;
    private static final int PRICE_TRUNCATED_PLACES = 3;
    private static final int YIELD_TRUNCATED_PLACES = 4;
    private static final int YIELD_ROUNDED_PLACES = 3;

    private MsrbRounding() {
    }

    /// Accrued interest as G-33(d)(ii)(A) presents it: truncated to three decimal places, then rounded to two.
    ///
    /// @param accruedInterest the accrued interest, unrounded
    /// @return the accrued interest to two decimal places
    /// @throws NullPointerException if `accruedInterest` is `null`
    public static BigDecimal accruedInterest(final BigDecimal accruedInterest) {
        return truncateAndRound(Objects.requireNonNull(accruedInterest, "accruedInterest"),
            ACCRUED_TRUNCATED_PLACES, ACCRUED_ROUNDED_PLACES);
    }

    /// A dollar price as G-33(d)(ii)(B) presents it: truncated to three decimal places.
    ///
    /// @param price the dollar price per 100, unrounded
    /// @return the price to three decimal places
    /// @throws NullPointerException if `price` is `null`
    public static BigDecimal price(final BigDecimal price) {
        return truncate(Objects.requireNonNull(price, "price"), PRICE_TRUNCATED_PLACES);
    }

    /// A yield as G-33(d)(ii)(C) presents it: truncated to four decimal places of a percent, then rounded to three.
    ///
    /// @param yieldPercent the yield in percent (5.1234 for 5.1234%), unrounded
    /// @return the yield in percent to three decimal places
    /// @throws NullPointerException if `yieldPercent` is `null`
    public static BigDecimal yieldPercent(final BigDecimal yieldPercent) {
        return truncateAndRound(Objects.requireNonNull(yieldPercent, "yieldPercent"),
            YIELD_TRUNCATED_PLACES, YIELD_ROUNDED_PLACES);
    }

    /// Truncates a value to a number of decimal places, discarding the digits past them.
    ///
    /// @param value  the value
    /// @param places the decimal places kept
    /// @return the truncated value
    /// @throws NullPointerException if `value` is `null`
    public static BigDecimal truncate(final BigDecimal value, final int places) {
        return Objects.requireNonNull(value, "value").setScale(places, RoundingMode.DOWN);
    }

    /// Truncates a value to `truncatedPlaces` decimal places and rounds the truncated value to `roundedPlaces`, five
    /// or above in the last digit kept rounding up, as G-33(d)(ii) rounds.
    ///
    /// @param value           the value
    /// @param truncatedPlaces the decimal places the truncation keeps
    /// @param roundedPlaces   the decimal places of the result
    /// @return the truncated and rounded value
    /// @throws NullPointerException if `value` is `null`
    /// @throws IllegalArgumentException if `roundedPlaces` is more than `truncatedPlaces`
    public static BigDecimal truncateAndRound(final BigDecimal value, final int truncatedPlaces,
            final int roundedPlaces) {
        if (roundedPlaces > truncatedPlaces) {
            throw new IllegalArgumentException("roundedPlaces " + roundedPlaces
                + " must not be more than truncatedPlaces " + truncatedPlaces);
        }
        return truncate(value, truncatedPlaces).setScale(roundedPlaces, RoundingMode.HALF_UP);
    }
}
