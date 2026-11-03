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
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.Extrapolator;
import com.soliscode.quant.model.curve.interpolate.LinearExtrapolator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LinearExtrapolatorTest {
    private Extrapolator testExtrapolator = ExtrapolationMethods.LINEAR.build(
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
            new LinearExtrapolator(null);
        });
    }

    @Test
    @DisplayName("Constructor fails on empty list")
    void testFailureOnEmptyList() {
        assertThrows(IllegalArgumentException.class, () -> {
            new LinearExtrapolator(Collections.emptyList());
        });
    }

    @Test
    @DisplayName("Extrapolation fails on value in range")
    void testFailOnValueInRange() {
        assertThrows(IllegalArgumentException.class, () -> {
            testExtrapolator.extrapolate(4.5);
        });
    }

    @Test
    @DisplayName("Extrapolation works with an array length of one")
    void testExtrapolationOnSingleValue() {
        Extrapolator extrapolator = new LinearExtrapolator(List.of(CurvePoint.of(1.0, 2.0)));
        assertEquals(2.0, extrapolator.extrapolate(3.0));
        assertEquals(2.0, extrapolator.extrapolate(0.0));
    }

    public static Stream<Arguments> testCaseProvider() {
        return Stream.of(
            Arguments.of(0.5, 1.0), Arguments.of(0.0, 0.0), Arguments.of(-1.0, -2.0), Arguments.of(-1.5, -3.0),
            Arguments.of(5.5, 9.0), Arguments.of(6.0, 10.0), Arguments.of(10.0, 18.0)
        );
    }

    @ParameterizedTest(name = "for x = {0}")
    @MethodSource("testCaseProvider")
    void testExtrapolate(final double x, final double expectedY) {
        double y = testExtrapolator.extrapolate(x);
        assertEquals(expectedY, y);
    }
}
