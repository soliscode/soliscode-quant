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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.calendar.YearRange;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.within;

/// Business/252: business days from the start date, included, to the end date, excluded, over 252 (ANBIMA). The
/// expected figures are hand counts of the business days, shown in each test.
@DisplayName("Test for Bus252DayCount")
class Bus252DayCountTest {

    private static final double TOLERANCE = 1e-15;

    private static final Bus252DayCount WEEKDAYS = DayCounts.BUS_252.withCalendar(Calendars.WEEKENDS_ONLY);

    @Test
    @DisplayName("counts weekdays on a calendar of weekends only")
    void weekendsOnly() {
        // Monday 2024-01-01 to Monday 2024-01-15: two full weeks, 10 weekdays.
        assertThat(WEEKDAYS.daysBetween(date(2024, 1, 1), date(2024, 1, 15))).isEqualTo(10);
        assertThat(WEEKDAYS.yearFraction(date(2024, 1, 1), date(2024, 1, 15)))
            .isCloseTo(10 / 252.0, within(TOLERANCE));
        // Saturday to Monday: no business day; Friday to Saturday: one (the Friday, included).
        assertThat(WEEKDAYS.daysBetween(date(2024, 1, 6), date(2024, 1, 8))).isZero();
        assertThat(WEEKDAYS.daysBetween(date(2024, 1, 5), date(2024, 1, 6))).isEqualTo(1);
        assertThat(WEEKDAYS.daysBetween(date(2024, 1, 15), date(2024, 1, 1))).isEqualTo(-10);
    }

    /// ANBIMA, *Feriados nacionais* 2024: 1 January is a national holiday, so the 10 weekdays from Monday 2024-01-01
    /// to Monday 2024-01-15 hold 9 Brazilian business days.
    @Test
    @DisplayName("BUS_252 counts the business days of the Brazil national calendar")
    void brazil() {
        assertThat(DayCounts.BUS_252.daysBetween(date(2024, 1, 1), date(2024, 1, 15))).isEqualTo(9);
        assertThat(DayCounts.BUS_252.yearFraction(date(2024, 1, 1), date(2024, 1, 15)))
            .isCloseTo(9 / 252.0, within(TOLERANCE));
        assertThat(DayCounts.BUS_252.daysBetween(date(2024, 1, 15), date(2024, 1, 1))).isEqualTo(-9);
    }

    @Test
    @DisplayName("leaves out the calendar's holidays")
    void withHolidays() {
        final Bus252DayCount sifma = DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US);
        // 2024-01-01 is New Year's Day and 2024-01-15 Martin Luther King Jr. Day (SIFMA 2024 schedule):
        // the 10 weekdays from 2024-01-01 to 2024-01-15 less New Year's Day = 9; MLK Day is the end date, excluded.
        assertThat(sifma.daysBetween(date(2024, 1, 1), date(2024, 1, 15))).isEqualTo(9);
        assertThat(sifma.daysBetween(date(2024, 1, 1), date(2024, 1, 16))).isEqualTo(9);
        assertThat(sifma.yearFraction(date(2024, 1, 1), date(2024, 1, 16), date(2024, 1, 1), date(2024, 7, 1)))
            .isCloseTo(9 / 252.0, within(TOLERANCE));
    }

    @Test
    void addYearFractionCountsBusinessDays() {
        // 10 business days after Monday 2024-01-01 on weekends only is Monday 2024-01-15; over the Brazil calendar,
        // with 1 January a national holiday (ANBIMA), the ten run from the 2nd to the 15th, so Tuesday 2024-01-16.
        assertThat(WEEKDAYS.addYearFraction(date(2024, 1, 1), 10 / 252.0)).isEqualTo(date(2024, 1, 15));
        assertThat(DayCounts.BUS_252.addYearFraction(date(2024, 1, 1), 10 / 252.0)).isEqualTo(date(2024, 1, 16));
    }

    @Test
    void equalityFollowsTheCalendar() {
        assertThat(DayCounts.BUS_252).isEqualTo(new Bus252DayCount(Calendars.BRAZIL))
            .hasSameHashCodeAs(new Bus252DayCount(Calendars.BRAZIL))
            .isNotEqualTo(WEEKDAYS)
            .isNotEqualTo(DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US));
        assertThat(DayCounts.BUS_252.getCalendar()).isEqualTo(Calendars.BRAZIL);
        assertThat(DayCounts.BUS_252.name()).isEqualTo("Bus/252");
    }

    @Test
    @DisplayName("addYearFraction answers inside the calendar's years though its search would look past them")
    void searchWithinTheYears() {
        // SIFMA US covers 1901 to 2199. 3.9 years of 252 business days from 2196 ends in 2199, and the search's
        // doubling bracket would have reached past 2199 (2,048 days from the start).
        final Bus252DayCount sifma = DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US);
        final LocalDate start = date(2196, 1, 2);
        final LocalDate result = sifma.addYearFraction(start, 3.9);
        assertThat(result.getYear()).isEqualTo(2199);
        assertThat(sifma.yearFraction(start, result)).isCloseTo(3.9, within(0.5 / 252));
    }

    @Test
    @DisplayName("addYearFraction throws YearNotCoveredException when its answer lies outside the calendar's years")
    void searchPastTheYears() {
        final Bus252DayCount sifma = DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US);
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.addYearFraction(date(2196, 1, 2), 10.0))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2200));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.addYearFraction(date(1903, 1, 5), -5.0))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(1900));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.yearFraction(date(2199, 12, 1), date(2200, 1, 10)));
    }

    /// An answer outside the calendar's years throws, though a search from a start date outside them need not ask the
    /// calendar about any date: Brazil covers 2001 to 2199 (Codex's review of #66). An answer inside them, from the
    /// first day after them, is answered: back one business day from 1 January 2200 is Tuesday 31 December 2199.
    @Test
    @DisplayName("addYearFraction throws YearNotCoveredException from a start date outside the calendar's years")
    void searchFromOutsideTheYears() {
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(date(2000, 12, 31), -0.001))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2000));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(date(2200, 1, 1), 0.001))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2200));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(date(2200, 1, 5), 0.001));
        // Backward from 1 January 2200 by less than half a day the nearest date is the start itself, outside the years;
        // backward from 1 January 2000 the error names the answer's year, 2000; and a zero fraction answers the start.
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(date(2200, 1, 1), -0.001))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2200));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(date(2000, 1, 1), -0.001))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2000));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(date(2000, 12, 31), 0.0));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> DayCounts.BUS_252.addYearFraction(LocalDate.MAX, 0.0))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(LocalDate.MAX.getYear()));
        assertThat(DayCounts.BUS_252.addYearFraction(date(2200, 1, 1), -1 / 252.0)).isEqualTo(date(2199, 12, 31));
        assertThat(DayCounts.BUS_252.addYearFraction(date(2026, 5, 4), 0.0)).isEqualTo(date(2026, 5, 4));
    }

    @Test
    @DisplayName("addYearFraction answers the first covered day when it is the nearest date")
    void searchToTheFirstYear() {
        // From Wednesday 1901-01-02 back 0.001 years: the date itself is 0.001 away, and the day before, Tuesday
        // 1 January (New Year's Day, not a business day) or any earlier date, at least 1/252 - 0.001 away.
        final Bus252DayCount sifma = DayCounts.BUS_252.withCalendar(Calendars.SIFMA_US);
        assertThat(sifma.addYearFraction(date(1901, 1, 2), -0.001)).isEqualTo(date(1901, 1, 2));
        assertThat(sifma.addYearFraction(date(1901, 1, 1), -1e-6)).isEqualTo(date(1901, 1, 1));
    }

    /// A calendar from 2024 closed from 1 to 30 January 2024 (Codex's review of #62): back from Wednesday 31 January,
    /// every date to 1 January measures 0, so a fraction of less than half a business day is nearest to 0, which the
    /// start itself is, the fewest days; a half-day or more reaches past the calendar's years. Forward, a calendar
    /// closed from 3 to 31 December 2199 measures 1/252 from Monday 2 December to each date of 3 to 31 December: a
    /// fraction of 1.3/252 is nearest to 1/252, and Business/252 moves forward to the next business day, which is in
    /// 2200, outside the years; a fraction of 0.2/252 is nearest to 0, the start itself.
    @Test
    @DisplayName("addYearFraction answers the first date of a run of holidays at the edge of the calendar's years")
    void searchOverHolidaysAtTheEdge() {
        final Bus252DayCount closedJanuary = DayCounts.BUS_252.withCalendar(closed(new YearRange(2024, 2199),
            date(2024, 1, 1), date(2024, 1, 30)));
        assertThat(closedJanuary.addYearFraction(date(2024, 1, 31), -0.1 / 252)).isEqualTo(date(2024, 1, 31));
        assertThat(closedJanuary.addYearFraction(date(2024, 1, 31), -0.4 / 252)).isEqualTo(date(2024, 1, 31));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> closedJanuary.addYearFraction(date(2024, 1, 31), -0.6 / 252))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2023));
        final Bus252DayCount closedDecember = DayCounts.BUS_252.withCalendar(closed(new YearRange(2024, 2199),
            date(2199, 12, 3), date(2199, 12, 31)));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> closedDecember.addYearFraction(date(2199, 12, 2), 1.3 / 252))
            .satisfies(e -> assertThat(e.getYear()).isEqualTo(2200));
        assertThat(closedDecember.addYearFraction(date(2199, 12, 2), 0.2 / 252)).isEqualTo(date(2199, 12, 2));
    }

    /// A calendar of the given years, closed on weekends and every day from `first` to `last`.
    private static Calendar closed(final YearRange years, final LocalDate first, final LocalDate last) {
        final Holiday closure = Holidays.oneOff("Closed",
            first.datesUntil(last.plusDays(1)).map(LocalDate::toString).toArray(String[]::new));
        return new AbstractCalendar("Closed", years) {
            @Override
            public List<Holiday> getHolidays() {
                return List.of(closure);
            }
        };
    }

    @Test
    @DisplayName("on a calendar of every year, addYearFraction stops at the end of LocalDate's range")
    void searchToLocalDateMax() {
        assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(() -> WEEKDAYS.addYearFraction(LocalDate.MAX.minusDays(30), 1.0))
            .isExactlyInstanceOf(IllegalArgumentException.class)
            .withMessageContaining("range of LocalDate");
    }
}
