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
package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Test for ListCashflowSchedule")
class ListCashflowScheduleTest {

    @Test
    @DisplayName("the latest date of an empty schedule is empty (#20: it threw NoSuchElementException)")
    void maxDateOfEmptyScheduleIsEmpty() {
        assertThat(CashflowSchedule.empty().maxDate()).isEmpty();
        assertThat(new ListCashflowSchedule(List.of(), 100.0).maxDate()).isEmpty();
    }

    @Test
    @DisplayName("the latest date of a schedule is its last cashflow's date")
    void maxDateIsTheLastCashflowDate() {
        final LocalDate first = LocalDate.of(2025, 7, 15);
        final LocalDate last = LocalDate.of(2026, 1, 15);
        final CashflowSchedule cashflows = CashflowSchedule.of(
            List.of(new FullPrincipalPayment(first), new FullPrincipalPayment(last)), 100.0);

        assertThat(cashflows.maxDate()).contains(last);
    }
}
