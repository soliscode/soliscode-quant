/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.util.Arrays;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/// A shift to the zero rates of a curve (F-001 requirements R-19 to R-21, design sections 8 and 21.1), which
/// [ZeroRateCurve#shifted(CurveShift)] adds to them: a parallel shift, or one of Ho's key-rate triangles. Each is an
/// immutable value.
public sealed interface CurveShift permits CurveShift.Parallel, CurveShift.KeyRate {

    /// Returns the shift to the zero rate at a time.
    ///
    /// @param years the time in years on the curve's day count from the curve's base date.
    /// @return the shift, a decimal (0.0001 is 1bp).
    double shiftAt(double years);

    /// Returns the parallel shift of a size.
    ///
    /// @param size the shift at every time.
    /// @return the shift.
    /// @throws IllegalArgumentException naming `size` if it is not finite.
    static Parallel parallel(final double size) {
        return new Parallel(size);
    }

    /// Returns the key-rate shift of a size at one of the key tenors.
    ///
    /// @param tenors the key tenors, in years, positive, finite and strictly increasing.
    /// @param index  the tenor shifted.
    /// @param size   the shift at that tenor.
    /// @return the shift.
    /// @throws NullPointerException naming `tenors` if it is null.
    /// @throws IllegalArgumentException naming the argument if the tenors are empty, not positive and finite, or not
    ///         strictly increasing, the index is not one of theirs, or the size is not finite.
    static KeyRate keyRate(final double[] tenors, final int index, final double size) {
        return new KeyRate(tenors, index, size);
    }

    /// The key tenors, refused where they are null, empty, not positive and finite, or not strictly increasing.
    private static double[] requireTenors(final double[] tenors) {
        Objects.requireNonNull(tenors, "tenors");
        if (tenors.length == 0) {
            throw new IllegalArgumentException("tenors must not be empty");
        }
        for (int i = 0; i < tenors.length; i++) {
            if (!(tenors[i] > 0.0) || Double.isInfinite(tenors[i])) {
                throw new IllegalArgumentException("tenors: each tenor must be positive and finite: " + tenors[i]);
            }
            if (i > 0 && !(tenors[i] > tenors[i - 1])) {
                throw new IllegalArgumentException("tenors must be strictly increasing: " + tenors[i - 1]
                        + " then " + tenors[i]);
            }
        }
        return tenors;
    }

    private static double requireSize(final double size) {
        if (!Double.isFinite(size)) {
            throw new IllegalArgumentException("size must be finite: " + size);
        }
        return size;
    }

    /// A parallel shift: the same size at every time.
    ///
    /// @param size the shift at every time.
    record Parallel(double size) implements CurveShift {

        /// Makes the shift.
        ///
        /// @param size the shift at every time.
        /// @throws IllegalArgumentException naming `size` if it is not finite.
        public Parallel {
            requireSize(size);
        }

        @Override
        public double shiftAt(final double years) {
            return size;
        }
    }

    /// One of Ho's key-rate shifts (T. S. Y. Ho, "Key Rate Durations: Measures of Interest Rate Risks", *Journal of
    /// Fixed Income* 2(2), 1992, pp. 29–44): a triangle that is its size at its key tenor and falls linearly to 0 at
    /// the adjacent tenors, and is flat at its size at and before the first tenor, for the first index, and at and
    /// after the last, for the last. Between two tenors the two triangles either side add to the size, so the shifts
    /// of every index add to the parallel shift of the size at every time, to a rounding.
    final class KeyRate implements CurveShift {

        private final double[] tenors;
        private final int index;
        private final double size;

        private KeyRate(final double[] tenorsArg, final int indexArg, final double sizeArg) {
            this.tenors = requireTenors(Objects.requireNonNull(tenorsArg, "tenors").clone());
            if (indexArg < 0 || indexArg >= tenors.length) {
                throw new IllegalArgumentException("index must be one of the " + tenors.length + " tenors: "
                        + indexArg);
            }
            this.index = indexArg;
            this.size = requireSize(sizeArg);
        }

        /// Returns the key tenors.
        ///
        /// @return a copy of the tenors, in years.
        public double[] getTenors() {
            return tenors.clone();
        }

        /// Returns the index of the tenor shifted.
        ///
        /// @return the index.
        public int getIndex() {
            return index;
        }

        /// Returns the shift at the key tenor.
        ///
        /// @return the size.
        public double getSize() {
            return size;
        }

        @Override
        public double shiftAt(final double years) {
            if (Double.isNaN(years)) {
                return Double.NaN;
            }
            final int last = tenors.length - 1;
            if (years <= tenors[0]) {
                return index == 0 ? size : 0.0;
            }
            if (years >= tenors[last]) {
                return index == last ? size : 0.0;
            }
            // tenors[k] < years < tenors[k + 1]: only the triangles of k and k + 1 are nonzero there.
            int k = Arrays.binarySearch(tenors, years);
            if (k >= 0) {
                return index == k ? size : 0.0;
            }
            k = -k - 2;
            final double weight = (years - tenors[k]) / (tenors[k + 1] - tenors[k]);
            if (index == k) {
                return size * (1.0 - weight);
            }
            return index == k + 1 ? size * weight : 0.0;
        }

        @Override
        public boolean equals(final @Nullable Object other) {
            return other instanceof KeyRate that && index == that.index
                    && Double.compare(size, that.size) == 0 && Arrays.equals(tenors, that.tenors);
        }

        @Override
        public int hashCode() {
            return Objects.hash(Arrays.hashCode(tenors), index, size);
        }

        @Override
        public String toString() {
            return "KeyRate[tenors=" + Arrays.toString(tenors) + ", index=" + index + ", size=" + size + "]";
        }
    }
}
