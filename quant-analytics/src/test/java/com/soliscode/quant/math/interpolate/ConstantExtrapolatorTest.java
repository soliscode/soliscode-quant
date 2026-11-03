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
import com.soliscode.quant.model.curve.interpolate.ConstantExtrapolator;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.Extrapolator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Test for ConstantExtrapolator")
public class ConstantExtrapolatorTest {

    private Extrapolator testExtrapolator = ExtrapolationMethods.CONSTANT.build(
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
            new ConstantExtrapolator(null);
        });
    }

    @Test
    @DisplayName("Constructor fails on empty list")
    void testFailureOnEmptyList() {
        assertThrows(IllegalArgumentException.class, () -> {
            new ConstantExtrapolator(Collections.emptyList());
        });
    }

    @Test
    @DisplayName("Extrapolation fails on value in range")
    void testFailOnValueInRange() {
        assertThrows(IllegalArgumentException.class, () -> {
            testExtrapolator.extrapolate(4.5);
        });
    }

    public static Stream<Arguments> testCaseProvider() {
        return Stream.of(
            Arguments.of(0.5, 2.0), Arguments.of(0.1, 2.0), Arguments.of(0.0, 2.0), Arguments.of(-1.0, 2.0),
            Arguments.of(5.5, 8.0), Arguments.of(6.0, 8.0), Arguments.of(10.0, 8.0), Arguments.of(1000.0, 8.0)
        );
    }

    @ParameterizedTest(name = "for x = {0}")
    @MethodSource("testCaseProvider")
    void testExtrapolate(final double x, final double expectedY) {
        double y = testExtrapolator.extrapolate(x);
        assertEquals(expectedY, y);
    }
}
