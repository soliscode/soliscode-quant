/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time;

import java.util.Arrays;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrequencyTest {

    @ParameterizedTest
    @EnumSource(Frequency.class)
    void testNameIsNotEmpty(final Frequency frequency) {
        assertNotEquals("", frequency.getName());
    }

    @ParameterizedTest
    @EnumSource(Frequency.class)
    void testNameIsUnique(final Frequency frequency) {
        long countOfName = Arrays.asList(Frequency.values()).stream()
                .filter(f -> f.getName().equals(frequency.getName()))
                .count();
        assertEquals(1, countOfName);
    }

    @ParameterizedTest
    @EnumSource(Frequency.class)
    void testTimesPerYearIsUnique(final Frequency frequency) {
        assertEquals(1, Arrays.asList(Frequency.values())
            .stream().filter(f -> f.getTimesPerYear() == frequency.getTimesPerYear())
            .count());
    }

    @ParameterizedTest
    @EnumSource(Frequency.class)
    void testYearFractionIsUnique(final Frequency frequency) {
        assertEquals(1, Arrays.asList(Frequency.values())
            .stream().filter(f -> f.getYearFraction() == frequency.getYearFraction())
            .count());
    }

    @ParameterizedTest
    @EnumSource(Frequency.class)
    void testYearFractionIsNotZero(final Frequency frequency) {
        if (frequency != Frequency.AT_MATURITY) {
            assertNotEquals(0.0, frequency.getYearFraction());
        }
    }

    @ParameterizedTest
    @EnumSource(Frequency.class)
    void testYearFractionNotMoreThanThanOne(final Frequency frequency) {
        assertTrue(frequency.getYearFraction() <= 1.0);
    }
}
