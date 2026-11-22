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

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.Frequency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Tests for [Compounding#discountFactorDerivative] (F-001 design section 12.3): each library compounding's closed
/// form against a central difference of its own discount factor, D′(r) ≈ (D(r + h) − D(r − h)) / 2h, which is
/// independent of the closed form. At h = 1e-6 the difference's truncation, h²·D‴/6, is under 1e-10 for these
/// rates and times, and its rounding, about ε·D/h, under 1e-9; the tolerance is 1e-7 relative to |D′| plus 1e-8.
class DiscountFactorDerivativeTest {

    private static final double H = 1e-6;

    static Stream<Arguments> cases() {
        return Stream.of(
                // Periodic, semiannual and monthly, a negative rate; and its simple case within one period, where
                // 1 + r/n is negative (r = -3, n = 2, t = 0.25).
                Arguments.of(CompoundingMethod.PERIODIC, 0.05, 3.0, Frequency.SEMIANNUAL),
                Arguments.of(CompoundingMethod.PERIODIC, 0.07, 30.0, Frequency.MONTHLY),
                Arguments.of(CompoundingMethod.PERIODIC, -0.01, 10.0, Frequency.ANNUAL),
                Arguments.of(CompoundingMethod.PERIODIC, -3.0, 0.25, Frequency.SEMIANNUAL),
                Arguments.of(CompoundingMethod.CONTINUOUS, 0.05, 3.0, Frequency.ANNUAL),
                Arguments.of(CompoundingMethod.CONTINUOUS, -0.02, 30.0, Frequency.ANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE, 0.05, 0.5, Frequency.ANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE, -0.01, 2.0, Frequency.ANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE_DISCOUNT, 0.05, 0.25, Frequency.ANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE_DISCOUNT, 0.02, 1.0, Frequency.ANNUAL),
                // Simple fraction with no whole period, one, two, and a whole number of periods.
                Arguments.of(CompoundingMethod.SIMPLE_FRACTION, 0.05, 0.3, Frequency.SEMIANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE_FRACTION, 0.05, 0.75, Frequency.SEMIANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE_FRACTION, 0.05, 1.3, Frequency.SEMIANNUAL),
                Arguments.of(CompoundingMethod.SIMPLE_FRACTION, -0.02, 5.0, Frequency.QUARTERLY));
    }

    @ParameterizedTest(name = "{0} at {1} over {2} years, {3}")
    @MethodSource("cases")
    @DisplayName("The closed form agrees with a central difference of the discount factor")
    void closedFormAgreesWithCentralDifference(final Compounding compounding, final double rate, final double years,
            final Frequency frequency) {
        final double difference = (compounding.discountFactor(rate + H, years, frequency)
                - compounding.discountFactor(rate - H, years, frequency)) / (2.0 * H);
        final double closedForm = compounding.discountFactorDerivative(rate, years, frequency);
        assertEquals(difference, closedForm, 1e-7 * Math.abs(difference) + 1e-8);
    }

    @Test
    @DisplayName("A caller's compounding without the closed form throws UnsupportedOperationException")
    void defaultThrows() {
        final Compounding own = new Compounding() {
            @Override
            public String name() {
                return "Own";
            }

            @Override
            public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
                return 1.0 + annualRate * years;
            }

            @Override
            public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
                return CompoundingMethod.SIMPLE.compoundFactor(annualRate, years, frequency);
            }

            @Override
            public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
                return (compoundFactor - 1.0) / years;
            }
        };
        assertThrows(UnsupportedOperationException.class,
                () -> own.discountFactorDerivative(0.05, 1.0, Frequency.ANNUAL));
    }

    /// At 100% annually over 532 years the factor is 2^532 and the derivative of its discount factor
    /// -t (1 + r)^(-t - 1) = -532 * 2^-533, both representable, though the factor's square is not (Codex's review). The
    /// simple fraction compounding has no fraction of a period here, so it is the periodic factor.
    @Test
    @DisplayName("The simple fraction's derivative does not overflow where the factor's square would")
    void simpleFractionDoesNotOverflow() {
        final double expected = -532.0 * Math.pow(2.0, -533);
        assertEquals(expected, CompoundingMethod.SIMPLE_FRACTION.discountFactorDerivative(1.0, 532.0,
                Frequency.ANNUAL), 1e-12 * Math.abs(expected));
    }
}
