/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.Bus252DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// Discounting period by period (F-002 design section 5), on periods of 36, 72 and 36 days of Actual/360: 0.1, 0.2 and
/// 0.1 years. The factors are worked by hand.
@DisplayName("PeriodChain")
class PeriodChainTest {

    private static final double ROUNDING = 1e-14;
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIRST = SETTLE.plusDays(36);
    private static final LocalDate SECOND = FIRST.plusDays(72);
    private static final LocalDate THIRD = SECOND.plusDays(36);
    private static final InterestRateBasis BASIS = PeriodChain.basis(SETTLE, List.of(FIRST, SECOND, THIRD),
            DayCounts.ACTUAL_360);

    @Test
    @DisplayName("A date's position is the whole periods before it and the part of its own")
    void position() {
        assertThat(BASIS.getDayCount().yearFraction(SETTLE, SETTLE)).isZero();
        assertThat(BASIS.getDayCount().yearFraction(SETTLE, FIRST)).isEqualTo(1.0);
        assertThat(BASIS.getDayCount().yearFraction(SETTLE, FIRST.plusDays(36))).isCloseTo(1.5, within(ROUNDING));
        assertThat(BASIS.getDayCount().yearFraction(FIRST, THIRD, SETTLE, THIRD)).isEqualTo(2.0);
        assertThat(BASIS.getDayCount().daysBetween(SETTLE, FIRST)).isEqualTo(36);
        assertThat(BASIS.getDayCount().name()).isEqualTo("Periods");
        assertThatIllegalArgumentException().isThrownBy(() -> BASIS.getDayCount().yearFraction(SETTLE,
                THIRD.plusDays(1))).withMessageContaining("date");
    }

    @Test
    @DisplayName("The factor multiplies the periods, with simple interest within one")
    void factor() {
        assertThat(BASIS.compoundFactor(0.5, SETTLE, SECOND)).isCloseTo(1.05 * 1.10, within(ROUNDING));
        assertThat(BASIS.discountFactor(0.5, SETTLE, FIRST.plusDays(36))).isCloseTo(1.0 / (1.05 * 1.05),
                within(ROUNDING));
        assertThat(BASIS.compoundFactor(Double.valueOf(0.5), SETTLE, SECOND)).isCloseTo(1.05 * 1.10,
                within(ROUNDING));
        assertThatIllegalArgumentException().isThrownBy(() -> BASIS.compoundFactor("a rate", 1.0))
                .withMessageContaining("annualRate");
    }

    @Test
    @DisplayName("The derivative of the discount factor is the closed form, by hand and by automatic differentiation")
    void derivative() {
        // d/dx 1/((1 + 0.1x)(1 + 0.2x)) at 0.5 is -(0.1/1.05 + 0.2/1.1)/(1.05·1.1).
        final double expected = -(0.1 / 1.05 + 0.2 / 1.1) / (1.05 * 1.1);
        final DerivativeStructure x = new DSFactory(1, 1).variable(0, 0.5);

        assertThat(BASIS.getCompounding().discountFactorDerivative(0.5, 2.0, BASIS.getFrequency()))
                .isCloseTo(expected, within(ROUNDING));
        assertThat(BASIS.discountFactor(x, SETTLE, SECOND).getPartialDerivative(1)).isCloseTo(expected,
                within(ROUNDING));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-4.9, -0.5, -0.001, 0.0, 0.02, 0.5, 30.0})
    @DisplayName("The implied rate gives the factor back, for part of a period, one and several")
    void impliedRate(final double rate) {
        for (final double position : new double[] {0.4, 1.0, 1.5, 3.0}) {
            assertThat(BASIS.impliedRate(BASIS.compoundFactor(rate, position), position))
                    .as("position %s", position).isCloseTo(rate, within(1e-12 * Math.max(1.0, Math.abs(rate))));
        }
    }

    @Test
    @DisplayName("A rate that takes any period's factor to zero or below is not allowed, even where two make a plus")
    void allowsRate() {
        // The second period is the longest, 0.2 years: -5 takes it to nothing, and -20 takes both below it.
        assertThat(BASIS.allowsRate(-4.99, 3.0)).isTrue();
        assertThat(BASIS.allowsRate(-5.0, 3.0)).isFalse();
        assertThat(BASIS.allowsRate(-20.0, 2.0)).isFalse();
        assertThat(BASIS.compoundFactor(-20.0, 2.0)).isNaN();
        assertThat(BASIS.compoundFactor(new DSFactory(1, 1).variable(0, -20.0), 2.0).getValue()).isNaN();
        assertThat(BASIS.allowsRate(-5.0, 1.0)).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> BASIS.impliedRate(-1.0, 2.0))
                .withMessageContaining("compoundFactor");
        assertThatIllegalArgumentException().isThrownBy(() -> BASIS.impliedRate(1.0, 0.0))
                .withMessageContaining("compoundFactor");
    }

    @Test
    @DisplayName("Periods with no time in them have a factor of one at every rate, and imply none")
    void noTime() {
        // 30E/360 counts 30 to 31 January as no days, and 31 January to 6 March as 36.
        final LocalDate settle = LocalDate.of(2026, 1, 30);
        final LocalDate end = LocalDate.of(2026, 1, 31);
        final LocalDate later = LocalDate.of(2026, 3, 6);
        final InterestRateBasis one = PeriodChain.basis(settle, List.of(end), DayCounts.THIRTY_E_360);
        // Business/252 counts Saturday, Sunday and Monday 2 February 2026 from Saturday as no days.
        final InterestRateBasis two = PeriodChain.basis(LocalDate.of(2026, 1, 31), List.of(LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 2, 2)), new Bus252DayCount(Calendars.WEEKENDS_ONLY));
        final InterestRateBasis mixed = PeriodChain.basis(settle, List.of(end, later), DayCounts.THIRTY_E_360);

        assertThat(one.compoundFactor(0.5, settle, end)).isEqualTo(1.0);
        assertThat(two.compoundFactor(0.5, 2.0)).isEqualTo(1.0);
        for (final double factor : new double[] {0.99, 1.0, 1.01}) {
            assertThatIllegalArgumentException().isThrownBy(() -> one.impliedRate(factor, 1.0))
                    .withMessageContaining("settleDate");
            assertThatIllegalArgumentException().isThrownBy(() -> two.impliedRate(factor, 2.0))
                    .withMessageContaining("settleDate");
        }
        assertThat(mixed.impliedRate(1.05, 2.0)).isCloseTo(0.5, within(ROUNDING));
    }

    @Test
    @DisplayName("With no period left, settlement is still at 0, and a later date is refused")
    void noPeriods() {
        final InterestRateBasis none = PeriodChain.basis(SETTLE, List.of(), DayCounts.ACTUAL_360);

        assertThat(none.getDayCount().yearFraction(SETTLE, SETTLE)).isZero();
        assertThat(none.getDayCount().yearFraction(SETTLE, SETTLE.minusDays(1))).isZero();
        assertThat(none.discountFactor(0.5, SETTLE, SETTLE)).isEqualTo(1.0);
        assertThatIllegalArgumentException().isThrownBy(() -> none.getDayCount().yearFraction(SETTLE, FIRST))
                .withMessageContaining("date");
    }

    @Test
    @DisplayName("No date is past the end of its period, on a day count that gives a part more time than the whole")
    void partLongerThanItsPeriod() {
        // On Actual/365L the year has 366 days to 29 February 2024, and 365 to the day before: 392/365 > 393/366.
        final LocalDate start = LocalDate.of(2023, 2, 1);
        final LocalDate end = LocalDate.of(2024, 2, 29);
        final InterestRateBasis basis = PeriodChain.basis(start, List.of(end, end.plusYears(1)),
                DayCounts.ACTUAL_365_L);

        assertThat(DayCounts.ACTUAL_365_L.yearFraction(start, end.minusDays(1)))
                .isGreaterThan(DayCounts.ACTUAL_365_L.yearFraction(start, end));
        assertThat(basis.getDayCount().yearFraction(start, end.minusDays(1))).isEqualTo(1.0);
        assertThat(PeriodChain.basis(start, List.of(end), DayCounts.ACTUAL_365_L)
                .discountFactor(0.05, start, end.minusDays(1))).isEqualTo(basis.discountFactor(0.05, start, end));
    }
}
