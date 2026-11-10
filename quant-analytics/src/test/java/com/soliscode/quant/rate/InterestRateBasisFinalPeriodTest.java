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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// The optional final-period basis of an interest rate basis (F-006 design section 3.2): held, compared and shown,
/// never used by the basis's own methods.
@DisplayName("Tests for InterestRateBasis's final-period basis")
class InterestRateBasisFinalPeriodTest {

    private static final InterestRateBasis PERIODIC = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
        CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final InterestRateBasis SIMPLE = PERIODIC.withCompounding(CompoundingMethod.SIMPLE);

    @Test
    @DisplayName("A basis has no final-period basis unless one is given")
    void finalPeriodBasisIsOptional() {
        final InterestRateBasis withFinal = PERIODIC.withFinalPeriodBasis(SIMPLE);

        assertThat(PERIODIC.getFinalPeriodBasis()).isEmpty();
        assertThat(withFinal.getFinalPeriodBasis()).contains(SIMPLE);
        assertThat(withFinal.withoutFinalPeriodBasis()).isEqualTo(PERIODIC);
        assertThat(new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL,
            SIMPLE)).isEqualTo(withFinal);
        assertThatNullPointerException().isThrownBy(() -> PERIODIC.withFinalPeriodBasis(null))
            .withMessageContaining("newFinalPeriodBasis");
    }

    @Test
    @DisplayName("Equality, hash code and string include the final-period basis")
    void equalityIncludesTheFinalPeriodBasis() {
        final InterestRateBasis withFinal = PERIODIC.withFinalPeriodBasis(SIMPLE);

        assertThat(withFinal).isNotEqualTo(PERIODIC).isEqualTo(PERIODIC.withFinalPeriodBasis(SIMPLE))
            .hasSameHashCodeAs(PERIODIC.withFinalPeriodBasis(SIMPLE));
        assertThat(withFinal.toString()).contains("finalPeriodBasis=");
        assertThat(PERIODIC.toString()).doesNotContain("finalPeriodBasis");
    }

    @Test
    @DisplayName("The other with methods keep it, and the basis's own factors ignore it")
    void keptAndNotUsed() {
        final InterestRateBasis withFinal = PERIODIC.withFinalPeriodBasis(SIMPLE);

        assertThat(withFinal.withFrequency(Frequency.ANNUAL).getFinalPeriodBasis()).contains(SIMPLE);
        assertThat(withFinal.withDayCount(DayCounts.ACTUAL_360).getFinalPeriodBasis()).contains(SIMPLE);
        assertThat(withFinal.withCompounding(CompoundingMethod.CONTINUOUS).getFinalPeriodBasis()).contains(SIMPLE);
        // 5% semiannually over half a year: 1.025, the periodic factor, not the simple one (the same here, so over a
        // year and a half: 1.025^3 = 1.076890625)
        assertThat(withFinal.compoundFactor(0.05, 1.5)).isCloseTo(1.076890625, within(1e-15));
    }
}
