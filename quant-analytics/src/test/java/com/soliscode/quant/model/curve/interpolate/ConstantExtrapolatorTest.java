/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for ConstantExtrapolator")
public class ConstantExtrapolatorTest {

    private final double[] xValues = {1.0, 2.0, 3.0};
    private final double[] yValues = {1.0, 3.0, 2.0};

    @ParameterizedTest(name = "{index}: extrapolate[{0}] = {1}")
    @CsvSource({
        "0.5,  1.0",
        "0.99, 1.0",
        "3.01, 2.0",
        "3.5,  2.0"
    })
    public void testExtrapolate(final double x, final double y) {
        Extrapolator extrapolator = new ConstantExtrapolator(xValues, yValues);
        assertEquals(y, extrapolator.extrapolate(x));
    }

    @Test
    @DisplayName("Test that extrapolate() throws on interpolation.")
    public void testExtrapolateThrowsOnInterpolation() {
        Extrapolator extrapolator = new ConstantExtrapolator(xValues, yValues);
        assertThrows(IllegalArgumentException.class, () -> {
            extrapolator.extrapolate(2.5);
        });
    }
}
