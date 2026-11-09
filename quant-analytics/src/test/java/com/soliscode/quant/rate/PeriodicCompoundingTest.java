package com.soliscode.quant.rate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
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
        DerivativeStructure rateD = new DerivativeStructure(1, 2, 0, data.getRate());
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
        DerivativeStructure rateD = new DerivativeStructure(1, 2, 0, data.getRate());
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

        final DerivativeStructure rate = new DerivativeStructure(1, 2, 0, r);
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
    @MethodSource("periodicRateTestCaseProvider")
    void testImpliedRate(@ArgumentsToRateData final RateData data) {
        double actual = compounding.impliedRate(data.getCompoundFactor(), data.getYears(), data.getFrequency());
        assertEquals(data.getRate(), actual, TOLERANCE);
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
