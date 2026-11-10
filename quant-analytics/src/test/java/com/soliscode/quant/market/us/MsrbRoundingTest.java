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
package com.soliscode.quant.market.us;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// MSRB Rule G-33(d)(ii): accrued interest truncated to three places and rounded to two, dollar prices truncated to
/// three, yields truncated to four and rounded to three, "if the last digit after truncation is five or above, the
/// preceding digit shall be increased". Each expected figure is the rule applied by hand to the digits shown.
@DisplayName("MSRB Rule G-33(d) truncation and rounding")
class MsrbRoundingTest {

    @Test
    @DisplayName("accrued interest is truncated to three places, then rounded to two")
    void accruedInterest() {
        // 1.0416666... truncates to 1.041, whose last digit 1 rounds down: 1.04.
        assertEquals(new BigDecimal("1.04"), MsrbRounding.accruedInterest(new BigDecimal("1.0416666667")));
        // 2.3456 truncates to 2.345, whose last digit 5 rounds up: 2.35.
        assertEquals(new BigDecimal("2.35"), MsrbRounding.accruedInterest(new BigDecimal("2.3456")));
        // 2.3449 truncates to 2.344 and rounds to 2.34: the digits past the truncation play no part.
        assertEquals(new BigDecimal("2.34"), MsrbRounding.accruedInterest(new BigDecimal("2.3449")));
    }

    @Test
    @DisplayName("a dollar price is truncated to three places")
    void price() {
        assertEquals(new BigDecimal("99.579"), MsrbRounding.price(new BigDecimal("99.5791641551")));
        assertEquals(new BigDecimal("101.999"), MsrbRounding.price(new BigDecimal("101.9999999")));
    }

    @Test
    @DisplayName("a yield in percent is truncated to four places, then rounded to three")
    void yieldPercent() {
        // 5.12349 truncates to 5.1234 and rounds to 5.123; 5.12351 truncates to 5.1235 and rounds to 5.124.
        assertEquals(new BigDecimal("5.123"), MsrbRounding.yieldPercent(new BigDecimal("5.12349")));
        assertEquals(new BigDecimal("5.124"), MsrbRounding.yieldPercent(new BigDecimal("5.12351")));
        // A negative yield by its magnitude: -0.12355 truncates to -0.1235 and rounds to -0.124.
        assertEquals(new BigDecimal("-0.124"), MsrbRounding.yieldPercent(new BigDecimal("-0.12355")));
    }

    @Test
    @DisplayName("rounding to more places than the truncation keeps is refused, naming the argument")
    void refusesMorePlaces() {
        assertThatThrownBy(() -> MsrbRounding.truncateAndRound(BigDecimal.ONE, 2, 3))
            .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("roundedPlaces");
        assertThatThrownBy(() -> MsrbRounding.price(null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("price");
    }
}
