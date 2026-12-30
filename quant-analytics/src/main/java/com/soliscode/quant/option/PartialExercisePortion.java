/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import com.soliscode.common.core.util.Preconditions;

/**
 * The amount of an instrument redeemed by a partial redemption option. Some options only redeem a portion of the
 * outstanding notional of an instrument (e.g. {@link EmbeddedPartialCallOption}). When these options are exercised,
 * some of the outstanding bonds are redeemed, chosen based upon the method described in the bond contract (e.g. by
 * random lots). It is not possible to determine if a bond holder will have their bonds redeemed when the option is
 * exercised, so we need to figure out how to treat these events when computing the present value.
 * <p>
 * This is different from a partial principal payment, which is an amortization of the principal of the bond that will
 * impact every bond holder.
 */
public enum PartialExercisePortion {

    /** Partial redemption options are treated as if the holders bonds are not chosen for redemption. This is the
     *  optimistic assumption about option exercise.
    */
    NONE {
        @Override
        public double exerciseAmount(final double partialNotionalAmount, final double remainingNotionalAmount) {
            return 0.0;
        }
    },

    /** Partial redemption options are treated as if a portion the holders bonds are chosen for redemption based upon
     * the proportion of the overall outstanding amount of the issue that is redeemed. This is the expected value
     * approach to valuing option exercise.
    */
    PROPORTIONAL {
        @Override
        public double exerciseAmount(final double partialNotionalAmount, final double remainingNotionalAmount) {
            if (Math.abs(partialNotionalAmount - remainingNotionalAmount)
                    <= NOTIONAL_TOLERANCE * remainingNotionalAmount) {
                // All that is left, but for the rounding of the repayments before it.
                return remainingNotionalAmount;
            }
            Preconditions.lessThanOrEqual(partialNotionalAmount, "partialNotionalAmount",
                    remainingNotionalAmount, "remainingNotionalAmount");
            return partialNotionalAmount;
        }
    },

    /** Partial redemption options are treated as if the holders bonds are always chosen for redemption. This is the
     * pessimistic assumption about option exercise.
    */
    FULL {
        @Override
        public double exerciseAmount(final double partialNotionalAmount, final double remainingNotionalAmount) {
            return remainingNotionalAmount;
        }
    };

    /** How far an amount may be from the notional outstanding, as a part of it, and still be all of it. */
    private static final double NOTIONAL_TOLERANCE = 1e-9;

    /**
     * Returns the notional amount of the holder's position that is redeemed when a partial redemption option is
     * exercised.
     *
     * @param partialNotionalAmount   The notional amount the option redeems.
     * @param remainingNotionalAmount The notional amount outstanding before the option is exercised.
     * @return The notional amount redeemed under this assumption.
     * @throws IllegalArgumentException if this is {@code PROPORTIONAL} and {@code partialNotionalAmount} is more than
     *     {@code remainingNotionalAmount}, by more than rounding (1e-9 of it), or either is NaN.
     */
    public abstract double exerciseAmount(double partialNotionalAmount, double remainingNotionalAmount);
}
