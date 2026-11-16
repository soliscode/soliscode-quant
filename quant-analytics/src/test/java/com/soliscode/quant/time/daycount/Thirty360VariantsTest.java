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
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// 30/360 US, 30/360 Italian, 30/360 NASD, 30E+/360, 30E3/360, 30/365 and 30/Actual, each against its source's
/// examples or, where it gives none, the rule worked by hand in the row's comment.
@DisplayName("Tests for the 30/360 US, Italian, NASD, 30E+/360, 30E3/360, 30/365 and 30/Actual day counts")
class Thirty360VariantsTest {

    private static final double TOLERANCE = 1e-15;

    /// The examples of 30/360 US in Wikipedia's *Day count convention* (examples 1 to 3), which QuantLib's
    /// `testThirty360_USA` takes as its expected figures.
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        "2006-08-20, 2007-02-20, 180", "2007-02-20, 2007-08-20, 180", "2007-08-20, 2008-02-20, 180",
        "2008-02-20, 2008-08-20, 180", "2008-08-20, 2009-02-20, 180", "2009-02-20, 2009-08-20, 180",
        "2006-08-31, 2007-02-28, 178", "2007-02-28, 2007-08-31, 180", "2007-08-31, 2008-02-29, 179",
        "2008-02-29, 2008-08-31, 180", "2008-08-31, 2009-02-28, 178", "2009-02-28, 2009-08-31, 180",
        "2006-01-31, 2006-02-28, 28", "2006-01-30, 2006-02-28, 28", "2006-02-28, 2006-03-03, 3",
        "2006-02-14, 2006-02-28, 14", "2006-09-30, 2006-10-31, 30", "2006-10-31, 2006-11-28, 28",
        "2007-08-31, 2008-02-28, 178", "2008-02-28, 2008-08-28, 180", "2008-02-28, 2008-08-30, 182",
        "2008-02-28, 2008-08-31, 183", "2007-02-26, 2008-02-28, 362", "2007-02-26, 2008-02-29, 363",
        "2008-02-29, 2009-02-28, 360", "2008-02-28, 2008-03-30, 32", "2008-02-28, 2008-03-31, 33"})
    void thirty360US(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_360_US.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_360_US.daysBetween(end, start)).isEqualTo(-days);
        assertThat(DayCounts.THIRTY_360_US.yearFraction(start, end)).isCloseTo(days / 360.0, within(TOLERANCE));
        assertThat(DayCounts.THIRTY_360_US.isThirty360()).isTrue();
    }

    @Test
    @DisplayName("30/360 US makes both ends of February the 30th, where the PSA's makes only the first")
    void thirty360USAgainstPSA() {
        // 2009-02-28 to 2010-02-28: D1 and D2 the last of February, both 30: 360. The PSA changes D1 only: 358.
        assertThat(DayCounts.THIRTY_360_US.daysBetween(date(2009, 2, 28), date(2010, 2, 28))).isEqualTo(360);
        assertThat(DayCounts.THIRTY_360_PSA.daysBetween(date(2009, 2, 28), date(2010, 2, 28))).isEqualTo(358);
    }

    /// FINRA Rule 11620(b)'s examples, in 2023 (no leap year).
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        "2023-05-01, 2023-05-30, 29", "2023-05-01, 2023-05-31, 30", "2023-05-01, 2023-06-01, 30",
        "2023-02-01, 2023-02-28, 27", "2023-02-23, 2023-03-03, 10", "2023-05-15, 2023-06-06, 21",
        "2023-05-30, 2023-06-01, 1", "2023-05-31, 2023-07-01, 31", "2023-05-30, 2023-06-30, 30",
        "2023-05-31, 2023-06-30, 30", "2023-07-30, 2023-08-31, 30", "2023-07-31, 2023-08-31, 30"})
    void thirty360NASD(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_360_NASD.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_360_NASD.yearFraction(start, end)).isCloseTo(days / 360.0, within(TOLERANCE));
    }

    @Test
    @DisplayName("30/360 NASD counts the days of 30/360 (ISDA) for every pair of dates")
    void thirty360NASDIsThirty360ISDA() {
        for (LocalDate start = date(2023, 12, 1); start.isBefore(date(2024, 4, 1)); start = start.plusDays(1)) {
            for (int days = 0; days <= 400; days++) {
                final LocalDate end = start.plusDays(days);
                assertThat(DayCounts.THIRTY_360_NASD.daysBetween(start, end)).as("%s to %s", start, end)
                    .isEqualTo(DayCounts.THIRTY_360_ISDA.daysBetween(start, end));
            }
        }
    }

    /// The Italian rule (QuantLib): a 31st, or a day of February after the 27th, is the 30th, on either date.
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        // 30 -> 30, one month apart: 30
        "2007-02-28, 2007-03-31, 30",
        // 28 February of a leap year is after the 27th: 30 -> 30, six months: 180
        "2008-02-28, 2008-08-31, 180",
        // 31 January is 30, 27 February stays 27: 30 + 27 - 30 = 27
        "2007-01-31, 2007-02-27, 27",
        // 15 January to 28 February (30): 30 + 30 - 15 = 45
        "2007-01-15, 2007-02-28, 45",
        // 29 February (30) to 28 February (30) a year later: 360
        "2008-02-29, 2009-02-28, 360"})
    void thirty360Italian(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_360_ITALIAN.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_360_ITALIAN.yearFraction(start, end)).isCloseTo(days / 360.0,
            within(TOLERANCE));
    }

    /// FIX's rule for 30E+/360: D1 = 31 becomes 30; D2 = 31 becomes the 1st of the next month.
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        // D2 31 January -> 1 February: 30 * 1 + 1 - 15 = 16
        "2007-01-15, 2007-01-31, 16",
        // D1 31 -> 30, D2 31 March -> 1 April: 30 * 3 + 1 - 30 = 61
        "2007-01-31, 2007-03-31, 61",
        // D2 31 December -> 1 January of the next year: 30 * 1 + 1 - 15 = 16
        "2007-12-15, 2007-12-31, 16",
        // 30 -> 30: 30
        "2007-09-30, 2007-10-30, 30",
        // February is not adjusted: 28 - 1 = 27
        "2007-02-01, 2007-02-28, 27",
        // Across a year end, D1 31 -> 30, D2 31 March -> 1 April: 360 + 30 * (4 - 12) + 1 - 30 = 91; and the same
        // 31st twice is no days
        "2007-12-31, 2008-03-31, 91", "2007-01-31, 2007-01-31, 0"})
    void thirtyEPlus360(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_E_PLUS_360.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_E_PLUS_360.daysBetween(end, start)).isEqualTo(-days);
        assertThat(DayCounts.THIRTY_E_PLUS_360.yearFraction(start, end)).isCloseTo(days / 360.0,
            within(TOLERANCE));
    }

    /// ISO A013's rule for 30E3/360: a 31st, or the last day of February, is the 30th, on either date.
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        // 30 -> 30: 180
        "2007-02-28, 2007-08-31, 180",
        // 29 February (30) to 28 February (30): 360
        "2008-02-29, 2009-02-28, 360",
        // 31 January (30) to 28 February (30), even as a maturity date: 30
        "2007-01-31, 2007-02-28, 30",
        // 28 February of a leap year is not its last day, so it stays 28: 30 * 1 + 28 - 15 = 43
        "2008-01-15, 2008-02-28, 43"})
    void thirtyE3360(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_E3_360.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_E3_360.yearFraction(start, end)).isCloseTo(days / 360.0, within(TOLERANCE));
    }

    /// QuantLib's `testThirty365`.
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        "2011-06-17, 2012-12-30, 553", "2025-03-31, 2025-04-30, 30", "2024-09-30, 2025-03-31, 180",
        "2025-03-30, 2025-03-31, 0",
        // The end of February is not adjusted: 31 January (30) to 28 February, 30 + 28 - 30 = 28; 29 February 2024
        // to 31 August (30), 30 * 6 + 30 - 29 = 181
        "2025-01-31, 2025-02-28, 28", "2024-02-29, 2024-08-31, 181"})
    void thirty365(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_365.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_365.yearFraction(start, end)).isCloseTo(days / 365.0, within(TOLERANCE));
        assertThat(DayCounts.THIRTY_365.isThirty360()).isFalse();
    }

    @Test
    @DisplayName("30/Actual: 30E/360 days over the actual days of the coupon period times F")
    void thirtyActual() {
        // Coupon period 2007-01-31 to 2007-07-31: 181 actual days, F = 2. The whole period is 180 days by 30E/360.
        assertThat(DayCounts.THIRTY_ACTUAL.yearFraction(date(2007, 1, 31), date(2007, 7, 31), date(2007, 1, 31),
            date(2007, 7, 31))).isCloseTo(180 / 362.0, within(TOLERANCE));
        // To 2007-03-15: 30 * 2 + 15 - 30 = 45 days.
        assertThat(DayCounts.THIRTY_ACTUAL.yearFraction(date(2007, 1, 31), date(2007, 3, 15), date(2007, 1, 31),
            date(2007, 7, 31))).isCloseTo(45 / 362.0, within(TOLERANCE));
        // Without a coupon period, an annual one from the first date: 2007-01-15 to 2008-01-15 is 360 days over 365.
        assertThat(DayCounts.THIRTY_ACTUAL.yearFraction(date(2007, 1, 15), date(2008, 1, 15))).isCloseTo(
            360 / 365.0, within(TOLERANCE));
        assertThat(DayCounts.THIRTY_ACTUAL.yearFraction(date(2008, 1, 15), date(2007, 1, 15))).isCloseTo(
            -360 / 365.0, within(TOLERANCE));
        assertThat(DayCounts.THIRTY_ACTUAL.daysBetween(date(2007, 1, 31), date(2007, 3, 15))).isEqualTo(45);
        assertThat(DayCounts.THIRTY_ACTUAL.isThirty360()).isFalse();
        // The end of February stays a 28 (FIX value 19): coupon period 2008-08-31 to 2009-02-28, 181 actual days,
        // F = 2, and 30 * 6 + 28 - 30 = 178 days.
        assertThat(DayCounts.THIRTY_ACTUAL.yearFraction(date(2008, 8, 31), date(2009, 2, 28), date(2008, 8, 31),
            date(2009, 2, 28))).isCloseTo(178 / 362.0, within(TOLERANCE));
    }

    @Test
    @DisplayName("30/Actual refuses a reference period that gives no coupon frequency")
    void thirtyActualRefusesABadReferencePeriod() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.THIRTY_ACTUAL.yearFraction(date(2023, 1, 1), date(2023, 2, 1),
                date(2023, 7, 1), date(2023, 1, 1)))
            .withMessageContaining("refPeriodEnd");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> DayCounts.THIRTY_ACTUAL.yearFraction(date(2023, 1, 1), date(2023, 1, 5),
                date(2023, 1, 1), date(2023, 1, 8)))
            .withMessageContaining("reference period");
    }
}
