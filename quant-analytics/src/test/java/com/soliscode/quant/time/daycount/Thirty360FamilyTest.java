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

/// 30/360 (ISDA 2006 Section 4.16(f)), 30E/360 (4.16(g)), 30E/360 (ISDA) (4.16(h)) and Actual/360 (4.16(e)) against
/// ISDA's *30/360 Day Count Conventions* (2008), "Calculation examples of 30/360 and 30E/360 in the 2006 ISDA
/// Definitions"; and 30/360 PSA against the PSA's rule.
@DisplayName("Tests for the 30/360 day counts")
class Thirty360FamilyTest {

    private static final double TOLERANCE = 1e-15;

    /// ISDA's "Comparison" sheet: days by 30/360, 30E/360, 30E/360 (ISDA) with Termination Date 2009-02-28, and
    /// actual days (Actual/360 is actual days over 360).
    @ParameterizedTest(name = "[{0}, {1}): {2}, {3}, {4}, {5}")
    @CsvSource({
        "2007-01-15, 2007-01-30, 15, 15, 15, 15",
        "2007-01-15, 2007-02-15, 30, 30, 30, 31",
        "2007-01-15, 2007-07-15, 180, 180, 180, 181",
        "2007-09-30, 2008-03-31, 180, 180, 180, 183",
        "2007-09-30, 2007-10-31, 30, 30, 30, 31",
        "2007-09-30, 2008-09-30, 360, 360, 360, 366",
        "2007-01-15, 2007-01-31, 16, 15, 15, 16",
        "2007-01-31, 2007-02-28, 28, 28, 30, 28",
        "2007-02-28, 2007-03-31, 33, 32, 30, 31",
        "2006-08-31, 2007-02-28, 178, 178, 180, 181",
        "2007-02-28, 2007-08-31, 183, 182, 180, 184",
        "2007-02-14, 2007-02-28, 14, 14, 16, 14",
        "2007-02-26, 2008-02-29, 363, 363, 364, 368",
        "2008-02-29, 2009-02-28, 359, 359, 358, 365",
        "2008-02-29, 2008-03-30, 31, 31, 30, 30",
        "2008-02-29, 2008-03-31, 32, 31, 30, 31",
        "2007-02-28, 2007-03-05, 7, 7, 5, 5",
        "2007-10-31, 2007-11-28, 28, 28, 28, 28",
        "2007-08-31, 2008-02-29, 179, 179, 180, 182",
        "2008-02-29, 2008-08-31, 182, 181, 180, 184",
        "2008-08-31, 2009-02-28, 178, 178, 178, 181",
        "2009-02-28, 2009-08-31, 183, 182, 180, 184"})
    void isdaComparison(final LocalDate start, final LocalDate end, final int bondBasis, final int eurobond,
            final int eurobondIsda, final int actual) {
        final DayCount thirtyEIsda = DayCounts.THIRTY_E_360_ISDA.withTerminationDate(date(2009, 2, 28));
        assertThat(DayCounts.THIRTY_360_ISDA.daysBetween(start, end)).isEqualTo(bondBasis);
        assertThat(DayCounts.THIRTY_E_360.daysBetween(start, end)).isEqualTo(eurobond);
        assertThat(thirtyEIsda.daysBetween(start, end)).isEqualTo(eurobondIsda);
        assertThat(DayCounts.ACTUAL_360.daysBetween(start, end)).isEqualTo(actual);
        assertThat(DayCounts.THIRTY_360_ISDA.yearFraction(start, end)).isCloseTo(bondBasis / 360.0, within(TOLERANCE));
        assertThat(DayCounts.THIRTY_E_360.yearFraction(start, end)).isCloseTo(eurobond / 360.0, within(TOLERANCE));
        assertThat(thirtyEIsda.yearFraction(start, end)).isCloseTo(eurobondIsda / 360.0, within(TOLERANCE));
        assertThat(thirtyEIsda.yearFraction(end, start)).isCloseTo(-eurobondIsda / 360.0, within(TOLERANCE));
        assertThat(DayCounts.ACTUAL_360.yearFraction(start, end)).isCloseTo(actual / 360.0, within(TOLERANCE));
    }

    /// ISDA's "30E360 ISDA" sheet, Termination Date 2008-02-29.
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        "2006-01-31, 2006-02-28, 30", "2006-01-30, 2006-02-28, 30", "2006-02-28, 2006-03-03, 3",
        "2006-02-14, 2006-02-28, 16", "2006-09-30, 2006-10-31, 30", "2006-10-31, 2006-11-28, 28",
        "2007-08-31, 2008-02-28, 178", "2008-02-28, 2008-08-28, 180", "2008-02-28, 2008-08-30, 182",
        "2008-02-28, 2008-08-31, 182", "2007-02-28, 2008-02-28, 358", "2007-02-28, 2008-02-29, 359",
        "2008-02-29, 2009-02-28, 360", "2008-02-29, 2008-03-30, 30", "2008-02-29, 2008-03-31, 30"})
    void isdaEurobondIsdaSheet(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_E_360_ISDA.withTerminationDate(date(2008, 2, 29)).daysBetween(start, end))
            .isEqualTo(days);
    }

    @Test
    @DisplayName("30E/360 (ISDA) without a Termination Date treats every end of February as the 30th")
    void eurobondIsdaWithoutTerminationDate() {
        // ISDA's "30E360 ISDA" sheet with Termination Date 2012-02-29: the last period, 2011-08-31 to 2012-02-29,
        // is 179 days, D2 staying 29; with no Termination Date D2 is 30, and the period is 180.
        assertThat(DayCounts.THIRTY_E_360_ISDA.withTerminationDate(date(2012, 2, 29))
            .daysBetween(date(2011, 8, 31), date(2012, 2, 29))).isEqualTo(179);
        assertThat(DayCounts.THIRTY_E_360_ISDA.daysBetween(date(2011, 8, 31), date(2012, 2, 29))).isEqualTo(180);
        assertThat(DayCounts.THIRTY_E_360_ISDA.getTerminationDate()).isNull();
        assertThat(DayCounts.THIRTY_E_360_ISDA.withTerminationDate(date(2012, 2, 29)))
            .isEqualTo(new Thirty360EISDADayCount().withTerminationDate(date(2012, 2, 29)))
            .isNotEqualTo(DayCounts.THIRTY_E_360_ISDA);
    }

    /// ISDA's "Bond Basis" and "30E360" sheets, miscellaneous rows: days by 30/360 and by 30E/360.
    @ParameterizedTest(name = "[{0}, {1}) = {2}, {3}")
    @CsvSource({
        "2006-01-31, 2006-02-28, 28, 28", "2006-01-30, 2006-02-28, 28, 28", "2006-02-28, 2006-03-03, 5, 5",
        "2006-02-14, 2006-02-28, 14, 14", "2006-09-30, 2006-10-31, 30, 30", "2006-10-31, 2006-11-28, 28, 28",
        "2007-08-31, 2008-02-28, 178, 178", "2008-02-28, 2008-08-28, 180, 180", "2008-02-28, 2008-08-30, 182, 182",
        "2008-02-28, 2008-08-31, 183, 182", "2007-02-26, 2008-02-28, 362, 362", "2007-02-26, 2008-02-29, 363, 363",
        "2008-02-29, 2009-02-28, 359, 359", "2008-02-28, 2008-03-30, 32, 32", "2008-02-28, 2008-03-31, 33, 32"})
    void isdaBondBasisAndEurobondSheets(final LocalDate start, final LocalDate end, final int bondBasis,
            final int eurobond) {
        assertThat(DayCounts.THIRTY_360_ISDA.daysBetween(start, end)).isEqualTo(bondBasis);
        assertThat(DayCounts.THIRTY_E_360.daysBetween(start, end)).isEqualTo(eurobond);
    }

    /// ICMA Rule 251's day-count table, column A (30-day months, the 30E/360 count), in a normal year (2007, to
    /// 2008 for "the following year") and, for 29 February, a leap year (2008, from 2007 for the following year).
    @ParameterizedTest(name = "[{0}, {1}) = {2}")
    @CsvSource({
        "2007-11-30, 2008-02-28, 88", "2007-11-30, 2008-02-29, 89", "2007-11-30, 2008-03-01, 91",
        "2007-11-30, 2008-03-30, 120", "2007-11-30, 2008-03-31, 120", "2007-12-31, 2008-02-28, 58",
        "2007-12-31, 2008-03-01, 61", "2007-12-31, 2008-03-31, 90", "2007-01-01, 2007-02-28, 57",
        "2008-01-01, 2008-02-29, 58", "2007-01-01, 2007-03-31, 89", "2007-01-15, 2007-03-03, 48",
        "2007-02-01, 2007-03-01, 30", "2007-02-15, 2007-02-28, 13", "2008-02-28, 2008-02-29, 1",
        "2007-02-28, 2007-03-01, 3", "2007-02-28, 2007-03-31, 32", "2007-02-28, 2008-02-27, 359"})
    void icmaRule251Table(final LocalDate start, final LocalDate end, final int days) {
        assertThat(DayCounts.THIRTY_E_360.daysBetween(start, end)).isEqualTo(days);
    }

    /// 30/360 PSA, by the rule of The Bond Market Association's *Standard Formulas*, section E.1 "Calendar Basis",
    /// p. SF-44 (1999). No published worked examples were found, so each row works the rule by hand.
    @ParameterizedTest(name = "[{0}, {1}) = {2}: {3}")
    @CsvSource(delimiter = '|', value = {
        "2007-01-15 | 2007-07-15 | 180 | no change",
        "2007-01-31 | 2007-03-31 | 60  | D1 31 -> 30; then D1 is 30 and D2 31, so D2 -> 30",
        "2007-01-30 | 2007-03-31 | 60  | D1 is 30 and D2 31, so D2 -> 30",
        "2007-01-29 | 2007-03-31 | 62  | D1 29: D2 stays 31",
        "2007-02-28 | 2007-03-31 | 30  | D1 the end of February in 2007 -> 30; then D2 31 -> 30",
        "2008-02-28 | 2008-03-31 | 33  | 28 February 2008 is not the end of February: no change",
        "2008-02-29 | 2008-08-31 | 180 | D1 the end of February in 2008 -> 30; D2 31 -> 30",
        "2007-08-31 | 2008-02-29 | 179 | D1 31 -> 30; D2 at the end of February is never changed",
        "2007-01-31 | 2007-02-28 | 28  | D1 31 -> 30; D2 28 stays: 30 + 28 - 30"})
    void psa(final LocalDate start, final LocalDate end, final int days, final String working) {
        assertThat(DayCounts.THIRTY_360_PSA.daysBetween(start, end)).isEqualTo(days);
        assertThat(DayCounts.THIRTY_360_PSA.daysBetween(end, start)).isEqualTo(-days);
        assertThat(DayCounts.THIRTY_360_PSA.yearFraction(start, end, start, end))
            .isCloseTo(days / 360.0, within(TOLERANCE));
    }

    @Test
    void names() {
        assertThat(DayCounts.THIRTY_360_ISDA.name()).isEqualTo("30/360 (ISDA)");
        assertThat(DayCounts.THIRTY_360_PSA.name()).isEqualTo("30/360 PSA");
        assertThat(DayCounts.THIRTY_E_360.name()).isEqualTo("30E/360");
        assertThat(DayCounts.THIRTY_E_360_ISDA.name()).isEqualTo("30E/360 (ISDA)");
        assertThat(DayCounts.THIRTY_360_PSA).isEqualTo(new Thirty360PSADayCount())
            .isNotEqualTo(DayCounts.THIRTY_360_ISDA);
    }
}
