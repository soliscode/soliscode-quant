/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.interpolate;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.model.curve.interpolate.Interpolator;
import com.soliscode.quant.model.curve.interpolate.LinearInterpolator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LinearInterpolatorTest {

    private Interpolator testInterpolator = InterpolationMethods.LINEAR.build(
        new double[] {1.0, 2.0, 3.0, 4.0, 5.0}, new double[] {2.0, 4.0, 5.0, 6.0, 8.0}
    );

    @Test
    @DisplayName("Constructor fails on null x-coordinates")
    void testFailureOnNullList() {
        assertThrows(NullPointerException.class, () -> {
            new LinearInterpolator(null, new double[] {1.0});
        });
    }

    @Test
    @DisplayName("Constructor fails on no points")
    void testFailureOnEmptyList() {
        assertThrows(IllegalArgumentException.class, () -> {
            new LinearInterpolator(new double[0], new double[0]);
        });
    }

    public static Stream<Arguments> testCaseProvider() {
        return Stream.of(
            Arguments.of(0, 1, 1.0, 2.0),
            Arguments.of(0, 1, 1.25, 2.5),
            Arguments.of(0, 1, 1.5, 3.0),
            Arguments.of(3, 4, 4.5, 7.0),
            Arguments.of(3, 4, 5.0, 8.0)
        );
    }

    @ParameterizedTest(name = "for x = {0}")
    @MethodSource("testCaseProvider")
    void testInterpolate(final int lowerIndex, final int higherIndex, final double x, final double expectedY) {
        double y = testInterpolator.interpolate(lowerIndex, higherIndex, x);
        assertEquals(expectedY, y);
    }
}
