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
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// Properties every day count in [DayCounts#VALUES] shares.
@DisplayName("Tests for DayCounts and DayCount.addYearFraction")
class DayCountsTest {

    /// Dates at month ends, 28 and 29 February, and either side of a year end.
    private static final LocalDate[] EDGE_DATES = {date(2023, 1, 15), date(2023, 1, 31), date(2023, 2, 28),
        date(2023, 3, 31), date(2023, 12, 31), date(2024, 1, 1), date(2024, 2, 28), date(2024, 2, 29),
        date(2024, 3, 1), date(2024, 8, 31), date(2025, 2, 28), date(2026, 6, 30)};

    @Test
    void valuesHoldEveryConvention() {
        assertThat(DayCounts.VALUES).containsExactly(DayCounts.ACTUAL_ACTUAL_ISDA, DayCounts.ACTUAL_ACTUAL_ICMA,
            DayCounts.ACTUAL_360, DayCounts.ACTUAL_365_FIXED, DayCounts.ACTUAL_365_L, DayCounts.THIRTY_360_ISDA,
            DayCounts.THIRTY_360_PSA, DayCounts.THIRTY_E_360, DayCounts.THIRTY_E_360_ISDA, DayCounts.BUS_252,
            DayCounts.ONE_ONE, DayCounts.ACTUAL_ACTUAL_AFB, DayCounts.ACTUAL_364, DayCounts.ACTUAL_365_25,
            DayCounts.ACTUAL_366, DayCounts.ACTUAL_365_A, DayCounts.ACTUAL_365_CANADIAN, DayCounts.NL_365,
            DayCounts.NL_360, DayCounts.THIRTY_360_US, DayCounts.THIRTY_360_ITALIAN, DayCounts.THIRTY_360_NASD,
            DayCounts.THIRTY_E_PLUS_360, DayCounts.THIRTY_E3_360, DayCounts.THIRTY_365, DayCounts.THIRTY_ACTUAL);
        assertThat(DayCounts.VALUES.stream().map(DayCount::name).distinct()).hasSize(DayCounts.VALUES.size());
    }

    static Stream<DayCount> dayCounts() {
        return DayCounts.VALUES.stream();
    }

    /// A period that starts and ends on the same day is no time (1/1 excepted, which is 1 for any period, ISDA 2006
    /// Section 4.16(a)), and a period whose dates are swapped is the negative of the period forward.
    @ParameterizedTest(name = "{0}")
    @MethodSource("dayCounts")
    void equalAndReversedDates(final DayCount dayCount) {
        for (final LocalDate first : EDGE_DATES) {
            assertThat(dayCount.daysBetween(first, first)).as("%s", first).isZero();
            assertThat(dayCount.yearFraction(first, first)).as("%s", first)
                .isEqualTo(dayCount == DayCounts.ONE_ONE ? 1.0 : 0.0);
            for (final LocalDate second : EDGE_DATES) {
                if (first.isBefore(second)) {
                    assertThat(dayCount.yearFraction(second, first)).as("%s to %s", second, first)
                        .isEqualTo(-dayCount.yearFraction(first, second));
                    assertThat(dayCount.daysBetween(second, first)).as("%s to %s", second, first)
                        .isEqualTo(-dayCount.daysBetween(first, second));
                }
            }
        }
    }

    static Stream<Arguments> dayCountsAndDates() {
        final LocalDate[] starts = {date(2023, 5, 1), date(2024, 2, 29), date(2023, 1, 31), date(2023, 12, 30)};
        return DayCounts.VALUES.stream().flatMap(dc -> Stream.of(starts).map(d -> Arguments.of(dc, d)));
    }

    /// addYearFraction finds a date whose year fraction is the one asked for, whenever such a date exists: for
    /// each of the next 800 days, adding that day's year fraction lands on a date with the same year fraction.
    @ParameterizedTest(name = "{0} from {1}")
    @MethodSource("dayCountsAndDates")
    void addYearFractionLandsOnTheSameYearFraction(final DayCount dayCount, final LocalDate start) {
        for (int days = 1; days <= 800; days++) {
            final LocalDate end = start.plusDays(days);
            final double forward = dayCount.yearFraction(start, end);
            final LocalDate found = dayCount.addYearFraction(start, forward);
            assertThat(dayCount.yearFraction(start, found)).as("%s + %s", start, forward).isEqualTo(forward);
        }
    }

    @Test
    @DisplayName("addYearFraction takes the nearer date when the fraction falls between two")
    void addYearFractionRoundsToTheNearerDate() {
        // Actual/365 (Fixed): 10.4 days is nearer 10 days, 10.6 nearer 11, and 10.5 ties to the fewer days.
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(date(2023, 1, 1), 10.4 / 365))
            .isEqualTo(date(2023, 1, 11));
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(date(2023, 1, 1), 10.6 / 365))
            .isEqualTo(date(2023, 1, 12));
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(date(2023, 1, 1), 10.5 / 365))
            .isEqualTo(date(2023, 1, 11));
        // A tie that rounding splits by an ulp is still a tie.
        assertThat(DayCounts.ACTUAL_360.addYearFraction(date(2023, 1, 1), 10.5 / 360.0)).isEqualTo(date(2023, 1, 11));
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(date(2023, 1, 1), 30.0)).isEqualTo(
            date(2023, 1, 1).plusDays(30 * 365));
    }

    @Test
    @DisplayName("addYearFraction finds the date past Actual/365L's step back across 2100")
    void addYearFractionAcrossACenturyYear() {
        // From 2096-02-29, without a reference period, the denominator is 365 until the span reaches 2104-02-29 and
        // 366 from there, so the fraction steps back by about eight days' worth.
        final LocalDate start = date(2096, 2, 29);
        final double target = DayCounts.ACTUAL_365_L.yearFraction(start, date(2104, 3, 1));
        assertThat(DayCounts.ACTUAL_365_L.addYearFraction(start, target)).isEqualTo(date(2104, 3, 1));
    }

    @Test
    @DisplayName("addYearFraction reaches the dates at the ends of LocalDate's range")
    void addYearFractionAtTheEdgesOfLocalDate() {
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(LocalDate.MAX.minusDays(10), 9.0 / 365))
            .isEqualTo(LocalDate.MAX.minusDays(1));
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(LocalDate.MAX.minusDays(10), 10.0 / 365))
            .isEqualTo(LocalDate.MAX);
        assertThat(DayCounts.ACTUAL_365_FIXED.addYearFraction(LocalDate.MIN.plusDays(10), -9.0 / 365))
            .isEqualTo(LocalDate.MIN.plusDays(1));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.ACTUAL_365_FIXED.addYearFraction(LocalDate.MAX.minusDays(10), 11.0 / 365))
            .withMessageContaining("yearFraction");
    }

    @Test
    void addYearFractionRefusesWhatItCannotReach() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.ACTUAL_360.addYearFraction(date(2023, 1, 1), Double.NaN))
            .withMessageContaining("yearFraction");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.ACTUAL_360.addYearFraction(date(2023, 1, 1), 1e12))
            .withMessageContaining("yearFraction");
    }

    /// Baseline's split of a year fraction (#44, L14), worked by hand: whole years, then whole twelfths of what is
    /// left, then the rest times 365, rounded up. 1.5 is 1 year and 6 months; 0.1 is 0 years, floor(1.2) = 1 month and
    /// ceil((0.1 - 1/12) * 365) = ceil(6.083) = 7 days; 2.6 is 2 years, floor(7.2) = 7 months and
    /// ceil((0.6 - 7/12) * 365) = ceil(6.083) = 7 days; 10/365 is 10 days. The same for every day count, which the
    /// split ignores.
    @Test
    @DisplayName("yearFractionToYearsMonthsAndDays splits a year fraction the same way under every day count")
    void yearFractionToYearsMonthsAndDays() {
        for (final DayCount dayCount : DayCounts.VALUES) {
            assertThat(dayCount.yearFractionToYearsMonthsAndDays(1.5)).as(dayCount.name()).containsExactly(1, 6, 0);
            assertThat(dayCount.yearFractionToYearsMonthsAndDays(0.1)).as(dayCount.name()).containsExactly(0, 1, 7);
            assertThat(dayCount.yearFractionToYearsMonthsAndDays(2.6)).as(dayCount.name()).containsExactly(2, 7, 7);
            assertThat(dayCount.yearFractionToYearsMonthsAndDays(10.0 / 365)).as(dayCount.name())
                .containsExactly(0, 0, 10);
            assertThat(dayCount.yearFractionToYearsMonthsAndDays(3.0)).as(dayCount.name()).containsExactly(3, 0, 0);
        }
    }
}
