package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.model.curve.DiscreteCurve;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for StepwiseInterpolator")
public class StepwiseInterpolatorTest {

    private List<DiscreteCurve.Point> points = List.of(
        new DiscreteCurve.Point(1.0, 1.0),
        new DiscreteCurve.Point(2.0, 3.0),
        new DiscreteCurve.Point(3.0, 2.0)
    );

    @ParameterizedTest(name = "{index}: extrapolate[{0}] = {1}")
    @CsvSource({
        "0,  1, 1.0, 1.0",
        "0,  1, 1.5, 1.0",
        "0,  1, 1.999, 1.0"
    })
    public void testExtrapolate(final int low, final int high, final double x, final double y) {
        Interpolator interpolator = new StepwiseInterpolator(points);
        assertEquals(y, interpolator.interpolate(low, high, x));
    }

    @ParameterizedTest(name = "{index}: Throws in extrapolation at {2}")
    @CsvSource({
        "-1, 0, 0.5",
        "2, 3, 3.5"
    })
    public void testExtrapolateThrowsOnInterpolation(final int low, final int high, final double x) {
        Interpolator interpolator = new StepwiseInterpolator(points);
        assertThrows(IllegalArgumentException.class, () -> {
            interpolator.interpolate(low, high, x);
        });
    }
}
