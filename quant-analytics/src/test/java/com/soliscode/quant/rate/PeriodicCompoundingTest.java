package com.soliscode.quant.rate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.Frequency;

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
