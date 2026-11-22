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

@DisplayName("Tests for LinearExtrapolator")
public class LinearExtrapolatorTest {

    private final double[] xValues = {1.0, 2.0, 3.0};
    private final double[] yValues = {1.0, 3.0, 2.0};

    @ParameterizedTest(name = "{index}: extrapolate[{0}] = {1}")
    @CsvSource({
        "0.0, -1.0",
        "0.5,  0.0",
        "3.5,  1.5",
        "4.0,  1.0"
    })
    public void testExtrapolate(final double x, final double y) {
        Extrapolator extrapolator = new LinearExtrapolator(xValues, yValues);
        assertEquals(y, extrapolator.extrapolate(x));
    }

    @Test
    @DisplayName("Test that extrapolate() throws on interpolation.")
    public void testExtrapolateThrowsOnInterpolation() {
        Extrapolator extrapolator = new LinearExtrapolator(xValues, yValues);
        assertThrows(IllegalArgumentException.class, () -> {
            extrapolator.extrapolate(2.5);
        });
    }
}
