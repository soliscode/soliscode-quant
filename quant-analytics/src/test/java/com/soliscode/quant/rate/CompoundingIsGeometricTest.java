/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.Frequency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// `Compounding.isGeometric` (F-002 design section 6): whether the factor over s + t is the product of those over s
/// and t, which a perpetual bond's yield needs.
@DisplayName("Whether a compounding is geometric")
class CompoundingIsGeometricTest {

    private static final double RATE = 0.05;

    private static final double FIRST = 0.75;

    private static final double SECOND = 1.6;

    private static double factor(final Compounding compounding, final double years) {
        return compounding.compoundFactor(RATE, years, Frequency.SEMIANNUAL);
    }

    @Test
    @DisplayName("periodic, continuous and day-period compounding are, and their factors multiply")
    void geometric() {
        for (final Compounding compounding : new Compounding[] {CompoundingMethod.PERIODIC,
            CompoundingMethod.CONTINUOUS, new DayPeriodCompounding(182, 360)}) {
            assertThat(compounding.isGeometric()).as(compounding.name()).isTrue();
            assertThat(factor(compounding, FIRST + SECOND)).as(compounding.name())
                    .isCloseTo(factor(compounding, FIRST) * factor(compounding, SECOND), within(1e-14));
        }
    }

    @Test
    @DisplayName("simple, simple-fraction and simple-discount compounding are not, and their factors do not multiply")
    void notGeometric() {
        for (final Compounding compounding : new Compounding[] {CompoundingMethod.SIMPLE,
            CompoundingMethod.SIMPLE_FRACTION, CompoundingMethod.SIMPLE_DISCOUNT}) {
            assertThat(compounding.isGeometric()).as(compounding.name()).isFalse();
            assertThat(Math.abs(factor(compounding, FIRST + SECOND)
                    - factor(compounding, FIRST) * factor(compounding, SECOND))).as(compounding.name())
                    .isGreaterThan(1e-5);
        }
    }

    @Test
    @DisplayName("a subclass, which may change the factor, is not until it says so")
    void subclasses() {
        assertThat(new PeriodicCompounding() { }.isGeometric()).isFalse();
        assertThat(new ContinuousCompounding() { }.isGeometric()).isFalse();
        assertThat(new PeriodicCompounding() {
            @Override
            public boolean isGeometric() {
                return true;
            }
        }.isGeometric()).isTrue();
    }
}
