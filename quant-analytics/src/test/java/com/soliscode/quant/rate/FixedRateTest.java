/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@DisplayName("Tests for FixedRate")
public class FixedRateTest implements RateDataProvider {

     public static Stream<Arguments> testCaseProvider() {
        return Stream.of(
            //          (rate,   Basis
            Arguments.of(1.00,    InterestRateBases.US_MUNI_BOND),
            Arguments.of(-1.00,    InterestRateBases.US_MUNI_BOND),
            Arguments.of(5.00,    InterestRateBases.US_TREASURY_BOND)
        );
     }

     @ParameterizedTest(name = "{index}: test c]")
     @MethodSource("testCaseProvider")
     public void testFieldsConstructor(final double rate, final InterestRateBasis basis) {
        final FixedRate fixedRate = new FixedRate(rate, basis);

        assertThat(fixedRate.getAnnualRate()).isEqualTo(rate);
        assertThat(fixedRate.getBasis()).isEqualTo(basis);
     }

     @ParameterizedTest(name = "{index}: test FixedRate[FixedRate]")
     @MethodSource("testCaseProvider")
     public void testCopyConstructor(final double rate, final InterestRateBasis basis) {
        final FixedRate originalRate = new FixedRate(rate, basis);
        final FixedRate copiedRate = new FixedRate(originalRate);

        assertThat(copiedRate.getAnnualRate()).isEqualTo(rate);
        assertThat(copiedRate.getBasis()).isEqualTo(basis);
     }

     @ParameterizedTest(name = "{index}: {0}, {2} => accrualRate[{1}]")
     @MethodSource("rateTestCaseProvider")
     public void testPeriodicAccrualFactor(@ArgumentsToRateData final RateData data) {
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, data.getCompounding(),
                data.getFrequency());
        final FixedRate fixedRate = new FixedRate(data.getRate(), basis);

        assertThat(fixedRate.accrualFactor(data.getYears()))
                .isCloseTo(data.getAccrualFactor(), within(0.000001));
     }
}
