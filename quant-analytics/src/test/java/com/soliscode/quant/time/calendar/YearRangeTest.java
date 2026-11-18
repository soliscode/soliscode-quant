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
package com.soliscode.quant.time.calendar;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@DisplayName("Tests for YearRange")
class YearRangeTest {

    @Test
    @DisplayName("holds the years from first to last, both included")
    void contains() {
        final YearRange range = new YearRange(1901, 2199);
        assertThat(range.contains(1900)).isFalse();
        assertThat(range.contains(1901)).isTrue();
        assertThat(range.contains(2199)).isTrue();
        assertThat(range.contains(2200)).isFalse();
        assertThat(new YearRange(2024, 2024).contains(2024)).isTrue();
        assertThat(range).hasToString("1901 to 2199");
    }

    @Test
    @DisplayName("refuses a last year before the first")
    void refusesReversed() {
        assertThatIllegalArgumentException().isThrownBy(() -> new YearRange(2025, 2024))
            .withMessageContaining("last").withMessageContaining("2024");
    }

    @Test
    @DisplayName("ALL is every year LocalDate holds")
    void all() {
        assertThat(YearRange.ALL.first()).isEqualTo(LocalDate.MIN.getYear());
        assertThat(YearRange.ALL.last()).isEqualTo(LocalDate.MAX.getYear());
    }

    @Test
    @DisplayName("the intersection is the years in both, and refused when they share none")
    void intersection() {
        assertThat(new YearRange(1901, 2199).intersection(new YearRange(1999, 2300)))
            .isEqualTo(new YearRange(1999, 2199));
        assertThat(new YearRange(2000, 2010).intersection(new YearRange(2010, 2020)))
            .isEqualTo(new YearRange(2010, 2010));
        assertThat(YearRange.ALL.intersection(new YearRange(2000, 2010))).isEqualTo(new YearRange(2000, 2010));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new YearRange(2000, 2010).intersection(new YearRange(2011, 2020)))
            .withMessageContaining("share no year");
    }
}
