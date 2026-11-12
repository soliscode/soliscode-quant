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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Each compounding's domain, `Compounding.allowsRate` (F-007 design sections 2 and 3): the rates at which every
/// discount factor up to a time is finite and positive. The bounds are the compounding formulas' own: periodic and
/// simple-fraction (1 + r/m)^(mt) need 1 + r/m > 0, simple 1 + rt > 0, simple discounting 1 − rt > 0, and continuous
/// e^(−rt) any finite rate.
@DisplayName("Each compounding's domain")
class CompoundingAllowsRateTest {

    @Test
    @DisplayName("periodic and simple-fraction compounding need 1 + r/m > 0, whatever the time")
    void periodic() {
        for (final Compounding compounding : new Compounding[] {CompoundingMethod.PERIODIC,
            CompoundingMethod.SIMPLE_FRACTION}) {
            assertTrue(compounding.allowsRate(-1.999, 1.0, Frequency.SEMIANNUAL));
            assertFalse(compounding.allowsRate(-2.0, 0.25, Frequency.SEMIANNUAL));
            // Over an even number of periods (1 − 1.5)^(−2) is 4, positive, but the rate is still refused.
            assertFalse(compounding.allowsRate(-3.0, 1.0, Frequency.SEMIANNUAL));
            assertFalse(compounding.allowsRate(Double.NaN, 1.0, Frequency.SEMIANNUAL));
        }
    }

    @Test
    @DisplayName("simple compounding needs 1 + rt > 0, and simple discounting 1 − rt > 0, over the time given")
    void simple() {
        assertTrue(CompoundingMethod.SIMPLE.allowsRate(-1.999, 0.5, Frequency.ANNUAL));
        assertFalse(CompoundingMethod.SIMPLE.allowsRate(-2.0, 0.5, Frequency.ANNUAL));
        assertTrue(CompoundingMethod.SIMPLE.allowsRate(-2.0, 0.25, Frequency.ANNUAL));
        assertTrue(CompoundingMethod.SIMPLE_DISCOUNT.allowsRate(1.999, 0.5, Frequency.ANNUAL));
        assertFalse(CompoundingMethod.SIMPLE_DISCOUNT.allowsRate(2.0, 0.5, Frequency.ANNUAL));
        assertTrue(CompoundingMethod.SIMPLE_DISCOUNT.allowsRate(-50.0, 0.5, Frequency.ANNUAL));
    }

    @Test
    @DisplayName("continuous compounding allows every finite rate")
    void continuous() {
        assertTrue(CompoundingMethod.CONTINUOUS.allowsRate(-50.0, 1.0, Frequency.ANNUAL));
        assertFalse(CompoundingMethod.CONTINUOUS.allowsRate(Double.NaN, 1.0, Frequency.ANNUAL));
        assertFalse(CompoundingMethod.CONTINUOUS.allowsRate(Double.NEGATIVE_INFINITY, 1.0, Frequency.ANNUAL));
    }

    @Test
    @DisplayName("a rate in the domain whose discount factor overflows over the time is refused")
    void overflowingFactor() {
        // e^(1000) and (1 + (−2 + 2^−51)/2)^(−60) overflow a double.
        assertFalse(CompoundingMethod.CONTINUOUS.allowsRate(-1000.0, 1.0, Frequency.ANNUAL));
        assertFalse(CompoundingMethod.PERIODIC.allowsRate(Math.nextUp(-2.0), 30.0, Frequency.SEMIANNUAL));
        assertFalse(CompoundingMethod.SIMPLE_FRACTION.allowsRate(Math.nextUp(-2.0), 30.0, Frequency.SEMIANNUAL));
        // A factor that underflows to 0, e^(−1000), is right to a double's precision, and allowed.
        assertTrue(CompoundingMethod.CONTINUOUS.allowsRate(1000.0, 1.0, Frequency.ANNUAL));
    }

    @Test
    @DisplayName("a caller's compounding is tested on its discount factor over the time, and a basis passes it on")
    void defaultAndBasis() {
        // A compounding whose factor is 1 + rt, without the library's override: its factor over the time decides.
        final Compounding linear = new Compounding() {
            @Override
            public String name() {
                return "linear";
            }

            @Override
            public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
                return 1.0 + annualRate * years;
            }

            @Override
            public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
                final Algebra<N> alg = Algebras.of(annualRate);
                return alg.add(alg.multiply(annualRate, years), 1.0);
            }

            @Override
            public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
                return (compoundFactor - 1.0) / years;
            }
        };
        assertTrue(linear.allowsRate(-1.0, 0.5, Frequency.ANNUAL));
        assertFalse(linear.allowsRate(-3.0, 0.5, Frequency.ANNUAL));
        assertFalse(linear.allowsRate(Double.NaN, 0.5, Frequency.ANNUAL));
        final InterestRateBasis semiannual = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
        assertTrue(semiannual.allowsRate(-1.999, 1.0));
        assertFalse(semiannual.allowsRate(-2.0, 1.0));
    }
}
