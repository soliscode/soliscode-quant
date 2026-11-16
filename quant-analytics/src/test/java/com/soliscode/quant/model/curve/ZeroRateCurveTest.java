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

import java.time.LocalDate;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// Forward rates and discount factors from a [ZeroRateCurve], against hand calculations.
///
/// The curve holds annually compounded zero rates R(t) with knots (1, 3%), (2, 4%) and (3, 4.5%), linear between
/// them and constant beyond. Its basis is 30/360 (ISDA 2006 Definitions, section 4.16(f)), so a date a whole number of
/// years after the base date is that number of years away.
///
/// The hand calculations use the no-arbitrage relations between zero rates (Hull, *Options, Futures, and Other
/// Derivatives*, chapter 4, "Interest Rates", on zero rates and forward rates), written for annual compounding:
/// - the discount factor from the base date to t is P(t) = (1 + R(t))^−t;
/// - the forward rate F from t1 to t2 satisfies (1 + R(t2))^t2 = (1 + R(t1))^t1 (1 + F)^(t2 − t1);
/// - the discount factor from a later settle date s to t is P(t) / P(s), each with its own zero rate. With a spread z
///   added to every zero rate it is (1 + R(s) + z)^s / (1 + R(t) + z)^t, the formula of
///   [ZeroRateCurve#discountFactor(LocalDate, LocalDate, double)].
///
/// Until #25 `forwardRate` took its second argument as the end time where its Javadoc says the tenor, and the
/// discount factor from a settle date other than the base date used the rate at the cashflow date for both ends,
/// (1 + R(t))^−t.
@DisplayName("Tests for ZeroRateCurve forward rates and discount factors")
public class ZeroRateCurveTest {

    private static final double TOLERANCE = 1e-13;

    private static final LocalDate BASE = LocalDate.of(2020, 1, 15);

    private static final InterestRateBasis BASIS =
        new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.ANNUAL);

    private static ZeroRateCurve curve() {
        Curve rates = new DiscreteCurve.Builder()
            .setInterpolation(InterpolationMethods.LINEAR)
            .setExtrapolation(ExtrapolationMethods.CONSTANT)
            .addPoint(1.0, 0.03)
            .addPoint(2.0, 0.04)
            .addPoint(3.0, 0.045)
            .build();
        return new ZeroRateCurve(rates, BASIS, BASE);
    }

    @Test
    @DisplayName("the forward rate from 1 year for a 1-year tenor is the rate from 1 to 2 years")
    void forwardRateOneYearTenor() {
        // 1.04^2 / 1.03 - 1
        assertThat(curve().forwardRate(1.0, 1.0)).isCloseTo(0.050097087378640826, within(TOLERANCE));
    }

    @Test
    @DisplayName("the forward rate from 1 year for a 2-year tenor is the rate from 1 to 3 years")
    void forwardRateTwoYearTenor() {
        // (1.045^3 / 1.03)^(1/2) - 1
        assertThat(curve().forwardRate(1.0, 2.0)).isCloseTo(0.05258171972490033, within(TOLERANCE));
    }

    @Test
    @DisplayName("a forward rate between knots uses the interpolated and extrapolated zero rates")
    void forwardRateOffKnots() {
        // From 0.5 years (R = 3%, constant below the first knot) to 1.5 years (R = 3.5%, interpolated):
        // 1.035^1.5 / 1.03^0.5 - 1
        assertThat(curve().forwardRate(0.5, 1.0)).isCloseTo(0.037509094591089864, within(TOLERANCE));
    }

    @Test
    @DisplayName("the forward rate from a date for a tenor in years is the rate from that date to date + tenor")
    void forwardRateFromDate() {
        assertThat(curve().forwardRate(BASE.plusYears(1), 1.0)).isCloseTo(0.050097087378640826, within(TOLERANCE));
        assertThat(curve().forwardRate(BASE.plusYears(1), 2.0)).isCloseTo(0.05258171972490033, within(TOLERANCE));
    }

    @Test
    @DisplayName("the forward rate between two dates is the rate from the first to the second")
    void forwardRateBetweenDates() {
        assertThat(curve().forwardRate(BASE.plusYears(1), BASE.plusYears(3)))
            .isCloseTo(0.05258171972490033, within(TOLERANCE));
    }

    @Test
    @DisplayName("from the base date, the forward rate for a tenor is the zero rate at the tenor")
    void forwardRateFromBaseIsZeroRate() {
        assertThat(curve().forwardRate(0.0, 2.0)).isCloseTo(0.04, within(TOLERANCE));
    }

    @Test
    @DisplayName("a forward rate for a tenor of zero or less is refused")
    void forwardRateRefusesNonPositiveTenor() {
        assertThatIllegalArgumentException().isThrownBy(() -> curve().forwardRate(1.0, 0.0))
            .withMessageContaining("tenorYears");
        assertThatIllegalArgumentException().isThrownBy(() -> curve().forwardRate(BASE, -1.0))
            .withMessageContaining("tenorYears");
    }

    @Test
    @DisplayName("from the base date, the discount factor is (1 + R(t))^-t")
    void discountFactorFromBase() {
        // 1.045^-3
        assertThat(curve().discountFactor(BASE, BASE.plusYears(3))).isCloseTo(0.8762966040549094, within(TOLERANCE));
    }

    @Test
    @DisplayName("from a settle date after the base date, the discount factor is P(base, t) / P(base, s)")
    void discountFactorFromLaterSettle() {
        // 1.03^1 / 1.045^3
        double expected = 0.9025855021765566;
        assertThat(curve().discountFactor(BASE.plusYears(1), BASE.plusYears(3))).isCloseTo(expected, within(TOLERANCE));
        assertThat(curve().discountFactor(BASE.plusYears(1), BASE.plusYears(3), 0.0))
            .isCloseTo(expected, within(TOLERANCE));
        assertThat(curve().discountFactor(1.0, 3.0, 0.0)).isCloseTo(expected, within(TOLERANCE));
    }

    @Test
    @DisplayName("with a spread, each end's zero rate is shifted by the spread")
    void discountFactorWithSpread() {
        // 1.04^1 / 1.055^3
        double expected = 0.8856782107511756;
        assertThat(curve().discountFactor(BASE.plusYears(1), BASE.plusYears(3), 0.01))
            .isCloseTo(expected, within(TOLERANCE));
        assertThat(curve().discountFactor(1.0, 3.0, 0.01)).isCloseTo(expected, within(TOLERANCE));
    }

    @Test
    @DisplayName("the discount factor carries its derivative with respect to the spread")
    void discountFactorDerivative() {
        DerivativeStructure spread = new DSFactory(1, 1).variable(0, 0.01);
        DerivativeStructure df = curve().discountFactor(BASE.plusYears(1), BASE.plusYears(3), spread);
        assertThat(df.getValue()).isCloseTo(0.8856782107511756, within(TOLERANCE));
        // D (1 / 1.04 - 3 / 1.055)
        assertThat(df.getPartialDerivative(1)).isCloseTo(-1.6669025749190465, within(TOLERANCE));
    }

    /// Until #33 `withBasis` rebuilt the curve with a builder of the default methods, linear and constant, whatever
    /// the curve's own. In the same basis each rate converts to itself.
    @Test
    @DisplayName("withBasis keeps the curve's interpolation and extrapolation methods")
    void withBasisKeepsTheMethods() {
        Curve rates = new DiscreteCurve.Builder()
            .setInterpolation(InterpolationMethods.STEPWISE)
            .setExtrapolation(ExtrapolationMethods.LINEAR)
            .addPoint(1.0, 0.03)
            .addPoint(2.0, 0.04)
            .addPoint(3.0, 0.045)
            .build();
        ZeroRateCurve converted = new ZeroRateCurve(rates, BASIS, BASE).withBasis(BASIS);
        assertThat(converted.getAtYear(2.0)).isCloseTo(0.04, within(TOLERANCE));
        // Stepwise: the rate at 1 year holds to 2 years. Linear interpolation would give 0.035.
        assertThat(converted.getAtYear(1.5)).isCloseTo(0.03, within(TOLERANCE));
        // Linear beyond 3 years, along the last two knots: 0.04 + (4 - 2) * (0.045 - 0.04) / (3 - 2)
        assertThat(converted.getAtYear(4.0)).isCloseTo(0.05, within(TOLERANCE));
    }
}
