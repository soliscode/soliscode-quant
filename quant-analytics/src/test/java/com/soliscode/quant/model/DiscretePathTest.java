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
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.time.series.DateSeries;
import com.soliscode.quant.time.series.DoubleDateSeries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// Whether a discrete path is constant: each sampled value holds until the next, so a path with one value is constant
/// and a path with two is not. Until #25 both paths answered the reverse. And the value at a date: the one sampled at
/// the latest date on or before it, refused before the first, with one value to a date (#58).
@DisplayName("Tests for DiscreteFactorPath and DiscreteRatePath")
public class DiscretePathTest {

    private static final LocalDate FIRST = LocalDate.of(2024, 1, 2);
    private static final LocalDate SECOND = LocalDate.of(2024, 7, 1);

    private static DiscreteFactorPath<Double> factorPath(final LocalDate... dates) {
        DateSeries.Builder<Double> series = DateSeries.builder();
        double value = 0.20;
        for (final LocalDate date : dates) {
            series.add(date, value);
            value += 0.05;
        }
        return new DiscreteFactorPath<>(series.build());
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

    @Test
    @DisplayName("a factor path gives the value sampled on or before a date")
    void factorPathGivesTheValueAsOfADate() {
        // A lookup returns a value as it was stored, so the comparisons are exact.
        DiscreteFactorPath<Double> path = factorPath(FIRST, SECOND);
        assertThat(path.getAtDate(FIRST)).isEqualTo(0.20);
        assertThat(path.getAtDate(SECOND.minusDays(1))).isEqualTo(0.20);
        assertThat(path.getAtDate(SECOND)).isEqualTo(0.25);
        assertThat(path.getAtDate(SECOND.plusYears(1))).isEqualTo(0.25);
    }

    @Test
    @DisplayName("a factor path refuses a date before its first, naming the date")
    void factorPathRefusesADateBeforeItsFirst() {
        assertThatIllegalArgumentException().isThrownBy(() -> factorPath(FIRST).getAtDate(FIRST.minusDays(1)))
            .withMessageStartingWith("date: ");
        assertThatIllegalArgumentException().isThrownBy(() -> factorPath().getAtDate(FIRST))
            .withMessageStartingWith("date: ");
    }

    @Test
    @DisplayName("a rate path gives the rate sampled on or before a date")
    void ratePathGivesTheRateAsOfADate() {
        DiscreteRatePath path = ratePath(FIRST, SECOND);
        assertThat(path.getAtDate(SECOND.minusDays(1))).isEqualTo(0.03);
        assertThat(path.getAtDate(SECOND)).isEqualTo(0.04);
        assertThat(path.getRateAtDate(SECOND.plusDays(1)).getAnnualRate()).isEqualTo(0.04);
    }

    @Test
    @DisplayName("a rate path refuses a date before its first, naming the date")
    void ratePathRefusesADateBeforeItsFirst() {
        assertThatIllegalArgumentException().isThrownBy(() -> ratePath(SECOND).getAtDate(FIRST))
            .withMessageStartingWith("date: ");
        assertThatIllegalArgumentException().isThrownBy(() -> ratePath(SECOND).getRateAtDate(FIRST))
            .withMessageStartingWith("date: ");
    }

    @Test
    @DisplayName("a rate path's builder refuses a second rate at a date, naming the date")
    void ratePathBuilderRefusesASecondRateAtADate() {
        DiscreteRatePath.Builder builder = new DiscreteRatePath.Builder().add(FIRST, 0.03);
        assertThatIllegalArgumentException().isThrownBy(() -> builder.add(FIRST, 0.04))
            .withMessage("date: a rate was already added at " + FIRST);
    }

    @Test
    @DisplayName("a path holds its values in date order whatever order they were given in")
    void pathsHoldValuesInDateOrder() {
        Map<LocalDate, Double> descending = new TreeMap<>(Comparator.reverseOrder());
        descending.put(FIRST, 0.20);
        descending.put(SECOND, 0.25);
        assertThat(new DiscreteFactorPath<>(DateSeries.copyOf(descending)).getAtDate(SECOND.minusDays(1)))
            .isEqualTo(0.20);
        assertThat(new DiscreteRatePath(DoubleDateSeries.copyOf(descending), FIRST, InterestRateBases.DEFAULT)
            .getAtDate(SECOND)).isEqualTo(0.25);
        assertThat(DiscreteFactorPath.ofDoubles(DoubleDateSeries.copyOf(descending)).getAtDate(SECOND.plusDays(1)))
            .isEqualTo(0.25);
    }

    @Test
    @DisplayName("a path of doubles holds each value until the next, refuses a date before the first, and is "
        + "constant with one value")
    void doublePath() {
        FactorPath<Double> path = DiscreteFactorPath.ofDoubles(
            DoubleDateSeries.builder().add(FIRST, 0.20).add(SECOND, 0.25).build());
        assertThat(path.getAtDate(FIRST)).isEqualTo(0.20);
        assertThat(path.getAtDate(SECOND.minusDays(1))).isEqualTo(0.20);
        assertThat(path.getAtDate(SECOND)).isEqualTo(0.25);
        assertThat(path.isConstant()).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> path.getAtDate(FIRST.minusDays(1)))
            .withMessageContaining(FIRST.minusDays(1).toString());
        assertThat(DiscreteFactorPath.ofDoubles(DoubleDateSeries.builder().add(FIRST, 0.2).build()).isConstant())
            .isTrue();
    }

    @Test
    @DisplayName("a rate path does not change when its builder or the map it was copied from changes afterwards")
    void pathsDoNotChangeWithTheirInputs() {
        DiscreteRatePath.Builder builder = new DiscreteRatePath.Builder()
            .setBaseDate(FIRST)
            .setBasis(InterestRateBases.DEFAULT)
            .add(FIRST, 0.03);
        DiscreteRatePath built = builder.build();
        builder.add(SECOND, 0.05);
        assertThat(built.getAtDate(SECOND)).isEqualTo(0.03);
        assertThat(built.isConstant()).isTrue();

        Map<LocalDate, Double> values = new TreeMap<>(Map.of(FIRST, 0.20));
        FactorPath<Double> copied = new DiscreteFactorPath<>(DateSeries.copyOf(values));
        values.put(FIRST, 0.99);
        values.put(SECOND, 0.50);
        assertThat(copied.getAtDate(SECOND)).isEqualTo(0.20);
    }
}
