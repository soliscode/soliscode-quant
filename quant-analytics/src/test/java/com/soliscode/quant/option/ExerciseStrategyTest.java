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

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for ExerciseStrategy")
public class ExerciseStrategyTest {

    public static Stream<Arguments> testCaseProvider() {
        return Stream.of(
            //           Strategy,                              Policy,                 Partial Portion,
            //           isNever, isOptimal, isAlways, isNone, isProportional, isFull
            Arguments.of(ExerciseStrategy.NEVER,                ExercisePolicy.NEVER,   PartialExercisePortion.NONE,
                         true,    false,     false,    true,   false,          false),
            Arguments.of(ExerciseStrategy.OPTIMAL,              ExercisePolicy.OPTIMAL, PartialExercisePortion.NONE,
                         false,   true,      false,    true,   false,          false),
            Arguments.of(ExerciseStrategy.ALWAYS,               ExercisePolicy.ALWAYS,  PartialExercisePortion.NONE,
                         false,   false,     true,     true,   false,          false),
            Arguments.of(ExerciseStrategy.OPTIMAL_PROPORTIONAL, ExercisePolicy.OPTIMAL,
                         PartialExercisePortion.PROPORTIONAL,
                         false,   true,      false,    false,  true,           false),
            Arguments.of(ExerciseStrategy.ALWAYS_PROPORTIONAL,  ExercisePolicy.ALWAYS,
                         PartialExercisePortion.PROPORTIONAL,
                         false,   false,     true,     false,  true,           false),
            Arguments.of(ExerciseStrategy.OPTIMAL_FULL,         ExercisePolicy.OPTIMAL, PartialExercisePortion.FULL,
                         false,   true,      false,    false,  false,          true),
            Arguments.of(ExerciseStrategy.ALWAYS_FULL,          ExercisePolicy.ALWAYS,  PartialExercisePortion.FULL,
                         false,   false,     true,     false,  false,          true)
        );
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testGetPolicy(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(policy, strategy.getPolicy());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testGetPartialPortion(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(portion, strategy.getPartialPortion());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testIsNever(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(isNever, strategy.isNever());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testIsOptimal(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(isOptimal, strategy.isOptimal());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testIsAlways(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(isAlways, strategy.isAlways());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testIsNone(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(isNone, strategy.isNone());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testIsProportional(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(isProportional, strategy.isProportional());
    }

    @ParameterizedTest
    @MethodSource("testCaseProvider")
    public void testIsFull(final ExerciseStrategy strategy, final ExercisePolicy policy,
            final PartialExercisePortion portion, final boolean isNever, final boolean isOptimal,
            final boolean isAlways, final boolean isNone, final boolean isProportional, final boolean isFull) {
        assertEquals(isFull, strategy.isFull());
    }
}
