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

/// Actual/364 (FIX code 17), Actual/365.25 and Actual/366 (QuantLib), Actual/365A (OpenGamma's guide, chapter 3,
/// section 10), NL/365 (ISO 15022 A014; OpenGamma's guide, section 11), NL/360 (FIX code 16) and 1/1 (2006 ISDA
/// Definitions Section 4.16(a)). Each is a count of days over a denominator, so the expected figures are counts of
/// the actual days and of the 29 Februaries each rule leaves out or looks for, shown in each row.
@DisplayName("Tests for the Actual/364, /365.25, /366, /365A, NL/365, NL/360 and 1/1 day counts")
class ActualAndNoLeapDayCountsTest {

    private static final double TOLERANCE = 1e-15;

    /// Start, end, actual days, and the 29 Februaries after the start and on or before the end.
    static Stream<Arguments> periods() {
        return Stream.of(
            // 2007-01-15 to 2007-07-15: 16 + 28 + 31 + 30 + 31 + 30 + 15 = 181, no leap day
            Arguments.of(date(2007, 1, 15), date(2007, 7, 15), 181, 0),
            // 2008-02-28 to 2008-03-01: 28 Feb, 29 Feb = 2, and 2008-02-29 is in (start, end]
            Arguments.of(date(2008, 2, 28), date(2008, 3, 1), 2, 1),
            // 2008-02-29 to 2008-06-29: 121 days; the 29th is the start, not after it
            Arguments.of(date(2008, 2, 29), date(2008, 6, 29), 121, 0),
            // 2007-02-28 to 2008-02-29: 366 days, and the end is the 29th
            Arguments.of(date(2007, 2, 28), date(2008, 2, 29), 366, 1),
            // 2006-12-31 to 2008-12-31: 365 + 366 = 731, 2008-02-29 in it
            Arguments.of(date(2006, 12, 31), date(2008, 12, 31), 731, 1),
            // 2003-01-01 to 2009-01-01: 6 * 365 + 2 = 2192, with 2004-02-29 and 2008-02-29
            Arguments.of(date(2003, 1, 1), date(2009, 1, 1), 2192, 2));
    }

    @ParameterizedTest(name = "[{0}, {1}) = {2} days, {3} leap days")
    @MethodSource("periods")
    void actualOverFixedYears(final LocalDate start, final LocalDate end, final int days, final int leapDays) {
        assertThat(DayCounts.ACTUAL_364.yearFraction(start, end)).isCloseTo(days / 364.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_25.yearFraction(start, end)).isCloseTo(days / 365.25, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_366.yearFraction(start, end)).isCloseTo(days / 366.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_366.yearFraction(end, start)).isCloseTo(-days / 366.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_364.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.ACTUAL_365_25.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.ACTUAL_366.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.ACTUAL_364.yearFraction(start, end, start, start.plusYears(1)))
            .isCloseTo(days / 364.0, within(TOLERANCE));
    }

    @ParameterizedTest(name = "[{0}, {1}) = {2} days, {3} leap days")
    @MethodSource("periods")
    void actual365A(final LocalDate start, final LocalDate end, final int days, final int leapDays) {
        final double expected = days / (leapDays > 0 ? 366.0 : 365.0);
        assertThat(DayCounts.ACTUAL_365_A.yearFraction(start, end)).isCloseTo(expected, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_A.yearFraction(end, start)).isCloseTo(-expected, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_365_A.daysBetween(start, end)).isEqualTo(days);
    }

    @ParameterizedTest(name = "[{0}, {1}) = {2} days, {3} leap days")
    @MethodSource("periods")
    void noLeap(final LocalDate start, final LocalDate end, final int days, final int leapDays) {
        final int noLeapDays = days - leapDays;
        assertThat(DayCounts.NL_365.daysBetween(start, end)).isEqualTo(noLeapDays);
        assertThat(DayCounts.NL_365.daysBetween(end, start)).isEqualTo(-noLeapDays);
        assertThat(DayCounts.NL_365.yearFraction(start, end)).isCloseTo(noLeapDays / 365.0, within(TOLERANCE));
        assertThat(DayCounts.NL_360.daysBetween(start, end)).isEqualTo(noLeapDays);
        assertThat(DayCounts.NL_360.yearFraction(start, end)).isCloseTo(noLeapDays / 360.0, within(TOLERANCE));
        assertThat(DayCounts.NL_360.yearFraction(end, start)).isCloseTo(-noLeapDays / 360.0, within(TOLERANCE));
    }

    @Test
    @DisplayName("NL/365 counts every year of 365 days as one year")
    void noLeapYears() {
        // OpenGamma's guide: 2007-02-28 to 2008-02-29 holds 29 February, so it is 366 - 1 = 365 days, a whole year.
        assertThat(DayCounts.NL_365.yearFraction(date(2007, 2, 28), date(2008, 2, 29))).isCloseTo(1.0,
            within(TOLERANCE));
        assertThat(DayCounts.NL_365.yearFraction(date(2008, 3, 1), date(2009, 3, 1))).isCloseTo(1.0,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("1/1 is 1 for every period, -1 for one that ends before it starts")
    void oneOne() {
        // ISDA 4.16(a): "1". QuantLib's test takes periods of 3 months, 6 months and a year from each day of 2004.
        for (LocalDate start = date(2004, 1, 1); start.getYear() == 2004; start = start.plusDays(1)) {
            for (final LocalDate end : new LocalDate[] {start.plusMonths(3), start.plusMonths(6), start.plusYears(1)}) {
                assertThat(DayCounts.ONE_ONE.yearFraction(start, end)).isEqualTo(1.0);
                assertThat(DayCounts.ONE_ONE.yearFraction(end, start)).isEqualTo(-1.0);
                assertThat(DayCounts.ONE_ONE.yearFraction(start, end, start, end)).isEqualTo(1.0);
                assertThat(DayCounts.ONE_ONE.daysBetween(start, end)).isEqualTo(
                    DayCounts.ACTUAL_365_FIXED.daysBetween(start, end));
            }
        }
        assertThat(DayCounts.ONE_ONE.yearFraction(date(2004, 1, 1), date(2004, 1, 1))).isEqualTo(1.0);
    }

    @Test
    @DisplayName("1/1's addYearFraction finds the date itself up to a year fraction of 1")
    void oneOneAddYearFraction() {
        assertThat(DayCounts.ONE_ONE.addYearFraction(date(2004, 1, 1), 1.0)).isEqualTo(date(2004, 1, 1));
        assertThat(DayCounts.ONE_ONE.addYearFraction(date(2004, 1, 1), 0.5)).isEqualTo(date(2004, 1, 1));
        assertThat(DayCounts.ONE_ONE.addYearFraction(date(2004, 1, 1), -1.0)).isEqualTo(date(2004, 1, 1));
        org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.ONE_ONE.addYearFraction(date(2004, 1, 1), 2.0))
            .withMessageContaining("yearFraction");
    }
}
