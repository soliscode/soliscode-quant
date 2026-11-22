/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@DisplayName("Tests for InterpolationMethods")
public class ExtrapolationMethodsTest {

    private final double[] xValues = {1.0, 2.0, 3.0};
    private final double[] yValues = {1.0, 3.0, 2.0};

    @Test
    @DisplayName("Test that NONE creates an instance of NoExtrapolator")
    public void testNone() {
        Extrapolator extrapolator = ExtrapolationMethods.NONE.build(xValues, yValues);
        assertInstanceOf(NoExtrapolator.class, extrapolator);
    }

    @Test
    @DisplayName("Test that CONSTANT creates an instance of ConstantInterpolator")
    public void testStepwise() {
        Extrapolator extrapolator = ExtrapolationMethods.CONSTANT.build(xValues, yValues);
        assertInstanceOf(ConstantExtrapolator.class, extrapolator);
    }

    @Test
    @DisplayName("Test that LINEAR creates an instance of LinearExtrapolator")
    public void testLinear() {
        Extrapolator extrapolator = ExtrapolationMethods.LINEAR.build(xValues, yValues);
        assertInstanceOf(LinearExtrapolator.class, extrapolator);
    }
}
