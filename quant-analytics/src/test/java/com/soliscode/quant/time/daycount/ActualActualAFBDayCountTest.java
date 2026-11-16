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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// Actual/Actual (AFB) against the AFB column of ISDA's examples, *The Actual/Actual Day Count Fraction* (3 June
/// 1999), which repeats those of *EMU and Market Conventions: Recent Developments* (25 November 1998), and the FBF's
/// own example of a period longer than a year.
@DisplayName("Tests for the Actual/Actual (AFB) day count")
class ActualActualAFBDayCountTest {

    private static final double TOLERANCE = 1e-15;

    /// Each of ISDA's periods, with its AFB fraction as a numerator over a denominator.
    @ParameterizedTest(name = "[{0}, {1}) = {2}/{3}")
    @CsvSource({
        // (a) semiannual, 29 February in the period
        "2003-11-01, 2004-05-01, 182, 366",
        // (b) short first period, and the full annual period after it
        "1999-02-01, 1999-07-01, 150, 365",
        "1999-07-01, 2000-07-01, 366, 366",
        // (c) long first period, and the regular period after it
        "2002-08-15, 2003-07-15, 334, 365",
        "2003-07-15, 2004-01-15, 184, 365",
        // (d) short final period, and the period before it
        "1999-07-30, 2000-01-30, 184, 365",
        "2000-01-30, 2000-06-30, 152, 366",
        // (e) long final period
        "1999-11-30, 2000-04-30, 152, 366"})
    void isdaExamples(final LocalDate start, final LocalDate end, final int numerator, final int denominator) {
        final double expected = numerator / (double) denominator;
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(start, end)).isCloseTo(expected, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(end, start)).isCloseTo(-expected, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(start, end, start, end.plusYears(1)))
            .isCloseTo(expected, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.daysBetween(start, end)).isEqualTo(numerator);
    }

    @Test
    @DisplayName("A period longer than a year counts whole years back from its end (the FBF's example)")
    void fbfExample() {
        // 30/06/94 to 30/06/97 is three years, and 10/02/94 to 30/06/94 is 140 days with no 29 February.
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(date(1994, 2, 10), date(1997, 6, 30)))
            .isCloseTo(3 + 140 / 365.0, within(TOLERANCE));
    }

    @Test
    @DisplayName("Counting back from 28 February lands on 29 February where it exists")
    void countingBackFromTheEndOfFebruary() {
        // ISDA 1999: from 2009-02-28 the year back is 2008-02-29, not 2008-02-28. Then 2007-02-28 is before the first
        // date, so the stub is 2007-03-15 to 2008-02-29: 351 days, the 29th itself not in it, over 365.
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(date(2007, 3, 15), date(2009, 2, 28)))
            .isCloseTo(1 + 351 / 365.0, within(TOLERANCE));
        // A period that starts on the 29th holds it: 2008-02-29 to 2008-06-29 is 121 days over 366.
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(date(2008, 2, 29), date(2008, 6, 29)))
            .isCloseTo(121 / 366.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_ACTUAL_AFB.yearFraction(date(2008, 2, 29), date(2008, 2, 29))).isZero();
    }
}
