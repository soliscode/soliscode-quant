/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Symbol;

/// The rate of a floating coupon (F-002 requirements R-10, R-11): the multiplier times an index, plus a spread, with a
/// cap and a floor. How the index is observed over a period is the coupon's [RateObservation].
///
/// @param index      the symbol that a scenario holds the index's path under.
/// @param multiplier what the index is multiplied by; negative for an inverse floater.
/// @param spread     what is added, as a decimal: 0.001 is 10 basis points.
/// @param cap        the highest rate, or empty for none.
/// @param floor      the lowest rate, or empty for none.
/// @param limitLevel where the cap and the floor act; it has no effect without one.
public record IndexedRate(Symbol<RatePath> index, double multiplier, double spread, Optional<Double> cap,
        Optional<Double> floor, LimitLevel limitLevel) {

    /// Checks the parts.
    ///
    /// @param index      the symbol that a scenario holds the index's path under.
    /// @param multiplier what the index is multiplied by.
    /// @param spread     what is added.
    /// @param cap        the highest rate, or empty for none.
    /// @param floor      the lowest rate, or empty for none.
    /// @param limitLevel where the cap and the floor act.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming the number that is not finite, `multiplier` if it is 0, since such a
    ///         coupon follows no index, or `cap` if it is below the floor.
    public IndexedRate {
        Objects.requireNonNull(index, "index");
        Objects.requireNonNull(cap, "cap");
        Objects.requireNonNull(floor, "floor");
        Objects.requireNonNull(limitLevel, "limitLevel");
        requireFinite("multiplier", multiplier);
        requireFinite("spread", spread);
        cap.ifPresent(value -> requireFinite("cap", value));
        floor.ifPresent(value -> requireFinite("floor", value));
        if (Math.abs(multiplier) == 0.0) {
            throw new IllegalArgumentException("multiplier must not be 0: the coupon would follow no index");
        }
        if (cap.isPresent() && floor.isPresent() && cap.get() < floor.get()) {
            throw new IllegalArgumentException("cap: " + cap.get() + " is below the floor, " + floor.get());
        }
    }

    /// Returns the rate of an index plus a spread, with no limits.
    ///
    /// @param index  the symbol that a scenario holds the index's path under.
    /// @param spread what is added, as a decimal.
    /// @return the rate.
    public static IndexedRate of(final Symbol<RatePath> index, final double spread) {
        return new IndexedRate(index, 1.0, spread, Optional.empty(), Optional.empty(), LimitLevel.PERIOD_RATE);
    }

    /// Returns this rate with another multiplier.
    ///
    /// @param newMultiplier what the index is multiplied by.
    /// @return the rate.
    public IndexedRate withMultiplier(final double newMultiplier) {
        return new IndexedRate(index, newMultiplier, spread, cap, floor, limitLevel);
    }

    /// Returns this rate with another spread.
    ///
    /// @param newSpread what is added, as a decimal.
    /// @return the rate.
    public IndexedRate withSpread(final double newSpread) {
        return new IndexedRate(index, multiplier, newSpread, cap, floor, limitLevel);
    }

    /// Returns this rate with other limits, both at one level.
    ///
    /// @param newCap   the highest rate, or empty for none.
    /// @param newFloor the lowest rate, or empty for none.
    /// @param newLevel where they act.
    /// @return the rate.
    public IndexedRate withLimits(final Optional<Double> newCap, final Optional<Double> newFloor,
            final LimitLevel newLevel) {
        return new IndexedRate(index, multiplier, spread, newCap, newFloor, newLevel);
    }

    /// Returns whether the rate has a cap or a floor.
    ///
    /// @return `true` if it has either.
    public boolean isLimited() {
        return cap.isPresent() || floor.isPresent();
    }

    /// Applies the limits that act on each rate observed. A limit at [LimitLevel#RATE_DAILY] is turned into the one it
    /// is on the index, (limit − spread)/multiplier, so that the spread is never compounded with the index.
    ///
    /// @param observed a rate of the index.
    /// @return the rate to average or compound: the same where the limits are not daily, or are not reached.
    public double limited(final double observed) {
        return switch (limitLevel) {
            case INDEX_DAILY -> clamped(observed);
            case RATE_DAILY -> {
                final double rate = multiplier * observed + spread;
                final double allowed = clamped(rate);
                yield Double.compare(rate, allowed) == 0 ? observed : (allowed - spread) / multiplier;
            }
            case PERIOD_RATE, COUPON -> observed;
        };
    }

    /// Returns a period's rate, with the limits that act on the period.
    ///
    /// @param observed what was observed of the index over the period, averaged or compounded.
    /// @return the annual rate.
    public double rate(final double observed) {
        final double rate = multiplier * observed + spread;
        return limitLevel.isDaily() ? rate : clamped(rate);
    }

    private double clamped(final double rate) {
        final double capped = cap.isPresent() ? Math.min(rate, cap.get()) : rate;
        return floor.isPresent() ? Math.max(capped, floor.get()) : capped;
    }

    private static void requireFinite(final String name, final double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite: " + value);
        }
    }
}
