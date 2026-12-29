/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.OptionalInt;

/// A rule for rounding a decimal (F-002 requirements R-24 and R-37, design section 5): it is truncated to a number of
/// places first, where the rule says so, and then rounded to another number of places. The index of a US TIPS, for
/// one, is truncated to six places and rounded to five (31 CFR Part 356, Appendix B, Section I.B).
///
/// @param truncateTo the decimal places kept by the truncation, or empty for none.
/// @param roundTo    the decimal places kept by the rounding, or empty for none.
/// @param mode       how the rounding rounds.
public record Rounding(OptionalInt truncateTo, OptionalInt roundTo, RoundingMode mode) {

    /// The rule that changes nothing.
    public static final Rounding NONE = new Rounding(OptionalInt.empty(), OptionalInt.empty(), RoundingMode.HALF_UP);

    /// Checks the rule.
    ///
    /// @param truncateTo the decimal places kept by the truncation, or empty for none.
    /// @param roundTo    the decimal places kept by the rounding, or empty for none.
    /// @param mode       how the rounding rounds.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `truncateTo` or `roundTo` if it is negative, `roundTo` if it is more
    ///         than `truncateTo`, or `mode` if it is [RoundingMode#UNNECESSARY].
    public Rounding {
        Objects.requireNonNull(truncateTo, "truncateTo");
        Objects.requireNonNull(roundTo, "roundTo");
        Objects.requireNonNull(mode, "mode");
        requirePlaces(truncateTo, "truncateTo");
        requirePlaces(roundTo, "roundTo");
        if (truncateTo.isPresent() && roundTo.isPresent() && roundTo.getAsInt() > truncateTo.getAsInt()) {
            throw new IllegalArgumentException("roundTo " + roundTo.getAsInt() + " must not be more than truncateTo "
                    + truncateTo.getAsInt());
        }
        if (mode == RoundingMode.UNNECESSARY) {
            throw new IllegalArgumentException("mode must round: " + mode);
        }
    }

    /// Returns the rule that rounds half up to a number of places, with no truncation first.
    ///
    /// @param places the decimal places.
    /// @return the rule.
    /// @throws IllegalArgumentException if `places` is negative.
    public static Rounding halfUp(final int places) {
        return new Rounding(OptionalInt.empty(), OptionalInt.of(places), RoundingMode.HALF_UP);
    }

    /// Returns a value truncated and rounded by the rule.
    ///
    /// @param value the value.
    /// @return the value rounded, with the scale of the last step the rule has; the value itself where it has none.
    /// @throws NullPointerException if `value` is `null`.
    public BigDecimal round(final BigDecimal value) {
        Objects.requireNonNull(value, "value");
        final BigDecimal truncated = truncateTo.isPresent()
                ? value.setScale(truncateTo.getAsInt(), RoundingMode.DOWN) : value;
        return roundTo.isPresent() ? truncated.setScale(roundTo.getAsInt(), mode) : truncated;
    }

    /// Returns a value truncated and rounded by the rule. The value is read by its shortest decimal form, the one
    /// [Double#toString(double)] gives, so 1.005 is a tie at two places, though the `double` is a little less.
    ///
    /// @param value the value.
    /// @return the value rounded.
    /// @throws IllegalArgumentException naming `value` if it is not finite.
    public double round(final double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite: " + value);
        }
        return round(BigDecimal.valueOf(value)).doubleValue();
    }

    private static void requirePlaces(final OptionalInt places, final String name) {
        if (places.isPresent() && places.getAsInt() < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + places.getAsInt());
        }
    }
}
