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
package com.soliscode.quant.time.calendar.americas;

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
import com.soliscode.quant.time.calendar.africa.JohannesburgCalendar;
import com.soliscode.quant.time.calendar.us.NewYorkStockExchangeCalendar;
import com.soliscode.quant.time.daycount.Bus252DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;

/// The constants in `Calendars` of the calendars of the Americas and Africa, and their use with `Calendars.join`,
/// `JointCalendar` and `Bus252DayCount` (F-008 R-02, R-03).
@DisplayName("Tests for the calendars of the Americas and Africa in Calendars")
class AmericasAfricaCalendarsTest {

    /// A year fraction is a whole number of days over 252, exact to a few units in the last place.
    private static final double TOLERANCE = 1e-15;

    static Stream<Arguments> constants() {
        return Stream.of(
            Arguments.of(Calendars.TORONTO, new TorontoCalendar(), "Toronto"),
            Arguments.of(Calendars.MONTREAL, new MontrealCalendar(), "Montreal"),
            Arguments.of(Calendars.NEW_YORK_STOCK_EXCHANGE, new NewYorkStockExchangeCalendar(),
                "New York Stock Exchange"),
            Arguments.of(Calendars.MEXICO_CITY, new MexicoCityCalendar(), "Mexico City"),
            Arguments.of(Calendars.BRAZIL, new BrazilCalendar(), "Brazil"),
            Arguments.of(Calendars.SAO_PAULO, new SaoPauloCalendar(), "São Paulo"),
            Arguments.of(Calendars.JOHANNESBURG, new JohannesburgCalendar(), "Johannesburg"));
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
    @DisplayName("each joins with SIFMA US, covering the years both cover")
    void joinsWithSifma(final Calendar constant, final Calendar calendar, final String name) {
        final Calendar joint = Calendars.join(constant, Calendars.SIFMA_US);
        assertThat(joint.getCoveredYears())
            .isEqualTo(constant.getCoveredYears().intersection(Calendars.SIFMA_US.getCoveredYears()));
        // Christmas Day 2026, Friday 25 December, is a SIFMA holiday, so it is a holiday of every joint calendar.
        assertThat(joint.isBusinessDay(LocalDate.of(2026, 12, 25))).isFalse();
    }

    @Test
    @DisplayName("a joint calendar has each calendar's holidays")
    void jointHolidays() {
        final Calendar torontoNewYork = Calendars.join(Calendars.TORONTO, Calendars.NEW_YORK_STOCK_EXCHANGE);
        // Monday 12 October 2026 is Thanksgiving in Toronto (Payments Canada), and a trading day at NYSE; Monday
        // 19 January 2026, Martin Luther King Jr. Day, a NYSE holiday (nyse.com).
        assertThat(torontoNewYork.isBusinessDay(LocalDate.of(2026, 10, 12))).isFalse();
        assertThat(torontoNewYork.isBusinessDay(LocalDate.of(2026, 1, 19))).isFalse();
        assertThat(torontoNewYork.isBusinessDay(LocalDate.of(2026, 1, 20))).isTrue();
        assertThat(torontoNewYork.getCoveredYears()).isEqualTo(new YearRange(2020, 2199));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> torontoNewYork.isHoliday(LocalDate.of(2019, 12, 31)));
    }

    @Test
    @DisplayName("Business/252 counts Brazilian business days by default, and B3's over SAO_PAULO")
    void bus252() {
        assertThat(DayCounts.BUS_252.getCalendar()).isSameAs(Calendars.BRAZIL);
        // From Friday 13 February 2026 to Thursday 19 February 2026: the 13th and the 18th (Ash Wednesday) are
        // business days, Carnival Monday and Tuesday, the 16th and 17th, national holidays (ANBIMA), so 2 days.
        assertThat(DayCounts.BUS_252.daysBetween(LocalDate.of(2026, 2, 13), LocalDate.of(2026, 2, 19)))
            .isEqualTo(2);
        assertThat(DayCounts.BUS_252.yearFraction(LocalDate.of(2026, 2, 13), LocalDate.of(2026, 2, 19)))
            .isCloseTo(2 / 252.0, within(TOLERANCE));
        // From Monday 23 December 2024 to Thursday 2 January 2025: over BRAZIL the 23rd, 24th, 26th, 27th, 30th and
        // 31st (ANBIMA's list has 25 December and 1 January), 6 days; over SAO_PAULO, without B3's 24th and 31st,
        // 4 days.
        final Bus252DayCount saoPaulo = DayCounts.BUS_252.withCalendar(Calendars.SAO_PAULO);
        assertThat(DayCounts.BUS_252.daysBetween(LocalDate.of(2024, 12, 23), LocalDate.of(2025, 1, 2)))
            .isEqualTo(6);
        assertThat(saoPaulo.daysBetween(LocalDate.of(2024, 12, 23), LocalDate.of(2025, 1, 2))).isEqualTo(4);
    }
}
