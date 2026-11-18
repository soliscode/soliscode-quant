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
package com.soliscode.quant.time.calendar;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.us.USHolidays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@DisplayName("Tests for Holidays")
class HolidaysTest {

    @Test
    void startingIn() {
        final Holiday juneteenth = Holidays.startingIn(USHolidays.JUNETEENTH, 2022);
        assertThat(juneteenth.existsInYear(2021)).isFalse();
        assertThat(juneteenth.existsInYear(2022)).isTrue();
        assertThat(juneteenth.isHoliday(LocalDate.of(2021, 6, 19))).isFalse();
        assertThat(juneteenth.isObserved(LocalDate.of(2021, 6, 18))).isFalse();
        assertThat(juneteenth.isObserved(LocalDate.of(2022, 6, 20))).isTrue();
        assertThat(juneteenth.observedDateForYear(2027)).isEqualTo(LocalDate.of(2027, 6, 18));
        assertThat(juneteenth.getName()).isEqualTo(USHolidays.JUNETEENTH.getName());
        assertThatIllegalArgumentException().isThrownBy(() -> juneteenth.dateForYear(2021))
            .withMessageContaining("2021");
        // A later year than the holiday's own start does not bring back earlier years.
        assertThat(Holidays.startingIn(USHolidays.JUNETEENTH, 2000).existsInYear(2020)).isFalse();
        assertThat(juneteenth).isEqualTo(Holidays.startingIn(USHolidays.JUNETEENTH, 2022))
            .isNotEqualTo(Holidays.startingIn(USHolidays.JUNETEENTH, 2023));
    }

    @Test
    @DisplayName("Sunday to Monday: a Saturday holiday closes no weekday")
    void observedSundayToMonday() {
        final Holiday christmas = Holidays.observedSundayToMonday(USHolidays.CHRISTMAS_DAY);
        // 2021-12-25 was a Saturday, 2022-12-25 a Sunday, 2024-12-25 a Wednesday.
        assertThat(christmas.observedDateForYear(2021)).isEqualTo(LocalDate.of(2021, 12, 25));
        assertThat(christmas.observedDateForYear(2022)).isEqualTo(LocalDate.of(2022, 12, 26));
        assertThat(christmas.observedDateForYear(2024)).isEqualTo(LocalDate.of(2024, 12, 25));
        assertThat(christmas.isObserved(LocalDate.of(2021, 12, 24))).isFalse();
        assertThat(christmas.isObserved(LocalDate.of(2022, 12, 26))).isTrue();
        assertThat(christmas.isHoliday(LocalDate.of(2022, 12, 25))).isTrue();
        assertThat(christmas).isEqualTo(Holidays.observedSundayToMonday(USHolidays.CHRISTMAS_DAY));
    }

    @Test
    @DisplayName("holidays are values, so calendars of separately made holidays are equal")
    void holidaysAreValues() {
        assertThat(new com.soliscode.quant.time.calendar.us.IndependenceDay()).isEqualTo(USHolidays.INDEPENDENCE_DAY)
            .hasSameHashCodeAs(USHolidays.INDEPENDENCE_DAY).isNotEqualTo(USHolidays.CHRISTMAS_DAY);
        assertThat(Holidays.startingIn(new com.soliscode.quant.time.calendar.us.Juneteenth(), 2022))
            .isEqualTo(Holidays.startingIn(USHolidays.JUNETEENTH, 2022));
    }

    @Test
    @DisplayName("the last and first years of LocalDate are looked up without error where they are covered")
    void edgesOfLocalDate() {
        // SIFMA US covers only the Easter table's years (F-008 D-5), so it refuses the last year of LocalDate.
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> Calendars.SIFMA_US.isHoliday(LocalDate.of(LocalDate.MAX.getYear(), 12, 29)));
        assertThat(Calendars.US_FEDERAL_RESERVE.isHoliday(LocalDate.of(LocalDate.MAX.getYear(), 12, 29))).isFalse();
        assertThat(Calendars.US_FEDERAL_RESERVE.isHoliday(LocalDate.of(LocalDate.MIN.getYear(), 1, 3))).isFalse();
        assertThat(Holidays.observedSundayToMonday(USHolidays.CHRISTMAS_DAY)
            .isObserved(LocalDate.of(LocalDate.MAX.getYear(), 12, 29))).isFalse();
    }

    @Test
    void exceptIn() {
        final Holiday christmas = Holidays.exceptIn(USHolidays.CHRISTMAS_DAY, Set.of(2024));
        assertThat(christmas.existsInYear(2024)).isFalse();
        assertThat(christmas.isHoliday(LocalDate.of(2024, 12, 25))).isFalse();
        assertThat(christmas.isObserved(LocalDate.of(2025, 12, 25))).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> christmas.observedDateForYear(2024));
        org.assertj.core.api.Assertions.assertThatNullPointerException()
            .isThrownBy(() -> Holidays.exceptIn(USHolidays.CHRISTMAS_DAY, null)).withMessageContaining("years");
    }
}
