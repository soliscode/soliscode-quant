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
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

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

    @Test
    @DisplayName("an empty schedule has no dates, no final redemption and nothing remaining")
    void emptyScheduleAnswersEveryQuery() {
        final ListCashflowSchedule empty = new ListCashflowSchedule(List.of(), 100.0);

        assertThat(empty).isEmpty();
        assertThat(empty.getCashflowDates()).isEmpty();
        assertThat(empty.finalRedemption()).isEmpty();
        assertThat(empty.getInterestPayments()).isEmpty();
        assertThat(empty.remaining(LocalDate.of(2026, 1, 15), Scenario.empty())).isEmpty();
    }

    @Test
    @DisplayName("the schedule copies its cashflows: a later change to the list given does not change it")
    void scheduleCopiesItsInput() {
        final List<Cashflow> input = new ArrayList<>(List.of(new FullPrincipalPayment(LocalDate.of(2026, 1, 15))));
        final CashflowSchedule cashflows = CashflowSchedule.of(input, 100.0);

        input.add(new FullPrincipalPayment(LocalDate.of(2027, 1, 15)));

        assertThat(cashflows).hasSize(1);
    }

    @Test
    @DisplayName("the schedule sorts its cashflows by date, principal after interest on the same date")
    void scheduleSortsItsInput() {
        final LocalDate first = LocalDate.of(2025, 7, 15);
        final LocalDate last = LocalDate.of(2026, 1, 15);
        final FixedRate rate = new FixedRate(0.05, InterestRateBases.US_CORPORATE_COUPON);
        final Cashflow principal = new FullPrincipalPayment(last);
        final Cashflow lastCoupon = new FixedCoupon(rate, first, last);
        final Cashflow firstCoupon = new FixedCoupon(rate, first.minusMonths(6), first);

        final CashflowSchedule cashflows = CashflowSchedule.of(List.of(principal, lastCoupon, firstCoupon), 100.0);

        assertThat(cashflows).containsExactly(firstCoupon, lastCoupon, principal);
        assertThat(cashflows.getCashflowDates()).containsExactly(first, last);
    }

    @Test
    @DisplayName("a null list or a null cashflow is refused")
    void nullIsRefused() {
        assertThatNullPointerException().isThrownBy(() -> new ListCashflowSchedule(null, 100.0))
            .withMessage("cashflows");
        final List<Cashflow> withNull = new ArrayList<>();
        withNull.add(null);
        assertThatNullPointerException().isThrownBy(() -> new ListCashflowSchedule(withNull, 100.0));
    }
}
