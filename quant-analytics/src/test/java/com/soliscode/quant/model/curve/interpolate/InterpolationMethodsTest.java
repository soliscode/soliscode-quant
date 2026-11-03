package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.DiscreteCurve;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@DisplayName("Tests for InterpolationMethods")
public class InterpolationMethodsTest {

    private List<DiscreteCurve.Point> points = List.of(
        new DiscreteCurve.Point(1.0, 1.0),
        new DiscreteCurve.Point(2.0, 3.0),
        new DiscreteCurve.Point(3.0, 2.0)
    );

    @Test
    @DisplayName("Test that NONE creates an instance of NoInterpolator")
    public void testNone() {
        Interpolator interpolator = InterpolationMethods.NONE.build(points);
        assertInstanceOf(NoInterpolator.class, interpolator);
    }

    @Test
    @DisplayName("Test that STEPWISE creates an instance of StepwiseInterpolator")
    public void testStepwise() {
        Interpolator interpolator = InterpolationMethods.STEPWISE.build(points);
        assertInstanceOf(StepwiseInterpolator.class, interpolator);
    }

    @Test
    @DisplayName("Test that LINEAR creates an instance of LinearInterpolator")
    public void testLinear() {
        Interpolator interpolator = InterpolationMethods.LINEAR.build(points);
        assertInstanceOf(LinearInterpolator.class, interpolator);
    }
}
