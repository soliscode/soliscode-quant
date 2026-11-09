/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.soliscode.quant.model.curve;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// Lookups on a [DiscreteCurve] at, between and beyond its knots.
///
/// Until #25 a point below the first knot was extrapolated with the higher extrapolator: the binary search's insertion
/// point there is 0, and the lower branch tested for a negative one. The curves here use a different method at each
/// end, so each end shows which extrapolator answered. The expected values are worked by hand from the knots
/// (1, 0.02), (2, 0.03) and (3, 0.05).
@DisplayName("Tests for DiscreteCurve lookups")
public class DiscreteCurveTest {

    private static final double TOLERANCE = 1e-15;

    private static Curve curve(final DiscreteCurve.Builder builder) {
        return builder.addPoint(1.0, 0.02).addPoint(2.0, 0.03).addPoint(3.0, 0.05).build();
    }

    @Test
    @DisplayName("a lookup at a knot returns the knot's value, and between knots interpolates linearly")
    void knotsAndInterpolation() {
        Curve curve = curve(new DiscreteCurve.Builder().setInterpolation(InterpolationMethods.LINEAR));
        assertThat(curve.getY(2.0)).isEqualTo(0.03);
        // 0.02 + (1.5 - 1) * (0.03 - 0.02) / (2 - 1)
        assertThat(curve.getY(1.5)).isCloseTo(0.025, within(TOLERANCE));
        // 0.03 + (2.25 - 2) * (0.05 - 0.03) / (3 - 2)
        assertThat(curve.getY(2.25)).isCloseTo(0.035, within(TOLERANCE));
    }

    @Test
    @DisplayName("below the first knot the lower extrapolator answers, and above the last the higher one")
    void constantBelowLinearAbove() {
        Curve curve = curve(new DiscreteCurve.Builder()
            .setLowerExtrapolation(ExtrapolationMethods.CONSTANT)
            .setHigherExtrapolation(ExtrapolationMethods.LINEAR));
        // Constant below: the first knot's value. The higher (linear) method would give 0.015.
        assertThat(curve.getY(0.5)).isCloseTo(0.02, within(TOLERANCE));
        assertThat(curve.getY(0.0)).isCloseTo(0.02, within(TOLERANCE));
        // Linear above, along the last two knots: 0.03 + (4 - 2) * (0.05 - 0.03) / (3 - 2)
        assertThat(curve.getY(4.0)).isCloseTo(0.07, within(TOLERANCE));
    }

    @Test
    @DisplayName("each end uses its own extrapolator when the methods are the other way round")
    void linearBelowConstantAbove() {
        Curve curve = curve(new DiscreteCurve.Builder()
            .setLowerExtrapolation(ExtrapolationMethods.LINEAR)
            .setHigherExtrapolation(ExtrapolationMethods.CONSTANT));
        // Linear below, along the first two knots: 0.02 + (0.5 - 1) * (0.03 - 0.02) / (2 - 1)
        assertThat(curve.getY(0.5)).isCloseTo(0.015, within(TOLERANCE));
        // Constant above: the last knot's value. The lower (linear) method would give 0.07.
        assertThat(curve.getY(4.0)).isCloseTo(0.05, within(TOLERANCE));
    }
}
