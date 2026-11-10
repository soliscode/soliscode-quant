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

/// The issue-date-measured day count (F-006 design section 3.3, MSRB Rule G-33(b)(i)(A)'s (DIR &minus; A)/B): the
/// design's 30/360 example, whose days do not add across a month end. The figures are 30/360 ISDA days counted by hand
/// (2006 ISDA Definitions 4.16(f)), so the tolerance is 1e-15.
@DisplayName("Tests for IssueDateDayCount")
class IssueDateDayCountTest {

    private static final double TOLERANCE = 1e-15;

    @Test
    @DisplayName("From an issue of 31 January, 15 February to 31 March is 60 - 15 = 45 days, not 30/360's 46")
    void measuresFromTheIssueDate() {
        final IssueDateDayCount dayCount = new IssueDateDayCount(date(2025, 1, 31), DayCounts.THIRTY_360_ISDA);

        // 30/360 ISDA: 31 Jan to 15 Feb, D1 = 30: 30 + 15 - 30 = 15; 31 Jan to 31 Mar, D1 = D2 = 30: 60;
        // 15 Feb to 31 Mar alone, D1 = 15, D2 = 31 kept: 30 + 16 = 46
        assertThat(DayCounts.THIRTY_360_ISDA.daysBetween(date(2025, 2, 15), date(2025, 3, 31))).isEqualTo(46);
        assertThat(dayCount.daysBetween(date(2025, 2, 15), date(2025, 3, 31))).isEqualTo(45);
        assertThat(dayCount.yearFraction(date(2025, 2, 15), date(2025, 3, 31))).isCloseTo(45.0 / 360,
            within(TOLERANCE));
        assertThat(dayCount.yearFraction(date(2025, 3, 31), date(2025, 2, 15), date(2025, 1, 31),
            date(2025, 7, 31))).isCloseTo(-45.0 / 360, within(TOLERANCE));
        // from the issue date itself it is the inner day count's
        assertThat(dayCount.yearFraction(date(2025, 1, 31), date(2025, 3, 31))).isCloseTo(60.0 / 360,
            within(TOLERANCE));
    }

    @Test
    @DisplayName("Equal by issue date and inner day count")
    void equality() {
        final IssueDateDayCount one = new IssueDateDayCount(date(2025, 1, 31), DayCounts.THIRTY_360_ISDA);

        assertThat(one).isEqualTo(new IssueDateDayCount(date(2025, 1, 31), DayCounts.THIRTY_360_ISDA))
            .hasSameHashCodeAs(new IssueDateDayCount(date(2025, 1, 31), DayCounts.THIRTY_360_ISDA))
            .isNotEqualTo(new IssueDateDayCount(date(2025, 1, 30), DayCounts.THIRTY_360_ISDA))
            .isNotEqualTo(new IssueDateDayCount(date(2025, 1, 31), DayCounts.ACTUAL_365_FIXED));
        assertThat(one.getIssueDate()).isEqualTo(date(2025, 1, 31));
        assertThat(one.getInnerDayCount()).isEqualTo(DayCounts.THIRTY_360_ISDA);
    }
}
