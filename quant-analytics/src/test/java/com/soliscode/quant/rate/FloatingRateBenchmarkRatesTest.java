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
/// multiplier times the benchmark's fixing, plus the spread, then no more than the cap, then no less than the floor
/// (#91; F-002 design section 2.1). Each figure is worked by hand from a fixing of 4%: with a multiplier of 1 and a
/// spread of 1%, 5%. The tolerance, 1e-15, covers one product and one sum of doubles.
@DisplayName("Tests for FloatingRate on a BenchmarkRates")
class FloatingRateBenchmarkRatesTest {

    private static final double TOLERANCE = 1e-15;
    private static final LocalDate RESET = date(2026, 1, 15);

    private static FloatingRate rate() {
        return rate(1.0, 0.01, Optional.empty(), Optional.empty());
    }

    private static FloatingRate rate(final double multiplier, final double spread, final Optional<Double> cap,
            final Optional<Double> floor) {
        return new FloatingRate("SOFR", multiplier, spread, InterestRateBases.DEFAULT, Frequency.QUARTERLY, cap,
            floor);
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

    @Test
    @DisplayName("The multiplier applies to the fixing and not to the spread")
    void multiplierAppliesToTheFixing() {
        // 1.5 x 4% + 1% = 7%, where the multiplier on the sum would give 7.5%.
        assertThat(rate(1.5, 0.01, Optional.empty(), Optional.empty()).getAnnualRate(date -> 0.04, RESET))
            .isCloseTo(0.07, within(TOLERANCE));
        // An inverse floater: 10% - 4% = 6%.
        assertThat(rate(-1.0, 0.10, Optional.empty(), Optional.empty()).getAnnualRate(date -> 0.04, RESET))
            .isCloseTo(0.06, within(TOLERANCE));
    }

    @Test
    @DisplayName("The cap and the floor limit the rate after the multiplier and the spread, the floor last")
    void limitsApplyAfterTheMultiplierAndTheSpread() {
        // 1.5 x 4% + 1% = 7%, capped at 6%; 5%, the rate without the multiplier, would not be.
        assertThat(rate(1.5, 0.01, Optional.of(0.06), Optional.empty()).getAnnualRate(date -> 0.04, RESET))
            .isEqualTo(0.06);
        // 3% - 4% = -1%, floored at 0.
        assertThat(rate(-1.0, 0.03, Optional.empty(), Optional.of(0.0)).getAnnualRate(date -> 0.04, RESET))
            .isEqualTo(0.0);
        // A floor above the cap wins, since it is applied last: 7%, capped at 6%, floored at 6.5%.
        assertThat(rate(1.5, 0.01, Optional.of(0.06), Optional.of(0.065)).getAnnualRate(date -> 0.04, RESET))
            .isEqualTo(0.065);
    }

    @Test
    @DisplayName("The average rate over a period applies the multiplier at each reset")
    void averageRateAppliesTheMultiplier() {
        // The fixing is constant, so the average is the rate at any reset: 1.5 x 4% + 1% = 7%. The average divides
        // a sum of weighted rates by the sum of the weights, so it is held to 1e-14.
        assertThat(rate(1.5, 0.01, Optional.empty(), Optional.empty())
            .toAverageFixedRate(date -> 0.04, RESET, RESET.plusYears(1)).getAnnualRate())
            .isCloseTo(0.07, within(1e-14));
    }
}
