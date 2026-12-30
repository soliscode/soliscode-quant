/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Tests for PartialExercisePortion")
public class PartialExercisePortionTest {

    private static Stream<Arguments> getArgsProvider()  {
        return Stream.of(
            //           Partial, Remaining, None,   Proportional,  Full
            Arguments.of(0.0,     100.0,     0.0,    0.0,           100.0),
            Arguments.of(100.0,   100.0,     0.0,    100.0,         100.0),
            Arguments.of(10.0,    100.0,      0.0,   10.0,          100.0)
        );
    }

    @ParameterizedTest
    @MethodSource("getArgsProvider")
    public void testNone(final double partial, final double remaining, final double none,
            final double proportional, final double full) {
        double portion = PartialExercisePortion.NONE.exerciseAmount(partial, remaining);
        assertThat(portion).isEqualTo(none);
    }

    @ParameterizedTest
    @MethodSource("getArgsProvider")
    public void testProportional(final double partial, final double remaining, final double none,
            final double proportional, final double full) {
        double portion = PartialExercisePortion.PROPORTIONAL.exerciseAmount(partial, remaining);
        assertThat(portion).isEqualTo(proportional);
    }

    @ParameterizedTest
    @MethodSource("getArgsProvider")
    public void tesFull(final double partial, final double remaining, final double none,
            final double proportional, final double full) {
        double portion = PartialExercisePortion.FULL.exerciseAmount(partial, remaining);
        assertThat(portion).isEqualTo(full);
    }

    @ParameterizedTest
    @CsvSource({"100.5, 100.0", "NaN, 100.0", "10.0, NaN"})
    @DisplayName("A proportional exercise of more than what remains, or of a NaN amount, is refused, naming both")
    void proportionalRefusesMoreThanRemains(final double partial, final double remaining) {
        assertThatThrownBy(() -> PartialExercisePortion.PROPORTIONAL.exerciseAmount(partial, remaining))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("partialNotionalAmount")
            .hasMessageContaining("remainingNotionalAmount");
    }

    @Test
    @DisplayName("A proportional exercise of what remains, but for rounding, is of what remains")
    void proportionalOfAllButForRounding() {
        assertThat(PartialExercisePortion.PROPORTIONAL.exerciseAmount(20.0, 19.999999999999996))
            .isEqualTo(19.999999999999996);
        assertThat(PartialExercisePortion.PROPORTIONAL.exerciseAmount(0.1, 0.10000000000000009))
            .isEqualTo(0.10000000000000009);
    }
}
