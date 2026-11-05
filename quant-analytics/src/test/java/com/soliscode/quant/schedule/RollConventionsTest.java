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
package com.soliscode.quant.schedule;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// The roll conventions, by the definitions in [RollConventions] (each date moved within its month).
@DisplayName("RollConventions")
class RollConventionsTest {

    @Test
    @DisplayName("NONE leaves the date")
    void testNone() {
        assertEquals(LocalDate.of(2025, 2, 28), RollConventions.NONE.adjust(LocalDate.of(2025, 2, 28), true));
        assertEquals("None", RollConventions.NONE.toString());
    }

    @Test
    @DisplayName("END_OF_MONTH moves to the month's last day only for a month-end anchor")
    void testEndOfMonth() {
        assertEquals(LocalDate.of(2025, 8, 31), RollConventions.END_OF_MONTH.adjust(LocalDate.of(2025, 8, 28), true));
        assertEquals(LocalDate.of(2028, 2, 29), RollConventions.END_OF_MONTH.adjust(LocalDate.of(2028, 2, 28), true));
        assertEquals(LocalDate.of(2025, 8, 28),
            RollConventions.END_OF_MONTH.adjust(LocalDate.of(2025, 8, 28), false));
        assertEquals("End of Month", RollConventions.END_OF_MONTH.toString());
    }

    @Test
    @DisplayName("DEFAULT is END_OF_MONTH")
    void testDefault() {
        assertThat(RollConventions.DEFAULT).isSameAs(RollConventions.END_OF_MONTH);
    }

    @Test
    @DisplayName("dayOfMonth rolls to its day, or the last day of a shorter month")
    void testDayOfMonth() {
        RollConvention day30 = RollConventions.dayOfMonth(30);
        assertEquals(LocalDate.of(2025, 8, 30), day30.adjust(LocalDate.of(2025, 8, 28), false));
        assertEquals(LocalDate.of(2025, 2, 28), day30.adjust(LocalDate.of(2025, 2, 10), true));
        assertEquals(LocalDate.of(2025, 4, 30), RollConventions.dayOfMonth(31).adjust(LocalDate.of(2025, 4, 1), false));
        assertEquals("Day 30", day30.getName());
        assertEquals(day30, RollConventions.dayOfMonth(30));
        assertEquals(day30.hashCode(), RollConventions.dayOfMonth(30).hashCode());
        assertThat(day30).isNotEqualTo(RollConventions.dayOfMonth(29));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 32})
    @DisplayName("dayOfMonth refuses a day outside 1 to 31")
    void testDayOfMonthRange(final int day) {
        assertThatIllegalArgumentException().isThrownBy(() -> RollConventions.dayOfMonth(day))
            .withMessageContaining("day");
    }
}
