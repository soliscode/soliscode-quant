/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.orthodox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.JulianFields;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.YearRange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

@DisplayName("Tests for OrthodoxHolidays")
class OrthodoxHolidaysTest {

    private static final Holiday EASTER = OrthodoxHolidays.easter("Easter", 0);

    /// The Julian day number of 21 March in the Julian calendar of year 0.
    private static final long MARCH_21_OF_YEAR_0 = 1_721_138;

    /// The days of the Julian calendar's cycle of four years.
    private static final int DAYS_OF_FOUR_YEARS = 1461;

    /// The days from 21 March to the paschal full moon, for each golden number from 1 to 19: the Julian calendar's
    /// table of Easter, from 5 April for golden number 1 to 17 April for 19. Each year's moon is 11 days earlier
    /// than the last one's, or 19 later.
    private static final int[] FULL_MOON = {15, 4, 23, 12, 1, 20, 9, 28, 17, 6, 25, 14, 3, 22, 11, 0, 19, 8, 27};

    /// Easter by the table of full moons and the count of days, without the method that the code uses: the Sunday after
    /// the paschal full moon.
    private static LocalDate tabulatedEaster(final int year) {
        // 21 March of the Julian year: a leap day is before it in a year that 4 divides.
        final long march21 = MARCH_21_OF_YEAR_0 + Math.floorDiv((long) year * DAYS_OF_FOUR_YEARS, 4);
        return LocalDate.EPOCH.with(JulianFields.JULIAN_DAY, march21 + FULL_MOON[year % 19])
            .with(TemporalAdjusters.next(DayOfWeek.SUNDAY));
    }

    /// P. Antsaklis, *Date of Easter*, University of Notre Dame, the Orthodox dates of its table for 1990 to 2026
    /// (`https://www3.nd.edu/~pantsakl/Archive/dateofeaster.pdf`).
    @ParameterizedTest
    @ValueSource(strings = {
        "1990-04-15", "1991-04-07", "1994-05-01", "1999-04-11", "2000-04-30", "2002-05-05", "2005-05-01",
        "2008-04-27", "2010-04-04", "2013-05-05", "2016-05-01", "2021-05-02", "2024-05-05", "2026-04-12"})
    @DisplayName("gives the dates of a published table")
    void publishedDates(final LocalDate easter) {
        assertThat(EASTER.dateForYear(easter.getYear())).isEqualTo(easter);
    }

    /// Dates of the rest of the years covered, from another program's table, `http://5ko.free.fr/en/easter.php`.
    @ParameterizedTest
    @ValueSource(strings = {
        "1901-04-14", "1910-05-01", "1923-04-08", "1943-04-25", "1954-04-25", "1983-05-08", "2050-04-17",
        "2078-05-08", "2099-04-12", "2101-04-24", "2150-04-19", "2198-04-29", "2199-04-21"})
    @DisplayName("gives the dates of another program, to 2199")
    void datesOfAnotherProgram(final LocalDate easter) {
        assertThat(EASTER.dateForYear(easter.getYear())).isEqualTo(easter);
    }

    @Test
    @DisplayName("every year's Easter is that of the table of full moons, and each holiday its days from it")
    void matchesTheFullMoons() {
        for (int year = 1901; year <= 2199; year++) {
            final LocalDate easter = tabulatedEaster(year);
            assertThat(EASTER.dateForYear(year)).isEqualTo(easter);
            assertThat(EASTER.isHoliday(easter)).isTrue();
            assertThat(EASTER.isHoliday(easter.plusDays(1))).isFalse();
            assertThat(OrthodoxHolidays.GOOD_FRIDAY.dateForYear(year)).isEqualTo(easter.minusDays(2));
            assertThat(OrthodoxHolidays.EASTER_MONDAY.dateForYear(year)).isEqualTo(easter.plusDays(1));
            assertThat(OrthodoxHolidays.WHIT_MONDAY.dateForYear(year)).isEqualTo(easter.plusDays(50));
        }
    }

    @Test
    @DisplayName("outside 1901 to 2199 a holiday does not exist")
    void outsideTheYears() {
        assertThat(EASTER.getCoveredYears()).isEqualTo(new YearRange(1901, 2199));
        for (final int year : new int[] {1900, 2200}) {
            assertThat(EASTER.existsInYear(year)).isFalse();
            assertThat(EASTER.observedDatesIn(year)).isEmpty();
            assertThat(EASTER.isHoliday(tabulatedEaster(year))).isFalse();
            assertThatIllegalArgumentException().isThrownBy(() -> EASTER.dateForYear(year))
                .withMessageContaining(Integer.toString(year));
        }
    }

    @Test
    @DisplayName("a holiday stays in its Easter's year, and days that could leave it are refused")
    void offsetsWithinEastersYear() {
        final Holiday earliest = OrthodoxHolidays.easter("Earliest", -93);
        final Holiday latest = OrthodoxHolidays.easter("Latest", 236);
        for (int year = 1901; year <= 2199; year++) {
            assertThat(earliest.dateForYear(year)).hasYear(year);
            assertThat(latest.dateForYear(year)).hasYear(year);
        }
        // The earliest Easter, 4 April 1915, and the latest, 9 May 2173.
        assertThat(earliest.dateForYear(1915)).isEqualTo(LocalDate.of(1915, 1, 1));
        assertThat(latest.dateForYear(2173)).isEqualTo(LocalDate.of(2173, 12, 31));
        assertThatIllegalArgumentException().isThrownBy(() -> OrthodoxHolidays.easter("Too early", -94))
            .withMessageContaining("daysFromEasterSunday").withMessageContaining("-94");
        assertThatIllegalArgumentException().isThrownBy(() -> OrthodoxHolidays.easter("Too late", 237))
            .withMessageContaining("daysFromEasterSunday").withMessageContaining("237");
        assertThatNullPointerException().isThrownBy(() -> OrthodoxHolidays.easter(null, 0)).withMessage("name");
    }

    @Test
    @DisplayName("holidays set from Orthodox Easter are values")
    void values() {
        assertThat(OrthodoxHolidays.easter("Orthodox Good Friday", -2)).isEqualTo(OrthodoxHolidays.GOOD_FRIDAY)
            .hasSameHashCodeAs(OrthodoxHolidays.GOOD_FRIDAY).isNotEqualTo(OrthodoxHolidays.EASTER_MONDAY);
        assertThat(OrthodoxHolidays.GOOD_FRIDAY.getName()).isEqualTo("Orthodox Good Friday");
    }
}
