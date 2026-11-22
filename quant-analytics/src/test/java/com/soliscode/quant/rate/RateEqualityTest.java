/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.Frequency;

import static org.assertj.core.api.Assertions.assertThat;

/// The equality of [FixedRate] and [FloatingRate], by the contract of [Object#equals(Object)]: two rates are equal
/// when they are of the same class and every parameter, the basis included, is equal, so changing any one parameter
/// alone makes them unequal.
class RateEqualityTest {

    private static final InterestRateBasis BASIS = InterestRateBases.US_CORPORATE_COUPON;

    private static final InterestRateBasis OTHER_BASIS = InterestRateBases.US_TREASURY_COUPON;

    private static final FixedRate FIXED = new FixedRate(0.05, BASIS);

    private static final FloatingRate FLOATING = floating("SOFR", 1.0, 0.01, BASIS, Frequency.QUARTERLY,
        Optional.of(0.08), Optional.of(0.0));

    @Test
    @DisplayName("A fixed rate differs from one with another rate, another basis, or of another class")
    void fixedRate() {
        assertThat(OTHER_BASIS).isNotEqualTo(BASIS);
        assertThat(FIXED).isEqualTo(FIXED);
        assertThat(new FixedRate(FIXED)).isEqualTo(FIXED).hasSameHashCodeAs(FIXED);
        assertThat(FIXED).isNotEqualTo(new FixedRate(0.06, BASIS));
        assertThat(FIXED).isNotEqualTo(new FixedRate(0.05, OTHER_BASIS));
        assertThat(FIXED).isNotEqualTo(FLOATING);
        assertThat(FIXED).isNotEqualTo("0.05");
    }

    @Test
    @DisplayName("A floating rate differs from one that changes any one parameter, or of another class")
    void floatingRate() {
        final FloatingRate[] variants = {
            floating("LIBOR", 1.0, 0.01, BASIS, Frequency.QUARTERLY, Optional.of(0.08), Optional.of(0.0)),
            floating("SOFR", 1.5, 0.01, BASIS, Frequency.QUARTERLY, Optional.of(0.08), Optional.of(0.0)),
            floating("SOFR", 1.0, 0.02, BASIS, Frequency.QUARTERLY, Optional.of(0.08), Optional.of(0.0)),
            floating("SOFR", 1.0, 0.01, OTHER_BASIS, Frequency.QUARTERLY, Optional.of(0.08), Optional.of(0.0)),
            floating("SOFR", 1.0, 0.01, BASIS, Frequency.MONTHLY, Optional.of(0.08), Optional.of(0.0)),
            floating("SOFR", 1.0, 0.01, BASIS, Frequency.QUARTERLY, Optional.empty(), Optional.of(0.0)),
            floating("SOFR", 1.0, 0.01, BASIS, Frequency.QUARTERLY, Optional.of(0.08), Optional.empty()),
        };

        assertThat(FLOATING).isEqualTo(FLOATING);
        assertThat(new FloatingRate(FLOATING)).isEqualTo(FLOATING).hasSameHashCodeAs(FLOATING);
        assertThat(FLOATING).isNotEqualTo(new FixedRate(0.05, BASIS));
        assertThat(FLOATING).isNotEqualTo("SOFR");
        for (final FloatingRate variant : variants) {
            assertThat(variant).isNotEqualTo(FLOATING);
            assertThat(FLOATING).isNotEqualTo(variant);
        }
    }

    private static FloatingRate floating(final String symbol, final double multiplier, final double spread,
        final InterestRateBasis basis, final Frequency resetFrequency, final Optional<Double> cap,
        final Optional<Double> floor) {
        return new FloatingRate(symbol, multiplier, spread, basis, resetFrequency, cap, floor);
    }
}
