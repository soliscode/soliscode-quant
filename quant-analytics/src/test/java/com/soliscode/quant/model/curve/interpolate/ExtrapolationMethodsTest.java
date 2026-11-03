package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.DiscreteCurve;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@DisplayName("Tests for InterpolationMethods")
public class ExtrapolationMethodsTest {

    private List<DiscreteCurve.Point> points = List.of(
        new DiscreteCurve.Point(1.0, 1.0),
        new DiscreteCurve.Point(2.0, 3.0),
        new DiscreteCurve.Point(3.0, 2.0)
    );

    @Test
    @DisplayName("Test that NONE creates an instance of NoExtrapolator")
    public void testNone() {
        Extrapolator extrapolator = ExtrapolationMethods.NONE.build(points);
        assertInstanceOf(NoExtrapolator.class, extrapolator);
    }

    @Test
    @DisplayName("Test that CONSTANT creates an instance of ConstantInterpolator")
    public void testStepwise() {
        Extrapolator extrapolator = ExtrapolationMethods.CONSTANT.build(points);
        assertInstanceOf(ConstantExtrapolator.class, extrapolator);
    }

    @Test
    @DisplayName("Test that LINEAR creates an instance of LinearExtrapolator")
    public void testLinear() {
        Extrapolator extrapolator = ExtrapolationMethods.LINEAR.build(points);
        assertInstanceOf(LinearExtrapolator.class, extrapolator);
    }
}
