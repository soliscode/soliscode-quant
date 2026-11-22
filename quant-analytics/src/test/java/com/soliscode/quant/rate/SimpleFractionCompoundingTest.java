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
package com.soliscode.quant.rate;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.ActualOverYDayCount;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The simple-fraction compounding (F-006 design section 3.6) against 31 CFR Part 356, Appendix B, Section VI.D's
/// printed examples, each to the precision it prints, and against its formula worked outside the code with Python's
/// `decimal` (40 digits).
@DisplayName("Tests for SimpleFractionCompounding")
class SimpleFractionCompoundingTest {

    private final Compounding compounding = CompoundingMethod.SIMPLE_FRACTION;

    @Test
    @DisplayName("VI.D.1: a cash management bill of 20 days at 99.559444 has an investment rate of 8.076%")
    void appendixBSixD1() {
        // "a cash management bill issued June 1, 1990, due June 21, 1990, with a price of $99.559444 ... y = 365"
        final double years = new ActualOverYDayCount(date(1990, 6, 1)).yearFraction(date(1990, 6, 1),
            date(1990, 6, 21));
        final double rate = compounding.impliedRate(100.0 / 99.559444, years, Frequency.SEMIANNUAL);

        // "(4) i = 8.076%", printed to three places of a percent: within half a unit of the last place, 5e-6
        assertThat(rate).isCloseTo(0.08076, within(5e-6));
        // the formula i = (100 - P)/P x y/r unrounded: (0.440556 / 99.559444) x 365/20 = 0.0807572509143...
        // (decimal). The printed step "(3) i = .080756" follows from (100 - P)/P truncated to 0.004425 first
        // (0.004425 x 18.25 = 0.08075625); the example's intermediate steps are elided in the source. Tolerance
        // 1e-13: a few units of rounding in the doubles.
        assertThat(rate).isCloseTo(0.0807572509143382, within(1e-13));
    }

    @Test
    @DisplayName("VI.D.2: a 52-week bill at 92.265 has an investment rate of .082373244, by the quadratic's root")
    void appendixBSixD2() {
        // "a 52-week bill issued June 7, 1990, due June 6, 1991, with a price of $92.265000 ... r = 364 ... y = 365"
        final double years = new ActualOverYDayCount(date(1990, 6, 7)).yearFraction(date(1990, 6, 7),
            date(1991, 6, 6));
        final double rate = compounding.impliedRate(100.0 / 92.265, years, Frequency.SEMIANNUAL);

        // "(5) i = .082373244", nine places: within half a unit of the last, 5e-10
        assertThat(rate).isCloseTo(0.082373244, within(5e-10));
        // "(6) i = 8.237%"
        assertThat(rate).isCloseTo(0.08237, within(5e-6));
        // and back: P [1 + (r - y/2)(i/y)] (1 + i/2) = 100 at the printed i gives P = 92.2650000110 (decimal); the
        // printed i is rounded at 5e-10, which moves P by up to 5e-10 x dP/di (about 88), so the tolerance is 1e-7
        final double factor = compounding.compoundFactor(0.082373244, years, Frequency.SEMIANNUAL);
        assertThat(100.0 / factor).isCloseTo(92.265, within(1e-7));
    }

    @Test
    @DisplayName("The factor is periodic over whole periods and simple over the fraction, with its derivatives")
    void compoundFactorFormula() {
        // 1.5 years semiannually is three whole periods: 1.03^3 = 1.092727
        assertThat(compounding.compoundFactor(0.06, 1.5, Frequency.SEMIANNUAL)).isCloseTo(1.092727, within(1e-14));
        // 1.3 years: n = 2, phi = 0.6; 1.025^2 x (1 + 0.025 x 0.6) = 1.066384375 (decimal)
        assertThat(compounding.compoundFactor(0.05, 1.3, Frequency.SEMIANNUAL)).isCloseTo(1.066384375,
            within(1e-14));
        // 0.3 years: n = 0, simple: 1 + 0.05 x 0.3 = 1.015
        assertThat(compounding.compoundFactor(0.05, 0.3, Frequency.SEMIANNUAL)).isCloseTo(1.015, within(1e-15));

        // VI.D.2's bill at i = 0.082373244, t = 364/365, phi = 2t - 1: cf = (1 + i/2)(1 + i phi/2) =
        // 1.0838346067094050; dcf/di = (1 + i phi/2)/2 + (phi/2)(1 + i/2) = 1.0382212158520548;
        // d2cf/di2 = phi/2 = 0.4972602739726027 (decimal). Tolerance 1e-14.
        final DerivativeStructure rate = new DSFactory(1, 2).variable(0, 0.082373244);
        final DerivativeStructure factor = compounding.compoundFactor(rate, 364.0 / 365, Frequency.SEMIANNUAL);
        assertThat(factor.getValue()).isCloseTo(1.0838346067094050, within(1e-14));
        assertThat(factor.getPartialDerivative(1)).isCloseTo(1.0382212158520548, within(1e-14));
        assertThat(factor.getPartialDerivative(2)).isCloseTo(0.4972602739726027, within(1e-14));
        assertThat(compounding.discountFactor(0.082373244, 364.0 / 365, Frequency.SEMIANNUAL))
            .isCloseTo(1 / 1.0838346067094050, within(1e-14));
    }

    @Test
    @DisplayName("The implied rate inverts the factor for none, one and several whole periods")
    void impliedRateInvertsTheFactor() {
        // n = 0: linear, (1.015 - 1)/0.3 = 0.05
        assertThat(compounding.impliedRate(1.015, 0.3, Frequency.SEMIANNUAL)).isCloseTo(0.05, within(1e-14));
        // n = 2, by bisection to an interval of 1e-12: the factor 1.066384375 over 1.3 years is 5%
        assertThat(compounding.impliedRate(1.066384375, 1.3, Frequency.SEMIANNUAL)).isCloseTo(0.05, within(1e-12));
        // a whole number of periods, n = 3: 1.03^3 over 1.5 years is 6%
        assertThat(compounding.impliedRate(1.092727, 1.5, Frequency.SEMIANNUAL)).isCloseTo(0.06, within(1e-12));
        // a negative rate over one period and a half: n = 1, phi = 0.5; (1 - 0.01)(1 - 0.005) = 0.98505
        assertThat(compounding.impliedRate(0.98505, 0.75, Frequency.SEMIANNUAL)).isCloseTo(-0.02, within(1e-14));
        // a high rate, which widens the bracket: 200% over 5 years quarterly is (1.5)^20 = 3325.256730079651
        assertThat(compounding.impliedRate(3325.256730079651, 5.0, Frequency.QUARTERLY)).isCloseTo(2.0,
            within(1e-11));
    }

    /// Above a rate of about 8,192 the doubles are further apart than 1e-12, so the rate is located to their
    /// spacing: 9,000% semiannual over 1.3 years, n = 2, phi = 0.6, is the factor (1 + 4500)^2 (1 + 4500 * 0.6) =
    /// 4501^2 * 2701 = 54,719,561,701 exactly.
    @Test
    @DisplayName("A rate whose doubles are further apart than the accuracy is still found")
    void largeRate() {
        assertThat(compounding.impliedRate(54_719_561_701.0, 1.3, Frequency.SEMIANNUAL)).isCloseTo(9000.0,
            within(1e-11 * 9000.0));
    }

    /// A factor of 10,000 over 2,000 whole years is the periodic (1 + y)^2000, so y = 10000^(1/2000) - 1, about
    /// 0.0046158. The factor at the bracket's midpoint, 1.5^2000, overflows a double, which the solve on the
    /// factor's logarithm does not meet (Codex's review).
    @Test
    @DisplayName("A factor that overflows between the bracket's ends does not stop the solve")
    void factorOverflowingInsideTheBracket() {
        assertThat(compounding.impliedRate(10_000.0, 2000.0, Frequency.ANNUAL))
            .isCloseTo(Math.pow(10_000.0, 1.0 / 2000.0) - 1.0, within(1e-12));
    }

    /// A factor of 2^100 over two whole years annually is (1 + y)^2, so y = 2^50 - 1 exactly. The search stops at
    /// 2^50, where the doubles are 0.25 apart, and where the two logarithms round to the same double though the rate
    /// is a whole unit off; the residual relative to the factor, 2^-49 there, tells them apart (Codex's review).
    @Test
    @DisplayName("A rate where the factor's logarithms round together is still located")
    void roundedLogarithmsDoNotStopTheSolve() {
        assertThat(compounding.impliedRate(Math.pow(2.0, 100), 2.0, Frequency.ANNUAL))
            .isCloseTo(Math.pow(2.0, 50) - 1.0, within(0.25));
    }

    /// A factor of Double.MAX_VALUE over 100 whole years annually is (1 + y)^100, so y = MAX^(1/100) - 1, about
    /// 1208.34. Near it the factor can overflow, so the residual stays on the logarithms there (the stand-in's
    /// review).
    @Test
    @DisplayName("A factor at the top of the doubles is still solved")
    void factorAtTheTopOfTheDoubles() {
        final double expected = Math.pow(Double.MAX_VALUE, 1.0 / 100.0) - 1.0;
        assertThat(compounding.impliedRate(Double.MAX_VALUE, 100.0, Frequency.ANNUAL))
            .isCloseTo(expected, within(1e-12 * expected));
    }

    /// A factor of 1e-12 over two whole years annually is (1 + y)^2, so y = 1e-6 - 1. Near -1 the nearest doubles
    /// miss the factor by about 6e-11 relative, so the residual's accuracy is scaled to what they can meet; the rate
    /// is still located to 1e-12 (Codex's review).
    @Test
    @DisplayName("A tiny factor near the domain's bound is still solved")
    void tinyFactor() {
        assertThat(compounding.impliedRate(1e-12, 2.0, Frequency.ANNUAL)).isCloseTo(1e-6 - 1.0, within(1e-12));
    }

    /// Factors so small that the rate is next to -M, where one double moves the factor by more than any residual test
    /// can ask: 1e-100 over two years annually is (1 + y)^2, so 1 + y = 1e-50 and y is -1 to a double; 1e-30 over 2.4
    /// years is (1 + y)^2 (1 + 0.4y), and with 1 + 0.4y within 1e-15 of 0.6, 1 + y = (1e-30 / 0.6)^(1/2), about
    /// 1.29e-15. Each is located to 1e-12, with no residual test (the stand-in's review).
    @Test
    @DisplayName("A factor next to the domain's bound is located without a residual test")
    void factorNextToTheBound() {
        assertThat(compounding.impliedRate(1e-100, 2.0, Frequency.ANNUAL)).isCloseTo(-1.0, within(1e-12));
        assertThat(compounding.impliedRate(1e-30, 2.4, Frequency.ANNUAL))
            .isCloseTo(Math.sqrt(1e-30 / 0.6) - 1.0, within(1e-12));
    }

    /// The factor 1e300 over 1.3 years semiannually needs a rate near 1e100, which the search, doubling from 1,
    /// does not reach within the 200 evaluations: it throws MAX_EVALUATIONS, counting them all.
    @Test
    @DisplayName("A rate beyond the evaluations' reach throws SolverException, counting the search's evaluations")
    void searchRunsOut() {
        final SolverException e = org.junit.jupiter.api.Assertions.assertThrows(SolverException.class,
            () -> compounding.impliedRate(1e300, 1.3, Frequency.SEMIANNUAL));
        assertThat(e.getReason()).isEqualTo(SolverException.Reason.MAX_EVALUATIONS);
        assertThat(e.getEvaluations()).isEqualTo(200);
        assertThat(e.getVariable()).isEqualTo("implied rate");
    }

    @Test
    @DisplayName("No time, or a factor no rate gives, is refused")
    void refusesWhatHasNoRate() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> compounding.impliedRate(1.01, 0.0, Frequency.SEMIANNUAL))
            .withMessageContaining("years");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> compounding.impliedRate(0.0, 1.3, Frequency.SEMIANNUAL))
            .withMessageContaining("compoundFactor");
        assertThat(compounding).isEqualTo(new SimpleFractionCompounding())
            .hasSameHashCodeAs(new SimpleFractionCompounding()).isNotEqualTo(CompoundingMethod.PERIODIC);
        assertThat(compounding.name()).isEqualTo("Simple fraction");
    }
}
