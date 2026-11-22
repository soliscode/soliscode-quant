/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve.interpolate;


import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@DisplayName("Tests for InterpolationMethods")
public class InterpolationMethodsTest {

    private final double[] xValues = {1.0, 2.0, 3.0};
    private final double[] yValues = {1.0, 3.0, 2.0};

    @Test
    @DisplayName("Test that NONE creates an instance of NoInterpolator")
    public void testNone() {
        Interpolator interpolator = InterpolationMethods.NONE.build(xValues, yValues);
        assertInstanceOf(NoInterpolator.class, interpolator);
    }

    @Test
    @DisplayName("Test that STEPWISE creates an instance of StepwiseInterpolator")
    public void testStepwise() {
        Interpolator interpolator = InterpolationMethods.STEPWISE.build(xValues, yValues);
        assertInstanceOf(StepwiseInterpolator.class, interpolator);
    }

    @Test
    @DisplayName("Test that LINEAR creates an instance of LinearInterpolator")
    public void testLinear() {
        Interpolator interpolator = InterpolationMethods.LINEAR.build(xValues, yValues);
        assertInstanceOf(LinearInterpolator.class, interpolator);
    }
}
