/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.europe;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.Bus252DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;

/// The European calendars' constants in `Calendars`, and their use with `Calendars.join`, `JointCalendar` and
/// `Bus252DayCount` (F-008 R-02, R-03).
@DisplayName("Tests for the European calendars in Calendars")
class EuropeanCalendarsTest {

    /// A year fraction is a whole number of days over 252, exact to a few units in the last place.
    private static final double TOLERANCE = 1e-15;

    static Stream<Arguments> constants() {
        return Stream.of(
            Arguments.of(Calendars.TARGET, new TargetCalendar(), "TARGET"),
            Arguments.of(Calendars.LONDON, new LondonCalendar(), "London"),
            Arguments.of(Calendars.FRANKFURT, new FrankfurtCalendar(), "Frankfurt"),
            Arguments.of(Calendars.PARIS, new ParisCalendar(), "Paris"),
            Arguments.of(Calendars.MILAN, new MilanCalendar(), "Milan"),
            Arguments.of(Calendars.ZURICH, new ZurichCalendar(), "Zurich"),
            Arguments.of(Calendars.STOCKHOLM, new StockholmCalendar(), "Stockholm"),
            Arguments.of(Calendars.OSLO, new OsloCalendar(), "Oslo"),
            Arguments.of(Calendars.COPENHAGEN, new CopenhagenCalendar(), "Copenhagen"),
            Arguments.of(Calendars.HELSINKI, new HelsinkiCalendar(), "Helsinki"),
            Arguments.of(Calendars.VIENNA, new ViennaCalendar(), "Vienna"),
            Arguments.of(Calendars.ATHENS, new AthensCalendar(), "Athens"),
            Arguments.of(Calendars.WARSAW, new WarsawCalendar(), "Warsaw"),
            Arguments.of(Calendars.PRAGUE, new PragueCalendar(), "Prague"),
            Arguments.of(Calendars.BUDAPEST, new BudapestCalendar(), "Budapest"),
            Arguments.of(Calendars.BUCHAREST, new BucharestCalendar(), "Bucharest"),
            Arguments.of(Calendars.ISTANBUL, new IstanbulCalendar(), "Istanbul"));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("constants")
    @DisplayName("each constant is its calendar, with its name")
    void constantIsTheCalendar(final Calendar constant, final Calendar calendar, final String name) {
        assertThat(constant).isEqualTo(calendar).hasSameHashCodeAs(calendar);
        assertThat(constant.getName()).isEqualTo(name);
    }

    @Test
    @DisplayName("LONDON_STOCK_EXCHANGE is the London calendar")
    void londonStockExchangeIsLondon() {
        assertThat(Calendars.LONDON_STOCK_EXCHANGE).isSameAs(Calendars.LONDON);
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("constants")
    @DisplayName("each joins with TARGET, covering the years both cover")
    void joinsWithTarget(final Calendar constant, final Calendar calendar, final String name) {
        final Calendar joint = Calendars.join(constant, Calendars.TARGET);
        assertThat(joint.getCoveredYears())
            .isEqualTo(constant.getCoveredYears().intersection(Calendars.TARGET.getCoveredYears()));
        // Good Friday 2026, 3 April, is a TARGET closing day, so it is a holiday of every joint calendar.
        assertThat(joint.isBusinessDay(LocalDate.of(2026, 4, 3))).isFalse();
    }

    @Test
    @DisplayName("a joint calendar has each calendar's holidays")
    void jointHolidays() {
        final Calendar londonTarget = Calendars.join(Calendars.LONDON, Calendars.TARGET);
        // 1 May 2026 is a TARGET closing day, and Monday 4 May London's early May bank holiday (gov.uk).
        assertThat(londonTarget.isBusinessDay(LocalDate.of(2026, 5, 1))).isFalse();
        assertThat(londonTarget.isBusinessDay(LocalDate.of(2026, 5, 4))).isFalse();
        assertThat(londonTarget.isBusinessDay(LocalDate.of(2026, 5, 5))).isTrue();
        assertThat(londonTarget.getCoveredYears()).isEqualTo(new YearRange(1999, 2199));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> londonTarget.isHoliday(LocalDate.of(1998, 12, 28)));
    }

    @Test
    @DisplayName("Business/252 counts each calendar's business days")
    void bus252() {
        final Bus252DayCount london = new Bus252DayCount(Calendars.LONDON);
        // From Friday 24 December 2021 to Friday 31 December 2021: the 24th, 29th and 30th are business days, the
        // 27th and 28th bank holidays (gov.uk), so 3 days.
        assertThat(london.daysBetween(LocalDate.of(2021, 12, 24), LocalDate.of(2021, 12, 31))).isEqualTo(3);
        assertThat(london.yearFraction(LocalDate.of(2021, 12, 24), LocalDate.of(2021, 12, 31)))
            .isCloseTo(3 / 252.0, within(TOLERANCE));
        // Thursday 18 and Monday 22 June 2026 are business days, Friday 19 June Midsummer Eve (Finance Sweden).
        assertThat(DayCounts.BUS_252.withCalendar(Calendars.STOCKHOLM)
            .daysBetween(LocalDate.of(2026, 6, 18), LocalDate.of(2026, 6, 23))).isEqualTo(2);
    }
}
