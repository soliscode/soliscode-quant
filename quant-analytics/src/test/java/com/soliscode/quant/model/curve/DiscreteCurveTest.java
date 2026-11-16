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

import java.lang.management.ManagementFactory;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.model.curve.interpolate.LinearInterpolator;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/// Lookups on a [DiscreteCurve] at, between and beyond its knots.
///
/// Until #25 a point below the first knot was extrapolated with the higher extrapolator: the binary search's insertion
/// point there is 0, and the lower branch tested for a negative one. The curves here use a different method at each
/// end, so each end shows which extrapolator answered. The expected values are worked by hand from the knots
/// (1, 0.02), (2, 0.03) and (3, 0.05).
///
/// And since #33 a curve is immutable: until then `build()` handed the builder's own list of points to the curve, so a
/// later `addPoint` or `setLastPoint` on the builder changed every curve built from it, and the curve had public
/// `addPoint` and `setPoint` of its own.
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

    @Test
    @DisplayName("a built curve does not change when its builder changes afterwards")
    void builtCurveDoesNotChangeWithItsBuilder() {
        DiscreteCurve.Builder builder = new DiscreteCurve.Builder().addPoint(1.0, 0.02).addPoint(2.0, 0.03);
        Curve curve = builder.build();
        builder.setLastPoint(2.0, 0.09).addPoint(3.0, 0.05).setInterpolation(InterpolationMethods.STEPWISE);
        assertThat(curve.getY(2.0)).isEqualTo(0.03);
        // Still linear, and still constant beyond 2: 0.02 + (1.5 - 1) * (0.03 - 0.02) / (2 - 1)
        assertThat(curve.getY(1.5)).isCloseTo(0.025, within(TOLERANCE));
        assertThat(curve.getY(3.0)).isEqualTo(0.03);
        assertThat(curve.getKnotXValues()).containsExactly(1.0, 2.0);
    }

    @Test
    @DisplayName("a curve's builder holds its points and methods, and changing it does not change the curve")
    void builderOfACurve() {
        Curve curve = curve(new DiscreteCurve.Builder().setInterpolation(InterpolationMethods.STEPWISE)
            .setHigherExtrapolation(ExtrapolationMethods.LINEAR));
        Curve.Builder builder = curve.builder();
        Curve rebuilt = builder.build();
        assertThat(rebuilt.getKnotXValues()).containsExactly(1.0, 2.0, 3.0);
        // Stepwise between the knots, and linear above them: 0.03 + (4 - 2) * (0.05 - 0.03) / (3 - 2)
        assertThat(rebuilt.getY(1.5)).isEqualTo(0.02);
        assertThat(rebuilt.getY(4.0)).isCloseTo(0.07, within(TOLERANCE));

        Curve changed = builder.addPoint(4.0, 0.06).setLastPoint(4.0, 0.08).build();
        assertThat(changed.getY(4.0)).isEqualTo(0.08);
        assertThat(curve.getKnotXValues()).containsExactly(1.0, 2.0, 3.0);
        assertThat(curve.getY(4.0)).isCloseTo(0.07, within(TOLERANCE));
        assertThat(curve.builder().clearPoints().addPoint(5.0, 0.01).build().getKnotXValues()).containsExactly(5.0);
    }

    @Test
    @DisplayName("withLastKnot gives a new curve with the last knot moved, and leaves this one as it was")
    void withLastKnot() {
        Curve curve = curve(new DiscreteCurve.Builder());
        Curve moved = curve.withLastKnot(0.07);
        assertThat(moved.getY(3.0)).isEqualTo(0.07);
        // Linear between the moved knot and the one before it: 0.03 + (2.5 - 2) * (0.07 - 0.03) / (3 - 2)
        assertThat(moved.getY(2.5)).isCloseTo(0.05, within(TOLERANCE));
        assertThat(moved.getY(1.0)).isEqualTo(0.02);
        assertThat(curve.getY(3.0)).isEqualTo(0.05);
        // 0.03 + (2.5 - 2) * (0.05 - 0.03) / (3 - 2)
        assertThat(curve.getY(2.5)).isCloseTo(0.04, within(TOLERANCE));
    }

    @Test
    @DisplayName("the knots a curve returns are copies, and changing them does not change the curve")
    void knotsAreCopies() {
        DiscreteCurve curve = (DiscreteCurve) curve(new DiscreteCurve.Builder());
        double[] xValues = curve.getKnotXValues();
        double[] yValues = curve.getKnotYValues();
        xValues[0] = 0.5;
        yValues[0] = 0.99;
        assertThat(curve.getKnotXValues()).containsExactly(1.0, 2.0, 3.0);
        assertThat(curve.getKnotYValues()).containsExactly(0.02, 0.03, 0.05);
        assertThat(curve.getY(1.0)).isEqualTo(0.02);
    }

    @Test
    @DisplayName("an interpolator does not change when the arrays it was built on change")
    void interpolatorCopiesItsArrays() {
        double[] xValues = {1.0, 2.0};
        double[] yValues = {0.02, 0.03};
        LinearInterpolator interpolator = new LinearInterpolator(xValues, yValues);
        xValues[1] = 3.0;
        yValues[1] = 0.10;
        // 0.02 + (1.5 - 1) * (0.03 - 0.02) / (2 - 1)
        assertThat(interpolator.interpolate(0, 1, 1.5)).isCloseTo(0.025, within(TOLERANCE));
        assertThatIllegalArgumentException().isThrownBy(() -> new LinearInterpolator(
            new double[] {2.0, 1.0}, new double[] {0.03, 0.02})).withMessageStartingWith("xValues: ");
        assertThatIllegalArgumentException().isThrownBy(() -> new LinearInterpolator(
            new double[] {1.0, 2.0}, new double[] {0.02})).withMessageStartingWith("yValues: ");
    }

    @Test
    @DisplayName("the builder refuses no points, two points at one x, an x that is not finite, and no point to set")
    void builderRefusals() {
        assertThatExceptionOfType(IncompleteBuilderException.class)
            .isThrownBy(() -> new DiscreteCurve.Builder().build());
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new DiscreteCurve.Builder().addPoint(1.0, 0.02).addPoint(1.0, 0.03).build())
            .withMessageStartingWith("points: ");
        assertThatIllegalArgumentException().isThrownBy(() -> new DiscreteCurve.Builder().addPoint(Double.NaN, 0.02))
            .withMessageStartingWith("years: ");
        assertThatIllegalStateException().isThrownBy(() -> new DiscreteCurve.Builder().setLastPoint(1.0, 0.02));
    }

    @Test
    @DisplayName("a lookup allocates nothing")
    void lookupAllocatesNothing() {
        Curve curve = curve(new DiscreteCurve.Builder().setLowerExtrapolation(ExtrapolationMethods.LINEAR));
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        assumeTrue(threads.isThreadAllocatedMemorySupported() && threads.isThreadAllocatedMemoryEnabled(),
            "the JVM measures each thread's allocation");
        double sum = lookups(curve);
        long before = threads.getCurrentThreadAllocatedBytes();
        sum += lookups(curve);
        long allocated = threads.getCurrentThreadAllocatedBytes() - before;
        // 100,000 lookups at, between and beyond the knots. A boxed Double or a search key for each would be
        // more than a megabyte; the bound leaves room for the measurement itself.
        assertThat(allocated).isLessThan(1_024L);
        assertThat(sum).isPositive();
    }

    private static double lookups(final Curve curve) {
        double sum = 0.0;
        for (int i = 0; i < 100_000; i++) {
            sum += curve.getY(0.25 * (i % 17));
        }
        return sum;
    }

    @Test
    @DisplayName("interpolation and linear extrapolation keep the order of operations they had before #33")
    void sameOrderOfOperations() {
        Curve curve = new DiscreteCurve.Builder().setExtrapolation(ExtrapolationMethods.LINEAR)
            .addPoint(5.0, 0.047).addPoint(7.0, 0.0481).addPoint(10.0, 0.049).build();
        // y0 + (x - x0) * (y1 - y0) / (x1 - x0), evaluated left to right. Computing the slope first gives
        // 0.048271 here, a unit in the last place from 0.048270999999999994.
        assertThat(curve.getY(7.57)).isEqualTo(0.0481 + (7.57 - 7.0) * (0.049 - 0.0481) / (10.0 - 7.0));
        // Above the last knot, along the last two from the one before the last.
        assertThat(curve.getY(12.3)).isEqualTo(0.0481 + (12.3 - 7.0) * (0.049 - 0.0481) / (10.0 - 7.0));
        assertThat(curve.getY(4.1)).isEqualTo(0.047 + (4.1 - 5.0) * (0.0481 - 0.047) / (7.0 - 5.0));
    }

    @Test
    @DisplayName("a copy of a rate curve builder does not share its points with the original")
    void rateCurveBuilderCopy() {
        ZeroRateCurve.Builder original = new ZeroRateCurve.Builder()
            .setBaseDate(LocalDate.of(2024, 1, 31)).addPoint(1.0, 0.02);
        ZeroRateCurve.Builder copy = original.copy().addPoint(2.0, 0.03);
        assertThat(original.build().getAtYear(2.0)).isEqualTo(0.02);
        assertThat(copy.build().getAtYear(2.0)).isEqualTo(0.03);
    }

    @Test
    @DisplayName("two dates at the same number of years are refused when the curve is built")
    void twoDatesAtOneYearFractionAreRefused() {
        // 30/360 ISDA (ISDA 2006 Definitions, section 4.16(f)): from 31 January, D1 is 30, and 31 May has D2 = 30
        // because D1 > 29, so 30 and 31 May are both 120/360 years away. The user's decision on #33.
        ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder()
            .setBasis(new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.ANNUAL))
            .setBaseDate(LocalDate.of(2024, 1, 31))
            .addPoint(LocalDate.of(2024, 5, 30), 0.040)
            .addPoint(LocalDate.of(2024, 5, 31), 0.041);
        assertThatIllegalArgumentException().isThrownBy(builder::build).withMessageStartingWith("points: ");
    }
}
