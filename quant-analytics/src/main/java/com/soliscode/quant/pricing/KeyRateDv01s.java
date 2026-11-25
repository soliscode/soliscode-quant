/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Arrays;

import org.jspecify.annotations.Nullable;

/// The value of [Measures#KEY_RATE_DV01] (F-001 requirements R-21, design sections 7 and 21.3): the key tenors and,
/// for each, (V₋ − V₊)/2 for Ho's triangular shift of ±δ at that key rate, the spread held and the model recalibrated.
/// It is immutable.
public final class KeyRateDv01s {

    private final double[] tenors;
    private final double[] dv01s;

    /// Makes the value, with copies of the arrays.
    KeyRateDv01s(final double[] tenorsArg, final double[] dv01sArg) {
        this.tenors = tenorsArg.clone();
        this.dv01s = dv01sArg.clone();
    }

    /// Returns the key tenors.
    ///
    /// @return a copy of the tenors, in years, in increasing order.
    public double[] getTenors() {
        return tenors.clone();
    }

    /// Returns the DV01s, one for each key tenor, in the tenors' order.
    ///
    /// @return a copy of the DV01s.
    public double[] getDv01s() {
        return dv01s.clone();
    }

    /// Returns the DV01 of one key tenor.
    ///
    /// @param index the tenor's index.
    /// @return its DV01.
    /// @throws IndexOutOfBoundsException if the index is not one of the tenors'.
    public double getDv01(final int index) {
        return dv01s[index];
    }

    /// Returns the number of key tenors.
    ///
    /// @return the number.
    public int size() {
        return dv01s.length;
    }

    /// Returns the total of the DV01s, added in the tenors' order. For an instrument whose value is linear across
    /// ±δ it is the effective DV01, to rounding (R-21).
    ///
    /// @return the total.
    public double sum() {
        double total = 0.0;
        for (final double dv01 : dv01s) {
            total += dv01;
        }
        return total;
    }

    @Override
    public boolean equals(final @Nullable Object other) {
        return other instanceof KeyRateDv01s that && Arrays.equals(tenors, that.tenors)
                && Arrays.equals(dv01s, that.dv01s);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(tenors) + Arrays.hashCode(dv01s);
    }

    @Override
    public String toString() {
        return "KeyRateDv01s[tenors=" + Arrays.toString(tenors) + ", dv01s=" + Arrays.toString(dv01s) + "]";
    }
}
