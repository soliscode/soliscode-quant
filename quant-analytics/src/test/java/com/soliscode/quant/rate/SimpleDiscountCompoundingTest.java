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
package com.soliscode.quant.rate;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The simple-discount compounding (F-006 design section 3.6) against 31 CFR Part 356, Appendix B, Section VI.A and
/// VI.C's printed examples, each to the precision it prints.
@DisplayName("Tests for SimpleDiscountCompounding")
class SimpleDiscountCompoundingTest {

    private final Compounding compounding = CompoundingMethod.SIMPLE_DISCOUNT;

    @Test
    @DisplayName("VI.A: a bill of 90 days at a discount rate of 7.610% costs 98.097500")
    void appendixBSixA() {
        // "a bill issued November 24, 1989, due February 22, 1990, at a discount rate of 7.610%": r = 90 days
        final double years = DayCounts.ACTUAL_360.yearFraction(date(1989, 11, 24), date(1990, 2, 22));
        assertThat(years).isCloseTo(90.0 / 360, within(1e-15));

        // "(4) P = 98.097500", rounded to six places: within half a unit of the last, 5e-7
        assertThat(100.0 * compounding.discountFactor(0.0761, years, Frequency.SEMIANNUAL))
            .isCloseTo(98.0975, within(5e-7));
        assertThat(100.0 / compounding.compoundFactor(0.0761, years, Frequency.SEMIANNUAL))
            .isCloseTo(98.0975, within(5e-7));
    }

    @Test
    @DisplayName("VI.C: a 26-week bill of 182 days at 95.934567 has a discount rate of .080415158")
    void appendixBSixC() {
        // "a 26-week bill issued December 30, 1982, due June 30, 1983, with a price of $95.934567": r = 182 days
        final double years = DayCounts.ACTUAL_360.yearFraction(date(1982, 12, 30), date(1983, 6, 30));

        // "(3) d = .080415158", nine places: within half a unit of the last, 5e-10; "(4) d = 8.042%"
        final double rate = compounding.impliedRate(100.0 / 95.934567, years, Frequency.SEMIANNUAL);
        assertThat(rate).isCloseTo(0.080415158, within(5e-10));
        assertThat(rate).isCloseTo(0.08042, within(5e-6));
    }

    @Test
    @DisplayName("The discount factor 1 - dt and its derivatives, and the compound factor its inverse")
    void factorsAndDerivatives() {
        // d = 0.08, t = 0.5: 1 - 0.04 = 0.96; d/dd = -t = -0.5; second derivative 0
        final DerivativeStructure rate = new DSFactory(1, 2).variable(0, 0.08);
        final DerivativeStructure discount = compounding.discountFactor(rate, 0.5, Frequency.ANNUAL);
        assertThat(discount.getValue()).isCloseTo(0.96, within(1e-15));
        assertThat(discount.getPartialDerivative(1)).isCloseTo(-0.5, within(1e-15));
        assertThat(discount.getPartialDerivative(2)).isCloseTo(0.0, within(1e-15));
        // compound factor 1/0.96 = 1.0416666...; its derivative t/(1 - dt)^2 = 0.5/0.9216 = 0.5425347222...
        final DerivativeStructure factor = compounding.compoundFactor(rate, 0.5, Frequency.ANNUAL);
        assertThat(factor.getValue()).isCloseTo(1 / 0.96, within(1e-15));
        assertThat(factor.getPartialDerivative(1)).isCloseTo(0.5 / 0.9216, within(1e-14));
        assertThat(compounding.impliedRate(1 / 0.96, 0.5, Frequency.ANNUAL)).isCloseTo(0.08, within(1e-15));
    }

    @Test
    @DisplayName("No time is refused")
    void refusesNoTime() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> compounding.impliedRate(1.01, 0.0, Frequency.SEMIANNUAL))
            .withMessageContaining("years");
        assertThat(compounding).isEqualTo(new SimpleDiscountCompounding())
            .hasSameHashCodeAs(new SimpleDiscountCompounding()).isNotEqualTo(CompoundingMethod.SIMPLE);
        assertThat(compounding.name()).isEqualTo("Simple discount");
    }
}
