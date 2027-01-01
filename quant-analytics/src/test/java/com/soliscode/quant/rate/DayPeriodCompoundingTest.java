/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.Frequency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// [DayPeriodCompounding] against Banxico's factor, (1 + R)^(K − d/182) with R = y × 182/360, worked by hand.
@DisplayName("Compounding over periods of days")
class DayPeriodCompoundingTest {

    private static final DayPeriodCompounding BANXICO = new DayPeriodCompounding(182, 360);
    private static final double TOLERANCE = 1e-12;

    @Test
    @DisplayName("whole periods and a part of one compound at y × 182/360 a period")
    void factor() {
        // At 7.2%, R = 0.072 × 182/360 = 0.0364 exactly. Two periods are 364 days, one year of actual/364.
        assertThat(BANXICO.compoundFactor(0.072, 1.0, Frequency.SEMIANNUAL))
                .isCloseTo(1.0364 * 1.0364, within(TOLERANCE));
        assertThat(BANXICO.compoundFactor(0.072, 91.0 / 364.0, Frequency.ANNUAL))
                .isCloseTo(Math.sqrt(1.0364), within(TOLERANCE));
        assertThat(BANXICO.compoundFactor(Double.valueOf(0.072), 1.0, Frequency.SEMIANNUAL))
                .isCloseTo(1.0364 * 1.0364, within(TOLERANCE));
    }

    @Test
    @DisplayName("the implied rate inverts the factor")
    void impliedRate() {
        assertThat(BANXICO.impliedRate(1.0364 * 1.0364, 1.0, Frequency.SEMIANNUAL)).isCloseTo(0.072, within(TOLERANCE));
    }

    @Test
    @DisplayName("a rate is allowed where a period's factor is positive")
    void domain() {
        // 1 + y × 182/360 = 0 at y = −360/182 = −1.978.
        assertThat(BANXICO.allowsRate(-1.97, 0.5, Frequency.SEMIANNUAL)).isTrue();
        assertThat(BANXICO.allowsRate(-1.98, 0.5, Frequency.SEMIANNUAL)).isFalse();
        assertThat(BANXICO.allowsRate(-3.0, 1.0, Frequency.SEMIANNUAL)).isFalse();
        assertThat(BANXICO.allowsRate(Double.NaN, 1.0, Frequency.SEMIANNUAL)).isFalse();
    }

    @Test
    @DisplayName("it is a value, and refuses days that are not positive")
    void value() {
        assertThat(BANXICO).isEqualTo(new DayPeriodCompounding(182, 360))
                .isNotEqualTo(new DayPeriodCompounding(28, 360));
        assertThat(BANXICO).hasToString("Every 182 days on 360");
        assertThatIllegalArgumentException().isThrownBy(() -> new DayPeriodCompounding(0, 360))
                .withMessageContaining("periodDays");
        assertThatIllegalArgumentException().isThrownBy(() -> new DayPeriodCompounding(182, -1))
                .withMessageContaining("yearDays");
    }

    @Test
    @DisplayName("no rate is implied over a time, or by a factor, that is not positive and finite")
    void impliedRateRefusals() {
        for (final double years : new double[] {0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> BANXICO.impliedRate(1.1, years, Frequency.ANNUAL))
                    .withMessageStartingWith("years");
        }
        for (final double factor : new double[] {-0.5, 0.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> BANXICO.impliedRate(factor, 0.25, Frequency.ANNUAL))
                    .withMessageStartingWith("compoundFactor");
        }
    }
}
