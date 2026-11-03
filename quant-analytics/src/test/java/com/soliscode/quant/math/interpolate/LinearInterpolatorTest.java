package com.soliscode.quant.math.interpolate;

import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.model.curve.CurvePoint;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.model.curve.interpolate.Interpolator;
import com.soliscode.quant.model.curve.interpolate.LinearInterpolator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LinearInterpolatorTest {

    private Interpolator testInterpolator = InterpolationMethods.LINEAR.build(
        List.of(
            CurvePoint.of(1.0, 2.0),
            CurvePoint.of(2.0, 4.0),
            CurvePoint.of(3.0, 5.0),
            CurvePoint.of(4.0, 6.0),
            CurvePoint.of(5.0, 8.0)
        )
    );

    @Test
    @DisplayName("Constructor fails on null list")
    void testFailureOnNullList() {
        assertThrows(NullPointerException.class, () -> {
            new LinearInterpolator(null);
        });
    }

    @Test
    @DisplayName("Constructor fails on empty list")
    void testFailureOnEmptyList() {
        assertThrows(IllegalArgumentException.class, () -> {
            new LinearInterpolator(Collections.emptyList());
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
