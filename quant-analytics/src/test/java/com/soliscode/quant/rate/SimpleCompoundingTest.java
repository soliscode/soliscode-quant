package com.soliscode.quant.rate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.Frequency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Test for SimpleCompounding class")
class SimpleCompoundingTest implements RateDataProvider {
    private static final double TOLERANCE = 0.001;
    private Compounding compounding = CompoundingMethod.SIMPLE;

    @ParameterizedTest(name = "test compoundFactor method for rate {0}, years {1}, and frequency {2}")
    @MethodSource("simpleRateTestCaseProvider")
    void testCompoundFactor(@ArgumentsToRateData final RateData data) {
        double actual = compounding.compoundFactor(data.getRate(), data.getYears(), data.getFrequency());
        assertEquals(data.getCompoundFactor(), actual, TOLERANCE);
    }

    @ParameterizedTest(name = "for compoundFactor (with derivatives) method for rate {0}, years {1}, and frequency {2}")
    @MethodSource("simpleRateTestCaseProvider")
    void testCompoundFactorDerivatrives(@ArgumentsToRateData final RateData data) {
        DerivativeStructure rateD = new DerivativeStructure(1, 2, 0, data.getRate());
        DerivativeStructure cfD = compounding.compoundFactor(rateD, data.getYears(), data.getFrequency());
        assertEquals(data.getCompoundFactor(), cfD.getValue(), TOLERANCE);
        assertEquals(data.getdCFdR(), cfD.getPartialDerivative(1), TOLERANCE);
        assertEquals(data.getD2CFdR2(), cfD.getPartialDerivative(2), TOLERANCE);
    }

    @ParameterizedTest(name = "test discountFactor method for rate {0}, years {1}, and frequency {2}")
    @MethodSource("simpleRateTestCaseProvider")
    void testDiscountFactor(@ArgumentsToRateData final RateData data) {
        double actual = compounding.discountFactor(data.getRate(), data.getYears(), data.getFrequency());
        assertEquals(data.getDiscountFactor(), actual, TOLERANCE);
    }

    @ParameterizedTest(name = "for discountFactor (with derivatives) method for rate {0}, years {1}, and frequency {2}")
    @MethodSource("simpleRateTestCaseProvider")
    void testDiscountFactorDerivatrives(@ArgumentsToRateData final RateData data) {
        DerivativeStructure rateD = new DerivativeStructure(1, 2, 0, data.getRate());
        DerivativeStructure dfD = compounding.discountFactor(rateD, data.getYears(), data.getFrequency());
        assertEquals(data.getDiscountFactor(), dfD.getValue(), TOLERANCE);
        assertEquals(data.getdDFdR(), dfD.getPartialDerivative(1), TOLERANCE);
        assertEquals(data.getD2DFdR2(), dfD.getPartialDerivative(2), TOLERANCE);
    }

    @ParameterizedTest(name = "for implied rate method for ate {0}, years {1}, and frequency {2}")
    @MethodSource("simpleRateTestCaseProvider")
    void testImpliedRate(@ArgumentsToRateData final RateData data) {
        double actual = compounding.impliedRate(data.getCompoundFactor(), data.getYears(), data.getFrequency());
        assertEquals(data.getRate(), actual, TOLERANCE);
    }

    @DisplayName(" test the impliedRate checks for case with no solution [0 years]")
    @Test
    void testImpliedRateWithZeroYears()  {
        assertThrows(IllegalArgumentException.class, () -> {
            compounding.impliedRate(1.0, 0.0, Frequency.SEMIANNUAL);
        });
    }
}
