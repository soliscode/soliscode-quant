/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Arrays;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/// The shifts of the bump-and-revalue measures (F-001 requirements R-25, D-4; design sections 8 and 21.2), which a
/// [PricingContext] holds: the parallel shift of the effective duration and convexity, the shift of the effective and
/// key-rate DV01s, the key tenors, and the volatility shift of vega. It is immutable; [#builder()] makes one, and
/// [#DEFAULT] holds the defaults. The measures are not scaled by their shift: a DV01 is per its shift as set, and
/// vega per its volatility shift as set.
public final class Bumps {

    /// The default bumps (D-4): ±25bp parallel for the effective duration and convexity (F. J. Fabozzi, *Bond
    /// Markets, Analysis, and Strategies*, 9th ed., Pearson, 2016, chapter 4; the page is not cited), ±1bp
    /// for the effective and key-rate DV01s, the key tenors 0.25, 0.5, 1, 2, 3, 5, 7, 10, 20 and 30 years, and ±0.01
    /// of volatility for vega.
    public static final Bumps DEFAULT = builder().build();

    // Constant expressions, so that DEFAULT, initialized first, reads them.
    private static final double DEFAULT_PARALLEL_SHIFT = 0.0025;
    private static final double DEFAULT_DV01_SHIFT = 0.0001;
    private static final double DEFAULT_VOLATILITY_SHIFT = 0.01;

    private final double parallelShift;
    private final double dv01Shift;
    private final double[] keyTenors;
    private final double volatilityShift;

    private Bumps(final Builder builder) {
        this.parallelShift = builder.parallelShift;
        this.dv01Shift = builder.dv01Shift;
        this.keyTenors = builder.keyTenors.clone();
        this.volatilityShift = builder.volatilityShift;
    }

    /// Returns a builder with the default bumps.
    ///
    /// @return the builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder with these bumps.
    ///
    /// @return the builder.
    public Builder toBuilder() {
        return new Builder(this);
    }

    /// Returns the parallel shift Δ of the effective duration and convexity (R-19), by default 0.0025.
    ///
    /// @return the shift, a decimal.
    public double getParallelShift() {
        return parallelShift;
    }

    /// Returns the shift δ of the effective DV01 and the key-rate DV01s (R-20, R-21), by default 0.0001.
    ///
    /// @return the shift, a decimal.
    public double getDv01Shift() {
        return dv01Shift;
    }

    /// Returns the key tenors of the key-rate DV01s (R-21).
    ///
    /// @return a copy of the tenors, in years.
    public double[] getKeyTenors() {
        return keyTenors.clone();
    }

    /// Returns the volatility shift Δσ of vega (R-23), by default 0.01, in the units of the model's volatility.
    ///
    /// @return the shift.
    public double getVolatilityShift() {
        return volatilityShift;
    }

    /// The key tenors, not copied, for the run.
    double[] keyTenors() {
        return keyTenors;
    }

    @Override
    public boolean equals(final @Nullable Object other) {
        return other instanceof Bumps that && Double.compare(parallelShift, that.parallelShift) == 0
                && Double.compare(dv01Shift, that.dv01Shift) == 0 && Arrays.equals(keyTenors, that.keyTenors)
                && Double.compare(volatilityShift, that.volatilityShift) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(parallelShift, dv01Shift, Arrays.hashCode(keyTenors), volatilityShift);
    }

    @Override
    public String toString() {
        return "Bumps[parallelShift=" + parallelShift + ", dv01Shift=" + dv01Shift + ", keyTenors="
                + Arrays.toString(keyTenors) + ", volatilityShift=" + volatilityShift + "]";
    }

    /// The builder of [Bumps]. Each setter refuses a value R-25 refuses, so [#build()] cannot fail. A builder is
    /// mutable and not safe to share between threads.
    public static final class Builder {

        private double parallelShift = DEFAULT_PARALLEL_SHIFT;
        private double dv01Shift = DEFAULT_DV01_SHIFT;
        private double[] keyTenors = {0.25, 0.5, 1.0, 2.0, 3.0, 5.0, 7.0, 10.0, 20.0, 30.0};
        private double volatilityShift = DEFAULT_VOLATILITY_SHIFT;

        private Builder() {
        }

        private Builder(final Bumps bumps) {
            this.parallelShift = bumps.parallelShift;
            this.dv01Shift = bumps.dv01Shift;
            this.keyTenors = bumps.keyTenors;
            this.volatilityShift = bumps.volatilityShift;
        }

        /// Sets the parallel shift of the effective duration and convexity.
        ///
        /// @param shift the shift, a decimal.
        /// @return this builder.
        /// @throws IllegalArgumentException naming `parallelShift` if it is not positive and finite.
        public Builder setParallelShift(final double shift) {
            this.parallelShift = requirePositive("parallelShift", shift);
            return this;
        }

        /// Sets the shift of the effective DV01 and the key-rate DV01s.
        ///
        /// @param shift the shift, a decimal.
        /// @return this builder.
        /// @throws IllegalArgumentException naming `dv01Shift` if it is not positive and finite.
        public Builder setDv01Shift(final double shift) {
            this.dv01Shift = requirePositive("dv01Shift", shift);
            return this;
        }

        /// Sets the key tenors of the key-rate DV01s.
        ///
        /// @param tenors the tenors, in years; the builder keeps a copy.
        /// @return this builder.
        /// @throws NullPointerException naming `keyTenors` if it is null.
        /// @throws IllegalArgumentException naming `keyTenors` if they are empty, not positive and finite, or not
        ///         strictly increasing.
        public Builder setKeyTenors(final double... tenors) {
            Objects.requireNonNull(tenors, "keyTenors");
            final double[] copy = tenors.clone();
            this.keyTenors = requireTenors(copy);
            return this;
        }

        /// Sets the volatility shift of vega.
        ///
        /// @param shift the shift, in the units of the model's volatility.
        /// @return this builder.
        /// @throws IllegalArgumentException naming `volatilityShift` if it is not positive and finite.
        public Builder setVolatilityShift(final double shift) {
            this.volatilityShift = requirePositive("volatilityShift", shift);
            return this;
        }

        /// Builds the bumps.
        ///
        /// @return the bumps.
        public Bumps build() {
            return new Bumps(this);
        }

        private static double requirePositive(final String name, final double shift) {
            if (!(shift > 0.0) || Double.isInfinite(shift)) {
                throw new IllegalArgumentException(name + " must be positive and finite: " + shift);
            }
            return shift;
        }

        /// The key tenors, refused where they are empty, not positive and finite, or not strictly increasing.
        private static double[] requireTenors(final double[] tenors) {
            if (tenors.length == 0) {
                throw new IllegalArgumentException("keyTenors must not be empty");
            }
            for (int i = 0; i < tenors.length; i++) {
                if (!(tenors[i] > 0.0) || Double.isInfinite(tenors[i])) {
                    throw new IllegalArgumentException("keyTenors: each tenor must be positive and finite: "
                            + tenors[i]);
                }
                if (i > 0 && !(tenors[i] > tenors[i - 1])) {
                    throw new IllegalArgumentException("keyTenors must be strictly increasing: " + tenors[i - 1]
                            + " then " + tenors[i]);
                }
            }
            return tenors;
        }
    }
}
