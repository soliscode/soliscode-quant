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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// Actual days over y (31 CFR Part 356, Appendix B, Section VI.D): y from the rule's own examples, and its Section
/// VI.D examples' bills. Year fractions are a hand count of days over y, so the tolerance is 1e-15.
@DisplayName("Tests for ActualOverYDayCount")
class ActualOverYDayCountTest {

    private static final double TOLERANCE = 1e-15;

    @Test
    @DisplayName("y follows Appendix B VI.D's examples: 365 from 28 February 2019, 366 from 1 March 2019")
    void yearLengthFollowsTheRulesExamples() {
        // "Suppose the issue date for a 26-week bill is February 28, 2019 ... therefore y = 365"
        assertThat(ActualOverYDayCount.yearLength(date(2019, 2, 28))).isEqualTo(365);
        // "Now suppose the issue date of a 26-week bill is March 1, 2019 ... therefore y = 366"
        assertThat(ActualOverYDayCount.yearLength(date(2019, 3, 1))).isEqualTo(366);
        // VI.D.1's and VI.D.2's bills, issued 1 and 7 June 1990: "y = 365"
        assertThat(ActualOverYDayCount.yearLength(date(1990, 6, 1))).isEqualTo(365);
        assertThat(ActualOverYDayCount.yearLength(date(1990, 6, 7))).isEqualTo(365);
        // the reading for an issue date of 29 February: the year after it, to 28 February, holds no 29 February
        assertThat(ActualOverYDayCount.yearLength(date(2024, 2, 29))).isEqualTo(365);
        assertThat(ActualOverYDayCount.yearLength(date(2024, 2, 28))).isEqualTo(366);
    }

    @Test
    @DisplayName("The year fraction is actual days over y: VI.D.2's 52-week bill has r = 364, y = 365")
    void yearFractionIsActualDaysOverY() {
        final ActualOverYDayCount dayCount = new ActualOverYDayCount(date(1990, 6, 7));

        assertThat(dayCount.getDaysInYear()).isEqualTo(365);
        assertThat(dayCount.daysBetween(date(1990, 6, 7), date(1991, 6, 6))).isEqualTo(364);
        assertThat(dayCount.yearFraction(date(1990, 6, 7), date(1991, 6, 6))).isCloseTo(364.0 / 365,
            within(TOLERANCE));
        assertThat(dayCount.yearFraction(date(1991, 6, 6), date(1990, 6, 7))).isCloseTo(-364.0 / 365,
            within(TOLERANCE));
        // a leap-year bill: issued 1 March 2019, y = 366; 1 March to 30 August 2019 is 182 days
        assertThat(new ActualOverYDayCount(date(2019, 3, 1)).yearFraction(date(2019, 3, 1), date(2019, 8, 30),
            date(2019, 3, 1), date(2019, 8, 30))).isCloseTo(182.0 / 366, within(TOLERANCE));
    }

    @Test
    @DisplayName("Two of these day counts are equal when their y is")
    void equality() {
        assertThat(new ActualOverYDayCount(date(1990, 6, 1))).isEqualTo(new ActualOverYDayCount(date(1990, 6, 7)))
            .hasSameHashCodeAs(new ActualOverYDayCount(date(1990, 6, 7)))
            .isNotEqualTo(new ActualOverYDayCount(date(2019, 3, 1)));
        assertThat(new ActualOverYDayCount(date(2019, 3, 1)).name()).isEqualTo("Actual/y (y = 366)");
    }
}
