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
import static org.assertj.core.api.Assertions.within;

/// Actual/Actual (ICMA), 2006 ISDA Definitions Section 4.16(c) and ICMA Rule 251.
@DisplayName("Test for ActualActualICMADayCount")
class ActualActualICMADayCountTest {

    /// The source gives its results in pounds on 10,000 at 10%, to the penny; the fractions here are the source's
    /// own day counts worked to 12 decimal places.
    private static final double TOLERANCE = 1e-12;

    private final DayCount counter = DayCounts.ACTUAL_ACTUAL_ICMA;

    /// The Actual/Actual examples of ISDA, *EMU and Market Conventions: Recent Developments* (25 November 1998), the
    /// "ISMA" (now ICMA) column: accrual period, reference (regular coupon) period, year fraction.
    static Stream<Arguments> isdaPaperExamples() {
        return Stream.of(
            // regular semiannual period
            Arguments.of(date(2003, 11, 1), date(2004, 5, 1), date(2003, 11, 1), date(2004, 5, 1), 0.5),
            // short first period, annual: 150 / 365
            Arguments.of(date(1999, 2, 1), date(1999, 7, 1), date(1998, 7, 1), date(1999, 7, 1), 0.410958904110),
            // the regular period after it
            Arguments.of(date(1999, 7, 1), date(2000, 7, 1), date(1999, 7, 1), date(2000, 7, 1), 1.0),
            // long first period, semiannual: 153 / (184 * 2) + 181 / (181 * 2)
            Arguments.of(date(2002, 8, 15), date(2003, 7, 15), date(2003, 1, 15), date(2003, 7, 15),
                0.915760869565),
            // the regular period after it
            Arguments.of(date(2003, 7, 15), date(2004, 1, 15), date(2003, 7, 15), date(2004, 1, 15), 0.5),
            // the penultimate period before a short final period
            Arguments.of(date(1999, 7, 30), date(2000, 1, 30), date(1999, 7, 30), date(2000, 1, 30), 0.5),
            // short final period, semiannual: 152 / (182 * 2)
            Arguments.of(date(2000, 1, 30), date(2000, 6, 30), date(2000, 1, 30), date(2000, 7, 30),
                0.417582417582),
            // long final period, quarterly, at month ends: 91 / (91 * 4) + 61 / (92 * 4), the notional periods
            // ending 2000-02-29 and 2000-05-31
            Arguments.of(date(1999, 11, 30), date(2000, 4, 30), date(1999, 11, 30), date(2000, 2, 29),
                91.0 / (91 * 4) + 61.0 / (92 * 4)));
    }

    @ParameterizedTest(name = "[{0}, {1}) against [{2}, {3}) = {4}")
    @MethodSource("isdaPaperExamples")
    void yearFractionFollowsTheIsdaPaper(final LocalDate start, final LocalDate end, final LocalDate refStart,
            final LocalDate refEnd, final double expected) {
        assertThat(counter.yearFraction(start, end, refStart, refEnd)).isCloseTo(expected, within(TOLERANCE));
        assertThat(counter.yearFraction(end, start, refStart, refEnd)).isCloseTo(-expected, within(TOLERANCE));
    }

    @Test
    @DisplayName("a long final period is measured against the regular periods after the reference period")
    void longFinalPeriod() {
        // Semiannual on the 15th; the final period runs 8 months past the last regular date, 2004-01-15.
        // Hand count: 2004-01-15 to 2004-07-15 is 182 days, all in the first notional period: 182 / (182 * 2);
        // 2004-07-15 to 2004-09-15 is 62 of the 184 days to 2005-01-15: 62 / (184 * 2).
        final double expected = 182.0 / (182 * 2) + 62.0 / (184 * 2);
        assertThat(counter.yearFraction(date(2004, 1, 15), date(2004, 9, 15), date(2004, 1, 15), date(2004, 7, 15)))
            .isCloseTo(expected, within(TOLERANCE));
    }

    @Test
    @DisplayName("a part of a regular period is its share by actual days")
    void partOfARegularPeriod() {
        // Accrued interest on a Treasury note, 31 CFR Part 356 Appendix B: days accrued over days in the period,
        // times the semiannual coupon. 2003-11-01 to 2004-02-01 is 92 of the period's 182 days.
        assertThat(counter.yearFraction(date(2003, 11, 1), date(2004, 2, 1), date(2003, 11, 1), date(2004, 5, 1)))
            .isCloseTo(92.0 / 182 / 2, within(TOLERANCE));
    }

    @Test
    @DisplayName("month-end reference periods continue at month ends")
    void monthEndReferencePeriods() {
        // Semiannual on the last day of the month, regular period 2003-08-31 to 2004-02-29. A long first period from
        // 2003-05-15: the notional period before is 2003-02-28 to 2003-08-31, 184 days, of which 108 are accrued.
        final double expected = 108.0 / (184 * 2) + 0.5;
        assertThat(counter.yearFraction(date(2003, 5, 15), date(2004, 2, 29), date(2003, 8, 31), date(2004, 2, 29)))
            .isCloseTo(expected, within(TOLERANCE));
    }

    @Test
    @DisplayName("a coupon date clipped to the end of February does not carry on the clipped day")
    void clippedReferencePeriods() {
        // Semiannual on 30 August and 28 February (the 30th, clipped). Long final period 2001-08-30 to 2002-05-15
        // against 2001-08-30 to 2002-02-28: the next notional date is 2002-08-30, so 2002-02-28 to 2002-05-15 is
        // 76 of 183 days (ICMA Rule 251.3, Appendix A5).
        assertThat(counter.yearFraction(date(2001, 8, 30), date(2002, 5, 15), date(2001, 8, 30), date(2002, 2, 28)))
            .isCloseTo(0.5 + 76.0 / (183 * 2), within(TOLERANCE));
        // Long first period 2001-06-01 to 2002-08-30 against 2002-02-28 to 2002-08-30: the notional periods before
        // are 2001-08-30 to 2002-02-28 and 2001-02-28 to 2001-08-30 (183 days, of which 90 are accrued).
        assertThat(counter.yearFraction(date(2001, 6, 1), date(2002, 8, 30), date(2002, 2, 28), date(2002, 8, 30)))
            .isCloseTo(90.0 / (183 * 2) + 0.5 + 0.5, within(TOLERANCE));
    }

    @Test
    @DisplayName("without a reference period, annual periods from the first date")
    void withoutAReferencePeriod() {
        assertThat(counter.yearFraction(date(2003, 11, 1), date(2004, 11, 1))).isCloseTo(1.0, within(TOLERANCE));
        // One year, then 2004-11-01 to 2005-02-01: 92 of the 365 days to 2005-11-01.
        assertThat(counter.yearFraction(date(2003, 11, 1), date(2005, 2, 1)))
            .isCloseTo(1.0 + 92.0 / 365, within(TOLERANCE));
        assertThat(counter.yearFraction(date(2005, 2, 1), date(2003, 11, 1)))
            .isCloseTo(-(1.0 + 92.0 / 365), within(TOLERANCE));
    }

    @Test
    void refusesAReferencePeriodWithNoFrequency() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> counter.yearFraction(date(2004, 1, 1), date(2004, 1, 5), date(2004, 1, 1),
                date(2004, 1, 5)))
            .withMessageContaining("reference period");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> counter.yearFraction(date(2004, 1, 1), date(2004, 1, 5), date(2004, 7, 1),
                date(2004, 1, 1)))
            .withMessageContaining("refPeriodEnd");
    }

    @Test
    void daysAreActualDays() {
        assertThat(counter.daysBetween(date(2003, 11, 1), date(2004, 5, 1))).isEqualTo(182);
        assertThat(counter.daysBetween(date(2004, 5, 1), date(2003, 11, 1))).isEqualTo(-182);
    }

    @Test
    void addYearFractionIsTheInverseOverWholeAndPartYears() {
        assertThat(counter.addYearFraction(date(2003, 11, 1), 1.0 + 92.0 / 365)).isEqualTo(date(2005, 2, 1));
        assertThat(counter.addYearFraction(date(2003, 11, 1), 0.0)).isEqualTo(date(2003, 11, 1));
    }

    @Test
    void nameAndEquality() {
        assertThat(counter.name()).isEqualTo("Actual/Actual (ICMA)");
        assertThat(counter).isEqualTo(new ActualActualICMADayCount()).hasSameHashCodeAs(new ActualActualICMADayCount())
            .isNotEqualTo(DayCounts.ACTUAL_ACTUAL_ISDA);
    }
}
