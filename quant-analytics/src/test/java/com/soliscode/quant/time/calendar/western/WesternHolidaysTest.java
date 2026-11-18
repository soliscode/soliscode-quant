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
package com.soliscode.quant.time.calendar.western;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.YearRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// The holidays set from Easter, against Easter as J. Meeus computes it (*Astronomical Algorithms*, 2nd ed., 1998,
/// chapter 8, the Gregorian method of Butcher's *Ecclesiastical Calendar*, 1876), worked in the test, and against
/// dates the TARGET and Danish lists publish.
@DisplayName("Tests for WesternHolidays")
class WesternHolidaysTest {

    private static final Map<Holiday, Integer> OFFSETS = Map.of(
        WesternHolidays.CARNIVAL_MONDAY, -48,
        WesternHolidays.CARNIVAL_TUESDAY, -47,
        WesternHolidays.MAUNDY_THURSDAY, -3,
        WesternHolidays.GOOD_FRIDAY, -2,
        WesternHolidays.EASTER_MONDAY, 1,
        WesternHolidays.ASCENSION_DAY, 39,
        WesternHolidays.WHIT_MONDAY, 50,
        WesternHolidays.CORPUS_CHRISTI, 60);

    /// Easter Sunday by Meeus's method, valid for every Gregorian year.
    private static LocalDate meeusEaster(final int year) {
        final int a = year % 19;
        final int b = year / 100;
        final int c = year % 100;
        final int d = b / 4;
        final int e = b % 4;
        final int f = (b + 8) / 25;
        final int g = (b - f + 1) / 3;
        final int h = (19 * a + b - d - g + 15) % 30;
        final int i = c / 4;
        final int k = c % 4;
        final int l = (32 + 2 * e + 2 * i - h - k) % 7;
        final int m = (a + 11 * h + 22 * l) / 451;
        final int month = (h + l - 7 * m + 114) / 31;
        final int day = (h + l - 7 * m + 114) % 31 + 1;
        return LocalDate.of(year, month, day);
    }

    @Test
    @DisplayName("every holiday set from Easter matches Meeus's Easter in every year of the table")
    void matchesMeeus() {
        for (int year = 1901; year <= 2199; year++) {
            final LocalDate easter = meeusEaster(year);
            for (final Map.Entry<Holiday, Integer> entry : OFFSETS.entrySet()) {
                assertThat(entry.getKey().dateForYear(year)).as("%s %d", entry.getKey().getName(), year)
                    .isEqualTo(easter.plusDays(entry.getValue()));
                assertThat(entry.getKey().isHoliday(easter.plusDays(entry.getValue()))).isTrue();
            }
        }
    }

    @Test
    @DisplayName("the dates TARGET and Danmarks Nationalbank publish")
    void publishedDates() {
        // CFONB, Calendrier de place 2020-2026 (TARGET and French holidays, 2024): Good Friday 29 March, Easter
        // Monday 1 April, Ascension 9 May, Whit Monday 20 May.
        assertThat(WesternHolidays.GOOD_FRIDAY.dateForYear(2024)).isEqualTo(LocalDate.of(2024, 3, 29));
        assertThat(WesternHolidays.EASTER_MONDAY.dateForYear(2024)).isEqualTo(LocalDate.of(2024, 4, 1));
        assertThat(WesternHolidays.ASCENSION_DAY.dateForYear(2024)).isEqualTo(LocalDate.of(2024, 5, 9));
        assertThat(WesternHolidays.WHIT_MONDAY.dateForYear(2024)).isEqualTo(LocalDate.of(2024, 5, 20));
        // Danmarks Nationalbank, Bank holidays (2026): Maundy Thursday 2 April, Good Friday 3 April, Easter Monday
        // 6 April, Ascension 14 May, Whit Monday 25 May.
        assertThat(WesternHolidays.MAUNDY_THURSDAY.dateForYear(2026)).isEqualTo(LocalDate.of(2026, 4, 2));
        assertThat(WesternHolidays.GOOD_FRIDAY.dateForYear(2026)).isEqualTo(LocalDate.of(2026, 4, 3));
        assertThat(WesternHolidays.EASTER_MONDAY.dateForYear(2026)).isEqualTo(LocalDate.of(2026, 4, 6));
        assertThat(WesternHolidays.ASCENSION_DAY.dateForYear(2026)).isEqualTo(LocalDate.of(2026, 5, 14));
        assertThat(WesternHolidays.WHIT_MONDAY.dateForYear(2026)).isEqualTo(LocalDate.of(2026, 5, 25));
    }

    @Test
    @DisplayName("outside the table a holiday set from Easter answers that it does not exist, and covers the table")
    void outsideTheTable() {
        for (final Holiday holiday : List.of(WesternHolidays.GOOD_FRIDAY, WesternHolidays.WHIT_MONDAY)) {
            assertThat(holiday.getCoveredYears()).isEqualTo(new YearRange(1901, 2199));
            assertThat(holiday.existsInYear(1900)).isFalse();
            assertThat(holiday.existsInYear(2200)).isFalse();
            assertThat(holiday.observedDatesIn(2200)).isEmpty();
            assertThat(holiday.isHoliday(meeusEaster(2200).plusDays(OFFSETS.get(holiday)))).isFalse();
            assertThatIllegalArgumentException().isThrownBy(() -> holiday.dateForYear(2200))
                .withMessageContaining("2200");
        }
    }

    @Test
    @DisplayName("holidays set from Easter are values")
    void values() {
        assertThat(WesternHolidays.easter("Good Friday", -2)).isEqualTo(WesternHolidays.GOOD_FRIDAY)
            .hasSameHashCodeAs(WesternHolidays.GOOD_FRIDAY).isNotEqualTo(WesternHolidays.EASTER_MONDAY);
        assertThat(WesternHolidays.CHRISTMAS_DAY.getCoveredYears()).isEqualTo(YearRange.ALL);
        assertThat(WesternHolidays.BOXING_DAY.dateForYear(2026)).isEqualTo(LocalDate.of(2026, 12, 26));
    }

    @Test
    @DisplayName("a holiday set from Easter stays in its Easter's year")
    void offsetsWithinEastersYear() {
        // Meeus's Easter for each year of the table: 81 days before it and 250 after are in its year, and the
        // earliest Easter, 23 March 1913, and the latest, 25 April 2038, reach 1 January and 31 December.
        final Holiday earliest = WesternHolidays.easter("Earliest", -81);
        final Holiday latest = WesternHolidays.easter("Latest", 250);
        for (int year = 1901; year <= 2199; year++) {
            assertThat(earliest.dateForYear(year)).isEqualTo(meeusEaster(year).minusDays(81)).hasYear(year);
            assertThat(latest.dateForYear(year)).isEqualTo(meeusEaster(year).plusDays(250)).hasYear(year);
        }
        assertThat(earliest.dateForYear(1913)).isEqualTo(LocalDate.of(1913, 1, 1));
        assertThat(latest.dateForYear(2038)).isEqualTo(LocalDate.of(2038, 12, 31));
        assertThatIllegalArgumentException().isThrownBy(() -> WesternHolidays.easter("Too early", -82))
            .withMessageContaining("daysFromEasterSunday").withMessageContaining("-82");
        assertThatIllegalArgumentException().isThrownBy(() -> WesternHolidays.easter("Too late", 251))
            .withMessageContaining("daysFromEasterSunday").withMessageContaining("251");
    }
}
