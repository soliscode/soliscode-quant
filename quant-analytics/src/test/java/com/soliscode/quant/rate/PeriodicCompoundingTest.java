/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.Frequency;

import static java.lang.Math.pow;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PeriodicCompoundingTest implements RateDataProvider {

    private Compounding compounding = CompoundingMethod.PERIODIC;

    @DisplayName("test compoundFactor() method")
    @ParameterizedTest(name = "for rate = {0}, years = {1}, frequency = {2}")
    @MethodSource("periodicRateTestCaseProvider")
    void testCompoundFactor(@ArgumentsToRateData final RateData data) {
        assertThat(compounding.compoundFactor(data.getRate(), data.getYears(), data.getFrequency()))
                .isCloseTo(data.getCompoundFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "for rate = {0}, years = {1}, frequency = {2}")
    @MethodSource("periodicRateTestCaseProvider")
    void testCompoundFactorAndDerivatives(@ArgumentsToRateData final RateData data) {
        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure cfD = compounding.compoundFactor(rateD, data.getYears(), data.getFrequency());

        assertThat(cfD.getValue()).isCloseTo(data.getCompoundFactor(), within(TOLERANCE));
        assertThat(cfD.getPartialDerivative(1)).isCloseTo(data.getdCFdR(), within(TOLERANCE));
        assertThat(cfD.getPartialDerivative(2)).isCloseTo(data.getD2CFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "for rate = {0}, years = {1}, frequency = {2}")
    @MethodSource("periodicRateTestCaseProvider")
    void testDiscountFactor(@ArgumentsToRateData final RateData data) {
        assertThat(compounding.discountFactor(data.getRate(), data.getYears(), data.getFrequency()))
                .isCloseTo(data.getDiscountFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "for rate = {0}, years = {1}, frequency = {2}")
    @MethodSource("periodicRateTestCaseProvider")
    void testDiscountFactorAndDerivatives(@ArgumentsToRateData final RateData data) {
        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure dfD = compounding.discountFactor(rateD, data.getYears(), data.getFrequency());

        assertThat(dfD.getValue()).isCloseTo(data.getDiscountFactor(), within(TOLERANCE));
        assertThat(dfD.getPartialDerivative(1)).isCloseTo(data.getdDFdR(), within(TOLERANCE));
        assertThat(dfD.getPartialDerivative(2)).isCloseTo(data.getD2DFdR2(), within(TOLERANCE));
    }

    /// The closed forms in the class's Javadoc (#20), from C = (1 + r/n)^(nt) (J. C. Hull, *Options, Futures, and
    /// Other Derivatives*, 10th edition, section 4.2) by the power and chain rules, agree with the derivatives the
    /// code computes by automatic differentiation. The tolerance is relative, 1e-12, for rounding in `pow`.
    @DisplayName("the documented derivatives of the compound and discount factors match the code")
    @ParameterizedTest(name = "for rate = {0}, years = {1}, frequency = {2}")
    @CsvSource({
        "0.05, 3.0, SEMIANNUAL",
        "0.0425, 30.0, SEMIANNUAL",
        "0.08, 0.75, QUARTERLY",
        "0.01, 10.0, ANNUAL",
        "0.06, 2.5, MONTHLY"
    })
    void testDocumentedDerivatives(final double r, final double t, final Frequency frequency) {
        final double n = frequency.getTimesPerYear();
        final double base = 1.0 + r / n;
        final double c = pow(base, n * t);
        final double dc = t * pow(base, n * t - 1.0);
        final double d2c = t * (n * t - 1.0) / n * pow(base, n * t - 2.0);
        final double d = pow(base, -n * t);
        final double dd = -t * pow(base, -n * t - 1.0);
        final double d2d = t * (n * t + 1.0) / n * pow(base, -n * t - 2.0);

        final DerivativeStructure rate = new DSFactory(1, 2).variable(0, r);
        final DerivativeStructure cfD = compounding.compoundFactor(rate, t, frequency);
        final DerivativeStructure dfD = compounding.discountFactor(rate, t, frequency);

        assertRelativelyClose(c, cfD.getValue());
        assertRelativelyClose(dc, cfD.getPartialDerivative(1));
        assertRelativelyClose(d2c, cfD.getPartialDerivative(2));
        assertRelativelyClose(d, dfD.getValue());
        assertRelativelyClose(dd, dfD.getPartialDerivative(1));
        assertRelativelyClose(d2d, dfD.getPartialDerivative(2));
        // The implied rate is r = n (C^(1/(nt)) - 1).
        assertEquals(r, n * (pow(c, 1.0 / (n * t)) - 1.0), 1e-12);
        assertEquals(r, compounding.impliedRate(c, t, frequency), 1e-12);
    }

    private static void assertRelativelyClose(final double expected, final double actual) {
        assertEquals(expected, actual, Math.abs(expected) * 1e-12);
    }

    @ParameterizedTest(name = "for compound factor = {3}, years = {1}, frequency = {2}")
    @MethodSource("invertiblePeriodicRateTestCaseProvider")
    void testImpliedRate(@ArgumentsToRateData final RateData data) {
        double actual = compounding.impliedRate(data.getCompoundFactor(), data.getYears(), data.getFrequency());
        assertEquals(data.getRate(), actual, TOLERANCE);
    }

    /// #41: over less than one compounding period (0 < nt < 1), a negative rate with 1 + r/n > 0 is compounded
    /// periodically, C = (1 + r/n)^(nt) (J. C. Hull, *Options, Futures, and Other Derivatives*, 10th edition,
    /// section 4.2), and `impliedRate` gives the rate back. The tolerance is absolute, 1e-10: the round trip loses
    /// a few units in the last place of C, which r = n (C^(1/(nt)) - 1) scales by up to n/(nt), 36,500 for DAILY at
    /// 0.01 of a period, about 3e-11. The generic path of `compoundFactor` gives the same factor.
    @DisplayName("impliedRate inverts compoundFactor for negative rates over less than one period")
    @ParameterizedTest(name = "for frequency {0}")
    @EnumSource(mode = Mode.EXCLUDE, names = "AT_MATURITY")
    void testImpliedRateInvertsNegativeRateWithinOnePeriod(final Frequency frequency) {
        final double n = frequency.getTimesPerYear();
        for (final double rate : new double[] {-0.0001, -0.004, -0.01, -0.05, -0.2, -0.5, -0.9}) {
            for (final double fractionOfPeriod : new double[] {0.01, 0.1, 0.25, 0.5, 0.75, 0.99}) {
                final double years = fractionOfPeriod / n;
                final double factor = compounding.compoundFactor(rate, years, frequency);
                assertEquals(pow(1.0 + rate / n, fractionOfPeriod), factor, 1e-15);
                assertEquals(factor,
                        compounding.compoundFactor(new DSFactory(1, 1).variable(0, rate), years, frequency)
                                .getValue(), 1e-15);
                assertEquals(rate, compounding.impliedRate(factor, years, frequency), 1e-10);
            }
        }
    }

    /// #41's example, worked by hand: over a quarter year at semiannual compounding (nt = 0.5),
    /// r = 2 (0.999^2 - 1) = 2 (0.998001 - 1) = -0.003998, where the simple rate (0.999 - 1)/0.25 is -0.004.
    /// And C = (1 - 0.004/2)^0.5 = sqrt(0.998). The tolerance is absolute, 1e-14, for rounding.
    @DisplayName("impliedRate(0.999, 0.25, SEMIANNUAL) is the periodic rate -0.003998")
    @Test
    void testImpliedRateIssueExample() {
        assertEquals(-0.003998, compounding.impliedRate(0.999, 0.25, Frequency.SEMIANNUAL), 1e-14);
        assertEquals(Math.sqrt(0.998), compounding.compoundFactor(-0.004, 0.25, Frequency.SEMIANNUAL), 1e-14);
        assertEquals(-0.004, compounding.impliedRate(Math.sqrt(0.998), 0.25, Frequency.SEMIANNUAL), 1e-14);
    }

    /// Where 1 + r/n < 0 over less than one period, `compoundFactor` compounds simply, C = 1 + r t, and the factor
    /// is negative when r t < -1; `impliedRate` gives back the simple rate (C - 1)/t. Worked by hand, each row
    /// has C = 1 + r t: r = -6, t = 0.25, semiannual (1 + r/n = -2, nt = 0.5), C = -0.5; r = -3, t = 0.5, annual
    /// (1 + r/n = -2, nt = 0.5), C = -0.5; r = -24, t = 0.0625, monthly (1 + r/n = -1, nt = 0.75), C = -0.5;
    /// r = -6, t = 0.5, annual (1 + r/n = -5, nt = 0.5), C = -2. Before #41 the monthly row gave NaN and the last
    /// gave 3.0; the other two already came back.
    /// The tolerance is absolute, 1e-12.
    @DisplayName("impliedRate inverts compoundFactor's simple case, a negative factor within one period")
    @ParameterizedTest(name = "for rate = {0}, years = {1}, frequency = {2}")
    @CsvSource({
        "-6.0, 0.25, SEMIANNUAL, -0.5",
        "-3.0, 0.5, ANNUAL, -0.5",
        "-24.0, 0.0625, MONTHLY, -0.5",
        "-6.0, 0.5, ANNUAL, -2.0"
    })
    void testImpliedRateInvertsSimpleCase(final double rate, final double years, final Frequency frequency,
            final double expectedFactor) {
        final double factor = compounding.compoundFactor(rate, years, frequency);
        assertEquals(expectedFactor, factor, 1e-12);
        assertEquals(rate, compounding.impliedRate(factor, years, frequency), 1e-12);
    }

    /// A factor 0 <= C < 1 - nt within one period comes from both of `compoundFactor`'s cases, and `impliedRate`
    /// returns the periodic rate (#41). Worked by hand: r = -1.5 over half a year, annual (1 + r/n = -0.5, nt = 0.5),
    /// compounds simply to C = 1 - 0.75 = 0.25; the periodic rate for it is 0.25^2 - 1 = -0.9375, and
    /// (1 - 0.9375)^0.5 = 0.25 too. The tolerance is absolute, 1e-12.
    @DisplayName("impliedRate returns the periodic rate for a factor both cases give")
    @Test
    void testImpliedRateAmbiguousFactor() {
        assertEquals(0.25, compounding.compoundFactor(-1.5, 0.5, Frequency.ANNUAL), 1e-12);
        assertEquals(0.25, compounding.compoundFactor(-0.9375, 0.5, Frequency.ANNUAL), 1e-12);
        assertEquals(-0.9375, compounding.impliedRate(0.25, 0.5, Frequency.ANNUAL), 1e-12);
    }

    @ParameterizedTest(name = "for frequency {0}")
    @EnumSource(mode = Mode.EXCLUDE, names = "AT_MATURITY")
    void testForFrequency(final Frequency frequency) {
        for (int r = 1; r < 20; r++) {
            for (int y = 1; y < 20; y++) {
                double rate = r * 0.005;
                double factor = compounding.compoundFactor(rate, y * 0.5, frequency);
                assertEquals(rate, compounding.impliedRate(factor, y * 0.5, frequency), TOLERANCE);
            }
        }
    }
}
