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

package com.soliscode.quant.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.Symbol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Tests for [Scenario]'s factor lookups.
@DisplayName("Tests for Scenario")
public class ScenarioTest {

    private static final Symbol<Double> RATE = Symbol.of("ScenarioTest rate", Double.class);

    /// `getFactor` returns `null` for a factor the scenario lacks, as its Javadoc says.
    @Test
    @DisplayName("getFactor returns null for a missing factor")
    public void testGetFactorOfMissingFactorIsNull() {
        assertThat(Scenario.empty().getFactor(RATE)).isNull();
    }

    /// `requireFactor` returns a factor the scenario holds, including one set by `overrideFactor`.
    @Test
    @DisplayName("requireFactor returns a factor the scenario holds")
    public void testRequireFactorReturnsTheFactor() {
        final Scenario scenario = Scenario.empty().overrideFactor(RATE, 0.05);

        assertThat(scenario.requireFactor(RATE)).isEqualTo(0.05);
    }

    /// A missing factor is refused where it is looked up with a [MissingFactorException] carrying the symbol and
    /// naming it; before #5 the analytics took the `null` and failed later with a `NullPointerException`, and before
    /// #56 the exception was a plain `NoSuchElementException`.
    @Test
    @DisplayName("requireFactor refuses a missing factor with MissingFactorException, naming the symbol")
    public void testRequireFactorRefusesMissingFactor() {
        assertThatThrownBy(() -> Scenario.empty().requireFactor(RATE))
                .isInstanceOfSatisfying(MissingFactorException.class,
                        e -> assertThat(e.getFactorKey()).isEqualTo(RATE))
                .hasMessageContaining(RATE.getKey());
    }
}
