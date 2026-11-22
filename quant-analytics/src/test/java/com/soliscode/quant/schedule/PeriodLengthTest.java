/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for PeriodLength")
class PeriodLengthTest {

    @Test
    void testBasedOnEndDate() {

        LocalDate endDate = LocalDate.of(2023, 3, 1);

        assertEquals(PeriodLength.SHORT, PeriodLength.basedOnEndDate(endDate, LocalDate.of(2023, 2, 15)));
        assertEquals(PeriodLength.REGULAR, PeriodLength.basedOnEndDate(endDate, LocalDate.of(2023, 3, 1)));
        assertEquals(PeriodLength.LONG, PeriodLength.basedOnEndDate(endDate, LocalDate.of(2023, 4, 15)));
    }


    @Test
    void testBasedOnStartDate() {

        LocalDate startDate = LocalDate.of(2023, 3, 1);

        assertEquals(PeriodLength.SHORT, PeriodLength.basedOnStartDate(startDate, LocalDate.of(2023, 4, 15)));
        assertEquals(PeriodLength.REGULAR, PeriodLength.basedOnStartDate(startDate, LocalDate.of(2023, 3, 1)));
        assertEquals(PeriodLength.LONG, PeriodLength.basedOnStartDate(startDate, LocalDate.of(2023, 2, 15)));
    }
}
