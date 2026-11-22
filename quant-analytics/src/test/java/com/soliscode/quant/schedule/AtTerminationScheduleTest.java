/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("AtTerminationSchedule")
class AtTerminationScheduleTest {

    /// Worked by hand: 31 August 2025 is a Sunday and 1 September Labor Day, so Following on the Federal Reserve
    /// calendar pays on 2 September.
    @Test
    @DisplayName("pays its one period on the adjusted termination date")
    void testAdjustedPayment() {
        Schedule schedule = new AtTerminationSchedule(LocalDate.of(2025, 2, 28), LocalDate.of(2025, 8, 31),
            Calendars.US_FEDERAL_RESERVE, DateAdjustments.FOLLOWING) { };

        assertThat(schedule.getDates()).containsExactly(LocalDate.of(2025, 8, 31));
        assertThat(schedule.getAdjustedDates()).containsExactly(LocalDate.of(2025, 9, 2));
        assertEquals(PeriodLength.NONPERIODIC, schedule.getPeriods().getFirst().getLength());
    }

    @Test
    @DisplayName("refuses a termination date that is not after the effective date")
    void testRefusal() {
        LocalDate date = LocalDate.of(2025, 8, 29);
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new AtTerminationSchedule(date, date, Calendars.NONE, DateAdjustments.NONE) { })
            .withMessageContaining("terminationDate");
    }
}
