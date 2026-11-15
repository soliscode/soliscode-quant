/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.instrument.us.municipal;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// `MunicipalNote`'s builder requires a first settle date (T-0028, the user's decision): until T-0028 it took
/// today's date from the system clock.
@DisplayName("Tests for MunicipalNote's builder")
class MunicipalNoteTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    @Test
    @DisplayName("A municipal note without a first settle date is refused, and one with it is built on that date")
    void firstSettleDateIsRequired() {
        IncompleteBuilderException e = assertThrows(IncompleteBuilderException.class,
            () -> MunicipalNote.builder().setMaturityDate(SETTLE.plusYears(1)).setAnnualRate(0.03).build());
        assertTrue(e.getMessage().contains("first settle date"), e.getMessage());

        MunicipalNote note = MunicipalNote.builder().setFirstSettleDate(SETTLE).setMaturityDate(SETTLE.plusYears(1))
            .setAnnualRate(0.03).build();
        assertEquals(SETTLE, note.getFirstSettleDate());
    }

    @Test
    @DisplayName("A yield day count the caller sets is the note's yield day count, not its accrual day count")
    void yieldDayCountIsTheOneSet() {
        // Until T-0028 the builder read the accrual day count (setDayCount) in its place, here 30/360 ISDA.
        MunicipalNote note = MunicipalNote.builder().setFirstSettleDate(SETTLE).setMaturityDate(SETTLE.plusYears(1))
            .setAnnualRate(0.03).setDayCount(DayCounts.THIRTY_360_ISDA).setYieldDayCount(DayCounts.ACTUAL_365_FIXED)
            .build();

        assertEquals(DayCounts.ACTUAL_365_FIXED, note.getYieldBasis().getDayCount());
    }
}
