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
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// Actual/365 (Canadian Bond) against the examples of the IIAC's *Canadian Conventions in Fixed Income Markets*,
/// release 1.3. The document gives accrued interest or a fraction of a coupon period; the year fraction is the
/// accrued interest over the annual coupon, or the period's fraction over F.
@DisplayName("Tests for the Actual/365 (Canadian Bond) day count")
class Actual365CanadianDayCountTest {

    private static final double TOLERANCE = 1e-15;

    /// The IIAC's accrued interest to four places, on 100 at the coupon.
    private static final double AI_TOLERANCE = 5e-5;

    private static final DayCount DAY_COUNT = DayCounts.ACTUAL_365_CANADIAN;

    @Test
    @DisplayName("Section 2.2.2: fewer days than 365/F, and more")
    void section222() {
        // Coupons 2006-08-01 and 2007-02-01 (184 days). (i) 45 days: 45 * 2 / 365 = 0.246575342 of a period.
        final double first = DAY_COUNT.yearFraction(date(2006, 8, 1), date(2006, 9, 15), date(2006, 8, 1),
            date(2007, 2, 1));
        assertThat(first * 2).isCloseTo(0.246575342, within(5e-10));
        assertThat(first).isCloseTo(45 / 365.0, within(TOLERANCE));
        // (ii) to 2007-01-31, one day left in the period: 1 - 1 * 2 / 365 = 0.994520548 of a period.
        final double second = DAY_COUNT.yearFraction(date(2006, 8, 1), date(2007, 1, 31), date(2006, 8, 1),
            date(2007, 2, 1));
        assertThat(second * 2).isCloseTo(0.994520548, within(5e-10));
        assertThat(second).isCloseTo(0.5 - 1 / 365.0, within(TOLERANCE));
    }

    @Test
    @DisplayName("Section 6.1: accrued interest on a 5% semiannual bond")
    void section61() {
        // Last coupon 2005-08-01, next 2006-02-01 (184 days). To 2005-12-01, 122 days: AI = 1.6712.
        assertThat(100 * 0.05 * DAY_COUNT.yearFraction(date(2005, 8, 1), date(2005, 12, 1), date(2005, 8, 1),
            date(2006, 2, 1))).isCloseTo(1.6712, within(AI_TOLERANCE));
        // To 2006-01-31, 183 days: AI = 100 * 5% * (1/2 - 1/365) = 2.4863.
        assertThat(100 * 0.05 * DAY_COUNT.yearFraction(date(2005, 8, 1), date(2006, 1, 31), date(2005, 8, 1),
            date(2006, 2, 1))).isCloseTo(2.4863, within(AI_TOLERANCE));
    }

    @Test
    @DisplayName("182 days in a semiannual period is under 365/F = 182.5, so it is its days over 365")
    void theTestIsAgainst365OverF() {
        // 2005-08-01 to 2006-01-30 is 182 days of a 184-day period. QuantLib, comparing with 182 in whole days,
        // gives 1/2 - 2/365 instead.
        assertThat(DAY_COUNT.yearFraction(date(2005, 8, 1), date(2006, 1, 30), date(2005, 8, 1), date(2006, 2, 1)))
            .isCloseTo(182 / 365.0, within(TOLERANCE));
    }

    @Test
    @DisplayName("Sections 4.5.1 and 4.5.2: a short and a long first coupon")
    void firstCoupons() {
        // Issued 2007-07-16, first coupon 2008-01-15; the quasi-coupon period from 2007-07-15 is 184 days and the
        // coupon period 183. The 5% coupon is 2.4863013702; 5 * (1/2 - 1/365) is 2.48630136986..., which the
        // document prints 3.4e-10 off, so the tolerance is 1e-9.
        assertThat(100 * 0.05 * DAY_COUNT.yearFraction(date(2007, 7, 16), date(2008, 1, 15), date(2007, 7, 15),
            date(2008, 1, 15))).isCloseTo(2.4863013702, within(1e-9));
        // First coupon 2008-07-15, two quasi-coupon periods: (1/2 - 1/365) and the whole 182-day period after, 1/2.
        // The coupon is 4.986301370.
        assertThat(100 * 0.05 * DAY_COUNT.yearFraction(date(2007, 7, 16), date(2008, 7, 15), date(2008, 1, 15),
            date(2008, 7, 15))).isCloseTo(4.986301370, within(1e-9));
    }

    @Test
    @DisplayName("A whole coupon period is 1/F, and without a coupon period a whole year is 1")
    void wholePeriods() {
        assertThat(DAY_COUNT.yearFraction(date(2008, 1, 15), date(2008, 7, 15), date(2008, 1, 15), date(2008, 7, 15)))
            .isCloseTo(0.5, within(TOLERANCE));
        assertThat(DAY_COUNT.yearFraction(date(2007, 3, 1), date(2008, 3, 1))).isCloseTo(1.0, within(TOLERANCE));
        assertThat(DAY_COUNT.yearFraction(date(2008, 3, 1), date(2007, 3, 1))).isCloseTo(-1.0, within(TOLERANCE));
        assertThat(DAY_COUNT.yearFraction(date(2008, 1, 15), date(2008, 1, 15))).isZero();
    }

    @Test
    @DisplayName("A reference period that is not a whole number of coupons a year is refused")
    void refusesAnIrregularReferencePeriod() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DAY_COUNT.yearFraction(date(2023, 1, 1), date(2023, 2, 1), date(2023, 1, 1),
                date(2023, 6, 1)))
            .withMessageContaining("reference period");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DAY_COUNT.yearFraction(date(2023, 1, 1), date(2023, 2, 1), date(2023, 1, 1),
                date(2025, 1, 1)))
            .withMessageContaining("reference period");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DAY_COUNT.yearFraction(date(2023, 1, 1), date(2023, 2, 1), date(2023, 2, 1),
                date(2023, 1, 1)))
            .withMessageContaining("refPeriodEnd");
        assertThatNullPointerException()
            .isThrownBy(() -> DAY_COUNT.yearFraction(date(2023, 1, 1), date(2023, 2, 1), null, date(2023, 7, 1)))
            .withMessageContaining("refPeriodStart");
    }
}
