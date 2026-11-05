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
import static org.assertj.core.api.Assertions.within;

/// Actual/360 (2006 ISDA Definitions Section 4.16(e)), Actual/365 (Fixed) (Section 4.16(d)) and Actual/365L (ICMA
/// Rule 251.1(i)). Each rule is a count of actual days over a fixed denominator, so the expected figures are hand
/// counts of the days, shown in each row.
@DisplayName("Tests for the Actual/360, Actual/365 (Fixed) and Actual/365L day counts")
class ActualFixedDayCountsTest {

    private static final double TOLERANCE = 1e-15;

    /// Start, end, actual days (hand count).
    static Stream<Arguments> periods() {
        return Stream.of(
            // 2007-01-15 to 2007-07-15: 16 + 28 + 31 + 30 + 31 + 30 + 15 = 181
            Arguments.of(date(2007, 1, 15), date(2007, 7, 15), 181),
            // 2008-02-28 to 2008-03-01: 28 Feb, 29 Feb = 2
            Arguments.of(date(2008, 2, 28), date(2008, 3, 1), 2),
            // 2007-12-15 to 2008-06-15: 16 + 31 + 29 + 31 + 30 + 31 + 15 = 183
            Arguments.of(date(2007, 12, 15), date(2008, 6, 15), 183),
            // 2006-12-31 to 2008-12-31: 365 + 366 = 731
            Arguments.of(date(2006, 12, 31), date(2008, 12, 31), 731));
    }

    @ParameterizedTest(name = "[{0}, {1}) = {2} days")
    @MethodSource("periods")
    void actual360(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.ACTUAL_360.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.ACTUAL_360.yearFraction(start, end)).isCloseTo(days / 360.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_360.yearFraction(end, start)).isCloseTo(-days / 360.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_360.yearFraction(start, end, end, end.plusYears(1)))
            .isCloseTo(days / 360.0, within(TOLERANCE));
    }

    @ParameterizedTest(name = "[{0}, {1}) = {2} days")
    @MethodSource("periods")
    void actual365Fixed(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.ACTUAL_365_FIXED.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.ACTUAL_365_FIXED.yearFraction(start, end)).isCloseTo(days / 365.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_FIXED.yearFraction(end, start)).isCloseTo(-days / 365.0, within(TOLERANCE));
    }

    /// Actual/365L, ICMA Rule 251.1(i): start, end, reference period, actual days (hand count), denominator by the
    /// rule.
    static Stream<Arguments> actual365LPeriods() {
        return Stream.of(
            // semiannual, ends in 2008, a leap year: 366
            Arguments.of(date(2007, 12, 15), date(2008, 6, 15), date(2007, 12, 15), date(2008, 6, 15), 183, 366),
            // semiannual, ends in a leap year though 29 February is not in it: 366
            Arguments.of(date(2008, 3, 15), date(2008, 9, 15), date(2008, 3, 15), date(2008, 9, 15), 184, 366),
            // semiannual, ends in 2007: 365
            Arguments.of(date(2007, 1, 15), date(2007, 7, 15), date(2007, 1, 15), date(2007, 7, 15), 181, 365),
            // annual, contains 2008-02-29: 366
            Arguments.of(date(2007, 6, 15), date(2008, 6, 15), date(2007, 6, 15), date(2008, 6, 15), 366, 366),
            // annual, accrued to 2008-02-28 in a coupon period ending 2008-03-01: 29 February is in
            // (2007-03-01, 2008-03-01], the period up to the coupon date, so 366
            Arguments.of(date(2007, 3, 1), date(2008, 2, 28), date(2007, 3, 1), date(2008, 3, 1), 364, 366),
            // semiannual, accrued to 2023-12-15 in a coupon period paid 2024-04-15, a leap year: 366, though the
            // settlement date is in 2023
            Arguments.of(date(2023, 10, 15), date(2023, 12, 15), date(2023, 10, 15), date(2024, 4, 15), 61, 366),
            // annual, starts on 29 February, which the rule leaves out: (2008-02-29, 2009-02-28] has none
            Arguments.of(date(2008, 2, 29), date(2009, 2, 28), date(2008, 2, 29), date(2009, 2, 28), 365, 365),
            // annual, ends on 29 February, which the rule includes
            Arguments.of(date(2007, 3, 1), date(2008, 2, 29), date(2007, 3, 1), date(2008, 3, 1), 365, 366));
    }

    @ParameterizedTest(name = "[{0}, {1}) against [{2}, {3}) = {4} / {5}")
    @MethodSource("actual365LPeriods")
    void actual365L(final LocalDate start, final LocalDate end, final LocalDate refStart, final LocalDate refEnd,
            final int days, final int denominator) {
        assertThat(DayCounts.ACTUAL_365_L.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(start, end, refStart, refEnd))
            .isCloseTo(days / (double) denominator, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(end, start, refStart, refEnd))
            .isCloseTo(-days / (double) denominator, within(TOLERANCE));
    }

    @Test
    @DisplayName("Actual/365L takes a stub's denominator from its payment date")
    void actual365LStubUsesThePaymentDate() {
        // A long final period paid 2024-03-15, a leap year, against the regular period ending 2023-12-15: 274 days
        // over 366 (Rule 251.1(i), the year of the coupon payment). Without the payment date, the reference end's.
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(date(2023, 6, 15), date(2024, 3, 15), date(2023, 6, 15),
            date(2023, 12, 15), date(2024, 3, 15))).isCloseTo(274 / 366.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(date(2023, 6, 15), date(2024, 3, 15), date(2023, 6, 15),
            date(2023, 12, 15))).isCloseTo(274 / 365.0, within(TOLERANCE));
        // A short final period paid 2023-12-31 against a regular period ending 2024-03-15: 107 days over 365.
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(date(2023, 9, 15), date(2023, 12, 31), date(2023, 9, 15),
            date(2024, 3, 15), date(2023, 12, 31))).isCloseTo(107 / 365.0, within(TOLERANCE));
        // The other conventions ignore the payment date.
        assertThat(DayCounts.ACTUAL_360.yearFraction(date(2023, 6, 15), date(2024, 3, 15), date(2023, 6, 15),
            date(2023, 12, 15), date(2024, 3, 15))).isCloseTo(274 / 360.0, within(TOLERANCE));
    }

    @Test
    void actual365LRefusesAReferencePeriodThatDoesNotEndAfterItStarts() {
        org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.ACTUAL_365_L.yearFraction(date(2024, 1, 1), date(2024, 3, 1),
                date(2024, 7, 1), date(2024, 1, 1)))
            .withMessageContaining("refPeriodEnd");
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(date(2024, 1, 1), date(2024, 1, 1))).isZero();
    }

    @Test
    @DisplayName("Actual/365L without a reference period takes the period as its own")
    void actual365LWithoutAReferencePeriod() {
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(date(2007, 6, 15), date(2008, 6, 15)))
            .isCloseTo(366 / 366.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_L.yearFraction(date(2008, 3, 15), date(2008, 9, 15)))
            .isCloseTo(184 / 366.0, within(TOLERANCE));
    }

    @Test
    void namesAndEquality() {
        assertThat(DayCounts.ACTUAL_360.name()).isEqualTo("Actual/360");
        assertThat(DayCounts.ACTUAL_365_FIXED.name()).isEqualTo("Actual/365 (Fixed)");
        assertThat(DayCounts.ACTUAL_365_L.name()).isEqualTo("Actual/365L");
        assertThat(DayCounts.ACTUAL_360).isEqualTo(new Actual360DayCount()).isNotEqualTo(DayCounts.ACTUAL_365_FIXED);
        assertThat(DayCounts.ACTUAL_365_FIXED).isEqualTo(new Actual365FixedDayCount())
            .hasSameHashCodeAs(new Actual365FixedDayCount());
        assertThat(DayCounts.ACTUAL_365_L).isEqualTo(new Actual365LDayCount()).isNotEqualTo(DayCounts.ACTUAL_365_FIXED);
    }
}
