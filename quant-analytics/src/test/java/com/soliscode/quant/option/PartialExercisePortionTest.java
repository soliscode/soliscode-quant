/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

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
}
