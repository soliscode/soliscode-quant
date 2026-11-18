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
package com.soliscode.quant.time.calendar.asiapacific;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.daycount.Bus252DayCount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;

/// The Asia-Pacific calendars' constants in `Calendars`, and their use with `Calendars.join`, `JointCalendar` and
/// `Bus252DayCount` (F-008 R-02, R-03, design section 5.4).
@DisplayName("Tests for the Asia-Pacific calendars in Calendars")
class AsiaPacificCalendarsTest {

    /// A year fraction is a whole number of days over 252, exact to a few units in the last place.
    private static final double TOLERANCE = 1e-15;

    static Stream<Arguments> constants() {
        return Stream.of(
            Arguments.of(Calendars.TOKYO, new TokyoCalendar(), "Tokyo"),
            Arguments.of(Calendars.SYDNEY, new SydneyCalendar(), "Sydney"),
            Arguments.of(Calendars.WELLINGTON, new WellingtonCalendar(), "Wellington"),
            Arguments.of(Calendars.AUCKLAND, new AucklandCalendar(), "Auckland"),
            Arguments.of(Calendars.HONG_KONG, new HongKongCalendar(), "Hong Kong"),
            Arguments.of(Calendars.SINGAPORE, new SingaporeCalendar(), "Singapore"),
            Arguments.of(Calendars.SEOUL, new SeoulCalendar(), "Seoul"),
            Arguments.of(Calendars.BEIJING, new BeijingCalendar(), "Beijing"),
            Arguments.of(Calendars.MUMBAI, new MumbaiCalendar(), "Mumbai"));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("constants")
    @DisplayName("each constant is its calendar, with its name")
    void constantIsTheCalendar(final Calendar constant, final Calendar calendar, final String name) {
        assertThat(constant).isEqualTo(calendar).hasSameHashCodeAs(calendar);
        assertThat(constant.getName()).isEqualTo(name);
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("constants")
    @DisplayName("each joins with London, covering the years both cover")
    void joinsWithLondon(final Calendar constant, final Calendar calendar, final String name) {
        final Calendar joint = Calendars.join(constant, Calendars.LONDON);
        assertThat(joint.getCoveredYears())
            .isEqualTo(constant.getCoveredYears().intersection(Calendars.LONDON.getCoveredYears()));
        // Christmas Day 2026, a Friday, is a London bank holiday (gov.uk), so a holiday of every joint calendar.
        assertThat(joint.isBusinessDay(LocalDate.of(2026, 12, 25))).isFalse();
    }

    @Test
    @DisplayName("the two New Zealand calendars differ only in their anniversary days")
    void newZealand() {
        assertThat(Calendars.WELLINGTON).isNotEqualTo(Calendars.AUCKLAND);
        final Calendar both = Calendars.join(Calendars.WELLINGTON, Calendars.AUCKLAND);
        // Wellington Anniversary Day 2026 is Monday 19 January, Auckland's Monday 26 January (Employment NZ).
        assertThat(both.isBusinessDay(LocalDate.of(2026, 1, 19))).isFalse();
        assertThat(both.isBusinessDay(LocalDate.of(2026, 1, 26))).isFalse();
        assertThat(both.isBusinessDay(LocalDate.of(2026, 1, 20))).isTrue();
        assertThat(both.getCoveredYears()).isEqualTo(new YearRange(2014, 2052));
    }

    @Test
    @DisplayName("a joint calendar is open on a working weekend day only if each of its calendars is")
    void jointWorkingWeekendDays() {
        // Saturday 14 February 2026 is a Beijing working day (中汇交发〔2025〕460号) and a Hong Kong weekend day.
        final LocalDate saturday = LocalDate.of(2026, 2, 14);
        final Calendar beijingHongKong = Calendars.join(Calendars.BEIJING, Calendars.HONG_KONG);
        assertThat(beijingHongKong.isBusinessDay(saturday)).isFalse();
        assertThat(beijingHongKong.getWorkingWeekendDays()).isEmpty();
        final Calendar beijing = Calendars.join(Calendars.BEIJING, Calendars.NONE);
        assertThat(beijing.isBusinessDay(saturday)).isTrue();
        assertThat(beijing.getWorkingWeekendDays()).isEqualTo(Calendars.BEIJING.getWorkingWeekendDays());
        assertThat(Calendars.BEIJING).isNotEqualTo(Calendars.join(Calendars.BEIJING, Calendars.WEEKENDS_ONLY));
        // Seoul covers 2021 to 2027, so Beijing's working days of 2018 to 2020 are not asked of it.
        final Calendar beijingSeoul = Calendars.join(Calendars.BEIJING, Calendars.SEOUL);
        assertThat(beijingSeoul.getCoveredYears()).isEqualTo(new YearRange(2021, 2027));
        assertThat(beijingSeoul.getWorkingWeekendDays()).isEmpty();
    }

    @Test
    @DisplayName("Business/252 counts each calendar's business days")
    void bus252() {
        final Bus252DayCount beijing = new Bus252DayCount(Calendars.BEIJING);
        // From Friday 13 February 2026 to Monday 16 February 2026: the 13th and Saturday the 14th, a working day
        // (中汇交发〔2025〕460号), so 2 days.
        assertThat(beijing.daysBetween(LocalDate.of(2026, 2, 13), LocalDate.of(2026, 2, 16))).isEqualTo(2);
        assertThat(beijing.yearFraction(LocalDate.of(2026, 2, 13), LocalDate.of(2026, 2, 16)))
            .isCloseTo(2 / 252.0, within(TOLERANCE));
        final Bus252DayCount tokyo = new Bus252DayCount(Calendars.TOKYO);
        // From Monday 28 December 2026 to Monday 4 January 2027: the 28th, 29th and 30th, as 31 December to
        // 3 January are bank holidays (Banking Act Enforcement Order, Art. 5(1)), so 3 days.
        assertThat(tokyo.daysBetween(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 4))).isEqualTo(3);
    }

    @Test
    @DisplayName("Business/252 over Tokyo throws from its step past 31 December 2099")
    void bus252PastTheLastYear() {
        final Bus252DayCount tokyo = new Bus252DayCount(Calendars.TOKYO);
        // Thursday 31 December 2099 is a bank holiday, so an answer on it steps to 1 January 2100, which Tokyo does
        // not cover. Wednesday 30 December 2099 is the last business day.
        final LocalDate start = LocalDate.of(2099, 12, 30);
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> tokyo.addYearFraction(start, 1 / 252.0))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2100));
    }
}
