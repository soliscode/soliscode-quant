/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.curve;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// The curve shifts and the shifted curve (F-001 requirements R-19 to R-21, design section 21.1): a parallel shift,
/// Ho's key-rate triangles (Ho, "Key Rate Durations: Measures of Interest Rate Risks", *Journal of Fixed Income* 2(2),
/// 1992), which add to the parallel shift, and `ZeroRateCurve.shifted`, an overlay on the curve's own lookups. The
/// expected values are the triangles' definition, worked by hand at each point.
@DisplayName("Curve shifts")
class CurveShiftTest {

    private static final double[] TENORS = {1.0, 2.0, 5.0, 10.0};
    private static final double SIZE = 0.0001;
    private static final LocalDate BASE = LocalDate.of(2026, 1, 15);
    /// The sum of the triangles rounds 1 − w, the two products and their sum (design section 21.1).
    private static final double ULPS = 4 * Math.ulp(SIZE);

    private static ZeroRateCurve curve(final Curve.Builder rates) {
        return new ZeroRateCurve.Builder(rates).setBaseDate(BASE).setBasis(InterestRateBases.DEFAULT)
                .addPoint(1.0, 0.03).addPoint(5.0, 0.04).addPoint(10.0, 0.05).build();
    }

    private static ZeroRateCurve linear() {
        return curve(new DiscreteCurve.Builder());
    }

    @Test
    @DisplayName("a parallel shift is its size at every time")
    void parallel() {
        final CurveShift shift = CurveShift.parallel(SIZE);
        for (final double t : new double[] {0.0, 0.5, 3.0, 40.0}) {
            assertThat(shift.shiftAt(t)).isEqualTo(SIZE);
        }
        assertThat(shift).isEqualTo(new CurveShift.Parallel(SIZE));
    }

    @Test
    @DisplayName("a triangle is its size at its tenor, falls linearly to 0 at the adjacent ones, and is flat outside")
    void triangle() {
        final CurveShift first = CurveShift.keyRate(TENORS, 0, SIZE);
        assertThat(first.shiftAt(0.25)).isEqualTo(SIZE);
        assertThat(first.shiftAt(1.0)).isEqualTo(SIZE);
        assertThat(first.shiftAt(1.25)).isCloseTo(0.75 * SIZE, within(ULPS));
        assertThat(first.shiftAt(2.0)).isZero();
        assertThat(first.shiftAt(7.0)).isZero();

        final CurveShift middle = CurveShift.keyRate(TENORS, 2, SIZE);
        assertThat(middle.shiftAt(1.5)).isZero();
        assertThat(middle.shiftAt(2.0)).isZero();
        // 3.5 is half way from 2 to 5, and 7.5 half way from 5 to 10.
        assertThat(middle.shiftAt(3.5)).isCloseTo(0.5 * SIZE, within(ULPS));
        assertThat(middle.shiftAt(5.0)).isEqualTo(SIZE);
        assertThat(middle.shiftAt(7.5)).isCloseTo(0.5 * SIZE, within(ULPS));
        assertThat(middle.shiftAt(10.0)).isZero();

        final CurveShift last = CurveShift.keyRate(TENORS, 3, SIZE);
        assertThat(last.shiftAt(7.5)).isCloseTo(0.5 * SIZE, within(ULPS));
        assertThat(last.shiftAt(10.0)).isEqualTo(SIZE);
        assertThat(last.shiftAt(30.0)).isEqualTo(SIZE);
        assertThat(last.shiftAt(0.5)).isZero();
        assertThat(last.shiftAt(Double.NaN)).isNaN();
    }

    @Test
    @DisplayName("the triangles of every index sum to the parallel shift, at, between and outside the tenors")
    void triangleSum() {
        for (double t = 0.0; t <= 12.0; t += 0.0625) {
            double sum = 0.0;
            for (int i = 0; i < TENORS.length; i++) {
                sum += CurveShift.keyRate(TENORS, i, SIZE).shiftAt(t);
            }
            assertThat(sum).as("at %s", t).isCloseTo(SIZE, within(ULPS));
        }
        // With one tenor, the triangle is the parallel shift exactly.
        for (final double t : new double[] {0.0, 3.0, 5.0, 30.0}) {
            assertThat(CurveShift.keyRate(new double[] {3.0}, 0, SIZE).shiftAt(t)).isEqualTo(SIZE);
        }
    }

    @Test
    @DisplayName("a key-rate shift copies its tenors, and is equal to another with the same tenors, index and size")
    void keyRateValue() {
        final double[] tenors = TENORS.clone();
        final CurveShift.KeyRate shift = CurveShift.keyRate(tenors, 1, SIZE);
        tenors[0] = 0.5;
        assertThat(shift.getTenors()).containsExactly(TENORS);
        shift.getTenors()[0] = 0.5;
        assertThat(shift.getTenors()).containsExactly(TENORS);
        assertThat(shift.getIndex()).isEqualTo(1);
        assertThat(shift.getSize()).isEqualTo(SIZE);
        assertThat(shift).isEqualTo(CurveShift.keyRate(TENORS, 1, SIZE))
                .hasSameHashCodeAs(CurveShift.keyRate(TENORS, 1, SIZE))
                .isNotEqualTo(CurveShift.keyRate(TENORS, 2, SIZE))
                .isNotEqualTo(CurveShift.keyRate(TENORS, 1, -SIZE));
        assertThat(shift.toString()).contains("index=1");
    }

    @Test
    @DisplayName("a shift refuses a size that is not finite and tenors or an index that are not valid, naming each")
    void refusals() {
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.parallel(Double.NaN))
                .withMessageContaining("size");
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.keyRate(TENORS, 0, Double.POSITIVE_INFINITY))
                .withMessageContaining("size");
        assertThatNullPointerException().isThrownBy(() -> CurveShift.keyRate(null, 0, SIZE))
                .withMessageContaining("tenors");
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.keyRate(new double[0], 0, SIZE))
                .withMessageContaining("tenors");
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.keyRate(new double[] {0.0, 1.0}, 0, SIZE))
                .withMessageContaining("tenors");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CurveShift.keyRate(new double[] {1.0, Double.POSITIVE_INFINITY}, 0, SIZE))
                .withMessageContaining("tenors");
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.keyRate(new double[] {2.0, 1.0}, 0, SIZE))
                .withMessageContaining("tenors");
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.keyRate(TENORS, 4, SIZE))
                .withMessageContaining("index");
        assertThatIllegalArgumentException().isThrownBy(() -> CurveShift.keyRate(TENORS, -1, SIZE))
                .withMessageContaining("index");
        assertThatNullPointerException().isThrownBy(() -> linear().shifted(null)).withMessageContaining("shift");
    }

    @Test
    @DisplayName("a shifted curve's zero rate is the curve's plus the shift, under linear and stepwise interpolation")
    void shiftedRates() {
        final ZeroRateCurve stepwise = curve(new DiscreteCurve.Builder()
                .setInterpolation(InterpolationMethods.STEPWISE));
        for (final ZeroRateCurve curve : new ZeroRateCurve[] {linear(), stepwise}) {
            final CurveShift shift = CurveShift.keyRate(TENORS, 2, SIZE);
            final ZeroRateCurve shifted = curve.shifted(shift);
            for (final double t : new double[] {0.5, 1.0, 3.5, 5.0, 7.5, 12.0}) {
                assertThat(shifted.getAtYear(t)).isEqualTo(curve.getAtYear(t) + shift.shiftAt(t));
            }
            final LocalDate date = BASE.plusYears(5);
            assertThat(shifted.getAtDate(date)).isEqualTo(curve.getAtDate(date) + SIZE);
            assertThat(shifted.getBasis()).isEqualTo(curve.getBasis());
            assertThat(shifted.getBaseDate()).isEqualTo(curve.getBaseDate());
            // The discount factors read the shifted rates.
            assertThat(shifted.discountFactor(BASE, date)).isEqualTo(
                    curve.getBasis().discountFactor(curve.getAtDate(date) + SIZE, BASE, date));
        }
        assertThat(linear().getAtYear(5.0)).isEqualTo(0.04);
    }

    /// A curve whose rates are not its points: 6% at every date, over points of 3% to 5%.
    private static final class Overriding extends ZeroRateCurve {

        Overriding() {
            super(new DiscreteCurve.Builder().addPoint(1.0, 0.03).addPoint(10.0, 0.05).build(),
                    InterestRateBases.DEFAULT, BASE);
        }

        @Override
        public double getAtDate(final LocalDate date) {
            return 0.06;
        }

        @Override
        public double getAtYear(final double years) {
            return 0.06;
        }
    }

    @Test
    @DisplayName("a subclass that overrides the lookups is shifted on its own rates, not its points")
    void subclassShifted() {
        final ZeroRateCurve shifted = new Overriding().shifted(CurveShift.parallel(SIZE));
        assertThat(shifted.getAtDate(BASE.plusYears(3))).isEqualTo(0.06 + SIZE);
        assertThat(shifted.getAtYear(3.0)).isEqualTo(0.06 + SIZE);
        // The derived curves are made from the points plus the shift, as the unshifted curve's are from its points.
        final ZeroRateCurve plain = new ZeroRateCurve(new DiscreteCurve.Builder().addPoint(1.0, 0.03)
                .addPoint(10.0, 0.05).build(), InterestRateBases.DEFAULT, BASE);
        assertThat(shifted.constantForwardCurve(BASE.plusYears(1)).getAtYear(4.0))
                .isEqualTo(plain.getAtYear(4.0) + SIZE);
        assertThat(new Overriding().constantForwardCurve(BASE.plusYears(1)).getAtYear(4.0))
                .isEqualTo(plain.getAtYear(4.0));
        assertThat(shifted.withBasis(InterestRateBases.DEFAULT).getAtYear(10.0))
                .isCloseTo(0.05 + SIZE, within(1e-15));
    }

    @Test
    @DisplayName("withBasis of a shifted curve keeps the shift at its knots, also on a base that cannot extrapolate")
    void shiftedWithBasis() {
        final ZeroRateCurve base = curve(new DiscreteCurve.Builder().setExtrapolation(ExtrapolationMethods.NONE));
        // Tenors 2 and 20: 2 lies within the base's knots and becomes one; 20 lies beyond them and does not.
        final CurveShift shift = CurveShift.keyRate(new double[] {2.0, 20.0}, 0, SIZE);
        final ZeroRateCurve shifted = base.shifted(shift);
        final ZeroRateCurve converted = shifted.withBasis(InterestRateBases.DEFAULT);
        for (final double t : new double[] {1.0, 2.0, 5.0, 10.0}) {
            assertThat(converted.getAtYear(t)).as("at %s", t).isCloseTo(shifted.getAtYear(t), within(1e-15));
        }
        assertThat(shifted.constantForwardCurve(BASE.plusYears(1)).getAtYear(2.0))
                .isEqualTo(base.getAtYear(2.0) + SIZE);
    }
}
