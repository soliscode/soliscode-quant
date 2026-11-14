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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.collection.series.ParallelArraySeries;
import com.soliscode.common.collection.series.Series;
import com.soliscode.quant.rate.InterestRateBases;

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
        Series<LocalDate, Double> series = new ParallelArraySeries<>();
        double value = 0.20;
        for (final LocalDate date : dates) {
            series.put(date, value);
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
    @DisplayName("the paths refuse a series in descending date order, naming it")
    void pathsRefuseASeriesInDescendingOrder() {
        Series<LocalDate, Double> series = new ParallelArraySeries<>();
        series.put(FIRST, 0.20);
        series.put(SECOND, 0.25);
        assertThatIllegalArgumentException().isThrownBy(() -> new DiscreteFactorPath<>(series.descendingMap()))
            .withMessageStartingWith("factorSeriesArg: ");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new DiscreteRatePath(series.descendingMap(), FIRST, InterestRateBases.DEFAULT))
            .withMessageStartingWith("rateSeriesArg: ");
        Series<LocalDate, Double> reversed = new ParallelArraySeries<>(Comparator.<LocalDate>reverseOrder());
        assertThatIllegalArgumentException().isThrownBy(() -> new DiscreteFactorPath<>(reversed))
            .withMessageStartingWith("factorSeriesArg: ");
    }

    @Test
    @DisplayName("the paths accept a series ordered by the natural comparator given explicitly")
    void pathsAcceptAnExplicitNaturalOrder() {
        Series<LocalDate, Double> series = new ParallelArraySeries<>(Comparator.<LocalDate>naturalOrder());
        series.put(FIRST, 0.20);
        assertThat(new DiscreteFactorPath<>(series).getAtDate(SECOND)).isEqualTo(0.20);
    }
}
