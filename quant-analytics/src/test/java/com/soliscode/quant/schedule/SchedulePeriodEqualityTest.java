/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/// The equality of [SchedulePeriod], by the contract of [Object#equals(Object)]: two periods are equal when every
/// date and the length are, so changing any one alone makes them unequal.
class SchedulePeriodEqualityTest {

    private static final LocalDate START = LocalDate.of(2025, 3, 15);
    private static final LocalDate END = LocalDate.of(2025, 9, 15);
    private static final LocalDate ADJUSTED_START = LocalDate.of(2025, 3, 17);
    private static final LocalDate ADJUSTED_END = LocalDate.of(2025, 9, 16);
    private static final LocalDate REF_START = LocalDate.of(2025, 3, 14);
    private static final LocalDate REF_END = LocalDate.of(2025, 9, 14);
    private static final LocalDate OTHER = LocalDate.of(2025, 6, 2);

    private static final SchedulePeriod PERIOD = new SchedulePeriod(START, END, ADJUSTED_START, ADJUSTED_END,
        REF_START, REF_END, PeriodLength.REGULAR);

    @Test
    @DisplayName("A schedule period differs from one that changes any one date or its length")
    void everyField() {
        final SchedulePeriod[] variants = {
            new SchedulePeriod(OTHER, END, ADJUSTED_START, ADJUSTED_END, REF_START, REF_END, PeriodLength.REGULAR),
            new SchedulePeriod(START, OTHER, ADJUSTED_START, ADJUSTED_END, REF_START, REF_END, PeriodLength.REGULAR),
            new SchedulePeriod(START, END, OTHER, ADJUSTED_END, REF_START, REF_END, PeriodLength.REGULAR),
            new SchedulePeriod(START, END, ADJUSTED_START, OTHER, REF_START, REF_END, PeriodLength.REGULAR),
            new SchedulePeriod(START, END, ADJUSTED_START, ADJUSTED_END, OTHER, REF_END, PeriodLength.REGULAR),
            new SchedulePeriod(START, END, ADJUSTED_START, ADJUSTED_END, REF_START, OTHER, PeriodLength.REGULAR),
            new SchedulePeriod(START, END, ADJUSTED_START, ADJUSTED_END, REF_START, REF_END, PeriodLength.SHORT),
        };

        assertThat(new SchedulePeriod(START, END, ADJUSTED_START, ADJUSTED_END, REF_START, REF_END,
            PeriodLength.REGULAR)).isEqualTo(PERIOD).hasSameHashCodeAs(PERIOD);
        assertThat(PERIOD).isNotEqualTo("a period");
        for (final SchedulePeriod variant : variants) {
            assertThat(variant).isNotEqualTo(PERIOD);
            assertThat(PERIOD).isNotEqualTo(variant);
        }
    }
}
