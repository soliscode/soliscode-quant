/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// The search for the far end of a level's bracket (F-007 design section 3, "The bracket"), on one node with state
/// price 1 over a step of one year: f(x) = DF(x) - target. From the start, the width, at least 0.01, doubles while
/// f keeps its sign; past the domain's bound the search bisects back toward it; and it fails once either runs 60
/// times over.
class RateLatticeBracketTest {

    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);

    /// Continuous compounding, DF(x) = e^(-x), defined for every finite x.
    private static final InterestRateBasis CONTINUOUS = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
        CompoundingMethod.CONTINUOUS, Frequency.ANNUAL);

    /// Simple discounting, DF(x) = 1 - x over one year, defined below x = 1.
    private static final InterestRateBasis DISCOUNT = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
        CompoundingMethod.SIMPLE_DISCOUNT, Frequency.ANNUAL);

    private static RateLattice.LevelFunction level(final InterestRateBasis basis, final double statePrice,
        final double target) {
        return new RateLattice.LevelFunction(basis, new double[] {statePrice}, new double[] {1.0}, 1.0, target);
    }

    private static double searchUp(final RateLattice.LevelFunction function, final double start) {
        return RateLattice.searchEnd(function, start, 1.0, 0, DATE, DATE.plusYears(1), 1.0);
    }

    @Test
    @DisplayName("the width doubles until f changes sign")
    void doublesUntilTheSignChanges() {
        // The root of e^(-x) = e^(-0.5) is 0.5. From 0.001 the candidates are 0.001 + 0.01 * 2^i: 0.011, 0.021,
        // 0.041, 0.081, 0.161, 0.321, all below the root, then 0.641, above it.
        assertThat(searchUp(level(CONTINUOUS, 1.0, Math.exp(-0.5)), 0.001)).isCloseTo(0.641, within(1e-12));
    }

    @Test
    @DisplayName("a candidate at the root is the end")
    void candidateAtTheRoot() {
        // From -0.01 the first candidate is -0.01 + 0.01 = 0, where e^0 - 1 = 0.
        assertThat(searchUp(level(CONTINUOUS, 1.0, 1.0), -0.01)).isZero();
    }

    @Test
    @DisplayName("a value that is not a number fails the calibration")
    void notANumber() {
        assertThatThrownBy(() -> searchUp(level(CONTINUOUS, Double.NaN, 1.0), 0.01))
            .isInstanceOf(LatticeCalibrationException.class)
            .hasMessageContaining("is not a number");
    }

    @Test
    @DisplayName("no sign change in an unbounded domain fails once the doublings run out")
    void doublingsRunOut() {
        // e^(-x) + 1 is positive for every x.
        assertThatThrownBy(() -> searchUp(level(CONTINUOUS, 1.0, -1.0), 0.01))
            .isInstanceOf(LatticeCalibrationException.class)
            .hasMessageContaining("no bracket");
    }

    @Test
    @DisplayName("no sign change up to the domain's bound fails once the bisections run out")
    void bisectionsRunOut() {
        // (1 - x) + 1 is positive below x = 1, the bound of simple discounting.
        assertThatThrownBy(() -> searchUp(level(DISCOUNT, 1.0, -1.0), 0.01))
            .isInstanceOf(LatticeCalibrationException.class)
            .hasMessageContaining("no bracket");
    }
}
