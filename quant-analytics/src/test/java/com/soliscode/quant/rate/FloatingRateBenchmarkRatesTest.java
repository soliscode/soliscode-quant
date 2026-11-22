/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.time.Frequency;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// A floating rate floats on any [BenchmarkRates], a rate path among them (#78). The rate at a reset is the
/// benchmark's fixing plus the spread: a fixing of 4% and a spread of 1% give 5%, worked by hand. The tolerance,
/// 1e-15, covers the one addition of two doubles.
@DisplayName("Tests for FloatingRate on a BenchmarkRates")
class FloatingRateBenchmarkRatesTest {

    private static final double TOLERANCE = 1e-15;
    private static final LocalDate RESET = date(2026, 1, 15);

    private static FloatingRate rate() {
        return new FloatingRate("SOFR", 1.0, 0.01, InterestRateBases.DEFAULT, Frequency.QUARTERLY,
            Optional.empty(), Optional.empty());
    }

    @Test
    @DisplayName("A benchmark that is not a rate path gives its fixing plus the spread")
    void benchmarkRatesGiveTheFixingPlusTheSpread() {
        BenchmarkRates fixings = date -> 0.04;

        assertThat(rate().getAnnualRate(fixings, RESET)).isCloseTo(0.05, within(TOLERANCE));
    }

    @Test
    @DisplayName("A rate path with the same fixings gives the same rate")
    void ratePathGivesTheSameRate() {
        BenchmarkRates fixings = date -> 0.04;
        ConstantRatePath path = new ConstantRatePath(0.04, InterestRateBases.DEFAULT, 0.25);

        assertThat(rate().getAnnualRate(path, RESET)).isEqualTo(rate().getAnnualRate(fixings, RESET));
    }
}
