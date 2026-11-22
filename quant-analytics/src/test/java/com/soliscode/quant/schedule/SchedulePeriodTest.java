/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("SchedulePeriod")
class SchedulePeriodTest {

    private static final LocalDate START = LocalDate.of(2025, 2, 28);
    private static final LocalDate END = LocalDate.of(2025, 8, 31);
    private static final LocalDate PAID = LocalDate.of(2025, 9, 2);

    @Test
    @DisplayName("holds unadjusted and adjusted dates")
    void testDates() {
        SchedulePeriod period = new SchedulePeriod(START, END, START, PAID, START, END, PeriodLength.REGULAR);

        assertEquals(START, period.getStartDate());
        assertEquals(END, period.getEndDate());
        assertEquals(START, period.getAdjustedStartDate());
        assertEquals(PAID, period.getAdjustedEndDate());
        assertEquals(START, period.getRefStartDate());
        assertEquals(END, period.getRefEndDate());
        assertThat(period.isRegular()).isTrue();
        assertThat(period.isCurrentPeriod(END)).isFalse();
        assertThat(period.isCurrentPeriod(START)).isTrue();
    }

    @Test
    @DisplayName("without adjusted dates, takes them as the unadjusted ones")
    void testUnadjustedConstructor() {
        SchedulePeriod period = new SchedulePeriod(START, END, START, END, PeriodLength.REGULAR);

        assertEquals(END, period.getAdjustedEndDate());
        assertEquals(new SchedulePeriod(START, END, START, END, START, END, PeriodLength.REGULAR), period);
        assertEquals(new SchedulePeriod(START, END, START, END, START, END, PeriodLength.REGULAR).hashCode(),
            period.hashCode());
        assertThat(period).isNotEqualTo(new SchedulePeriod(START, END, START, PAID, START, END, PeriodLength.REGULAR));
        assertThat(period.toString()).contains("2025-02-28", "2025-08-31", "REGULAR");
    }

    @Test
    @DisplayName("refuses invalid dates by name")
    void testRefusals() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new SchedulePeriod(END, START, START, END, PeriodLength.REGULAR))
            .withMessageContaining("endDate");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new SchedulePeriod(START, END, END, START, PeriodLength.REGULAR))
            .withMessageContaining("refEndDate");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new SchedulePeriod(START, END, PAID, END, START, END, PeriodLength.REGULAR))
            .withMessageContaining("adjustedEndDate");
        assertThatNullPointerException()
            .isThrownBy(() -> new SchedulePeriod(START, END, START, null, START, END, PeriodLength.REGULAR))
            .withMessage("adjustedEndDate");
        assertThatNullPointerException()
            .isThrownBy(() -> new SchedulePeriod(START, END, START, END, null))
            .withMessage("length");
    }
}
