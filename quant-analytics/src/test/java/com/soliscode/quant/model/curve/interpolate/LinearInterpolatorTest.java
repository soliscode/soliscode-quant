/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for LinearInterpolator")
public class LinearInterpolatorTest {

    private final double[] xValues = {1.0, 2.0, 3.0};
    private final double[] yValues = {1.0, 3.0, 2.0};

    @ParameterizedTest(name = "{index}: extrapolate[{0}] = {1}")
    @CsvSource({
        "0, 1, 1.0, 1.0",
        "0, 1, 1.5, 2.0",
        "1, 2, 2.5, 2.5",
        "1, 2, 3.0, 2.0"
    })
    public void testInterpolate(final int low, final int high, final double x, final double y) {
        Interpolator interpolator = new LinearInterpolator(xValues, yValues);
        assertEquals(y, interpolator.interpolate(low, high, x));
    }

    @ParameterizedTest(name = "{index}: Throws in extrapolation at {2}")
    @CsvSource({
        "-1, 0, 0.5",
        "2, 3, 3.5"
    })
    public void testInterpolateThrowsOnInterpolation(final int low, final int high, final double x) {
        Interpolator interpolator = new LinearInterpolator(xValues, yValues);
        assertThrows(IllegalArgumentException.class, () -> {
            interpolator.interpolate(low, high, x);
        });
    }

    @ParameterizedTest(name = "{index}: Throws on bad x value {2}")
    @CsvSource({
        "0, 1, 0.5",
        "0, 1, 3.5"
    })
    public void testInterpolateThrowsOnBadXValue(final int low, final int high, final double x) {
        Interpolator interpolator = new LinearInterpolator(xValues, yValues);
        assertThrows(IllegalArgumentException.class, () -> {
            interpolator.interpolate(low, high, x);
        });
    }

}
