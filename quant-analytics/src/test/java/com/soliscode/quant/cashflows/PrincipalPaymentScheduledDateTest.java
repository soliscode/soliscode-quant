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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.Scenario;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// The scheduled date of principal payments (F-006 design section 3.4): the date before a business-day adjustment,
/// beside the payment date; without one it is the payment date.
@DisplayName("Tests for the scheduled date of principal payments")
class PrincipalPaymentScheduledDateTest {

    @Test
    @DisplayName("A full principal payment keeps its scheduled date beside its payment date")
    void fullPrincipalPayment() {
        // scheduled on Saturday 15 Nov 2025, paid on Monday 17 Nov
        final FullPrincipalPayment payment = new FullPrincipalPayment(date(2025, 11, 17), date(2025, 11, 15));
        assertThat(payment.getDate()).isEqualTo(date(2025, 11, 17));
        assertThat(payment.getScheduledDate()).isEqualTo(date(2025, 11, 15));

        final FullPrincipalPayment called = new FullPrincipalPayment(date(2025, 11, 17), date(2025, 11, 15), 102.0,
            100.0);
        assertThat(called.getScheduledDate()).isEqualTo(date(2025, 11, 15));
        // the price over the original notional: 102/100 of the notional left
        assertThat(called.getCashAmount(Scenario.empty(), 50.0)).isCloseTo(51.0, within(1e-12));

        assertThat(new FullPrincipalPayment(date(2025, 11, 17)).getScheduledDate()).isEqualTo(date(2025, 11, 17));
        assertThat(new FullPrincipalPayment(date(2025, 11, 17), 101.0, 100.0).getScheduledDate())
            .isEqualTo(date(2025, 11, 17));
        assertThatNullPointerException().isThrownBy(() -> new FullPrincipalPayment(date(2025, 11, 17), null))
            .withMessageContaining("scheduledDate");
    }

    @Test
    @DisplayName("A partial principal payment keeps its scheduled date beside its payment date")
    void partialPrincipalPayment() {
        final PartialPrincipalPayment payment = new PartialPrincipalPayment(date(2025, 11, 17), date(2025, 11, 15),
            25.0, 20.0);
        assertThat(payment.getDate()).isEqualTo(date(2025, 11, 17));
        assertThat(payment.getScheduledDate()).isEqualTo(date(2025, 11, 15));
        assertThat(new PartialPrincipalPayment(date(2025, 11, 17), 20.0).getScheduledDate())
            .isEqualTo(date(2025, 11, 17));
        assertThatNullPointerException()
            .isThrownBy(() -> new PartialPrincipalPayment(date(2025, 11, 17), null, 25.0, 20.0))
            .withMessageContaining("scheduledDate");
    }
}
