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

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.collection.series.ArraySeries;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;

/// Whether a discrete path is constant: each sampled value holds until the next, so a path with one value is constant
/// and a path with two is not. Until #25 both paths answered the reverse.
@DisplayName("Tests for DiscreteFactorPath and DiscreteRatePath isConstant")
public class DiscretePathTest {

    private static final LocalDate FIRST = LocalDate.of(2024, 1, 2);
    private static final LocalDate SECOND = LocalDate.of(2024, 7, 1);

    private static DiscreteFactorPath<Double> factorPath(final LocalDate... dates) {
        ArraySeries<LocalDate, Double> series = new ArraySeries<>();
        double value = 0.20;
        for (final LocalDate date : dates) {
            series.add(date, value);
            value += 0.05;
        }
        return new DiscreteFactorPath<>(series);
    }

    private static DiscreteRatePath ratePath(final LocalDate... dates) {
        DiscreteRatePath.Builder builder = new DiscreteRatePath.Builder()
            .setBaseDate(FIRST)
            .setBasis(InterestRateBases.DEFAULT);
        double rate = 0.03;
        for (final LocalDate date : dates) {
            builder.add(date, rate);
            rate += 0.01;
        }
        return builder.build();
    }

    @Test
    @DisplayName("a factor path with one value is constant")
    void factorPathWithOneValueIsConstant() {
        assertThat(factorPath(FIRST).isConstant()).isTrue();
    }

    @Test
    @DisplayName("a factor path with two values is not constant")
    void factorPathWithTwoValuesIsNotConstant() {
        assertThat(factorPath(FIRST, SECOND).isConstant()).isFalse();
    }

    @Test
    @DisplayName("a rate path with one value is constant")
    void ratePathWithOneValueIsConstant() {
        assertThat(ratePath(FIRST).isConstant()).isTrue();
    }

    @Test
    @DisplayName("a rate path with two values is not constant")
    void ratePathWithTwoValuesIsNotConstant() {
        assertThat(ratePath(FIRST, SECOND).isConstant()).isFalse();
    }
}
