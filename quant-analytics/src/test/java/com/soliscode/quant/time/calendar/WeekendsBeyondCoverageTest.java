/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.western.WesternHolidays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// [WeekendsBeyondCoverage]: the calendar's own answers in the years it covers, and its weekends alone outside them
/// (F-002 design section 11).
@DisplayName("A calendar that goes on with its weekends alone")
class WeekendsBeyondCoverageTest {

    /// Christmas Day in the last covered year, a Friday.
    private static final LocalDate COVERED = LocalDate.of(2099, 12, 25);

    /// Christmas Day in 2102, a Monday, which the calendar does not cover.
    private static final LocalDate BEYOND = LocalDate.of(2102, 12, 25);

    /// Christmas Day in 1995, a Monday, before the years covered.
    private static final LocalDate BEFORE = LocalDate.of(1995, 12, 25);

    private static final Set<LocalDate> WORKING = Set.of(LocalDate.of(2026, 11, 7));

    /// A calendar of Christmas Day, covering 2000 to 2099, with one working weekend day.
    private static final Calendar CHRISTMAS = new AbstractCalendar("Christmas", new YearRange(2000, 2099)) {

        @Override
        public List<Holiday> getHolidays() {
            return List.of(WesternHolidays.CHRISTMAS_DAY);
        }

        @Override
        public Set<LocalDate> getWorkingWeekendDays() {
            return WORKING;
        }
    };

    private static final WeekendsBeyondCoverage WRAPPED = new WeekendsBeyondCoverage(CHRISTMAS);

    @Test
    @DisplayName("in the years covered it answers as the calendar does")
    void covered() {
        assertThat(WRAPPED.isHoliday(COVERED)).isTrue();
        assertThat(WRAPPED.isBusinessDay(COVERED)).isFalse();
        assertThat(WRAPPED.isExtrapolated(COVERED)).isFalse();
        for (LocalDate date = LocalDate.of(2026, 1, 1); date.getYear() == 2026; date = date.plusDays(1)) {
            assertThat(WRAPPED.isBusinessDay(date)).as(date.toString()).isEqualTo(CHRISTMAS.isBusinessDay(date));
        }
    }

    @Test
    @DisplayName("outside them a weekday is a business day and a weekend day is not, where the calendar refuses")
    void beyond() {
        for (final LocalDate weekday : List.of(BEYOND, BEFORE)) {
            assertThatThrownBy(() -> CHRISTMAS.isHoliday(weekday)).isInstanceOf(YearNotCoveredException.class);
            assertThat(WRAPPED.isExtrapolated(weekday)).isTrue();
            assertThat(WRAPPED.isHoliday(weekday)).isFalse();
            assertThat(WRAPPED.isBusinessDay(weekday)).isTrue();
            assertThat(WRAPPED.isBusinessDay(weekday.minusDays(1))).isFalse();
        }
        // Saturday 23 December 2102: the next business day is Monday the 25th, by weekends alone.
        assertThat(WRAPPED.nextBusinessDate(LocalDate.of(2102, 12, 23))).isEqualTo(BEYOND);
    }

    @Test
    @DisplayName("it covers every year, and keeps the calendar's holidays, weekend and working weekend days")
    void properties() {
        assertThat(WRAPPED.getCoveredYears()).isEqualTo(YearRange.ALL);
        assertThat(WRAPPED.getHolidays()).isEqualTo(CHRISTMAS.getHolidays());
        assertThat(WRAPPED.getWeekendDays()).isEqualTo(CHRISTMAS.getWeekendDays());
        assertThat(WRAPPED.getWorkingWeekendDays()).isEqualTo(WORKING);
        assertThat(WRAPPED.getName()).startsWith("Christmas (weekends beyond ").contains("2099");
        assertThat(WRAPPED).isEqualTo(new WeekendsBeyondCoverage(CHRISTMAS));
    }

    @Test
    @DisplayName("a null calendar is refused by name")
    void refusesNull() {
        assertThatNullPointerException().isThrownBy(() -> new WeekendsBeyondCoverage(null)).withMessage("calendar");
    }

    @Test
    @DisplayName("wrapping it again changes nothing")
    void wrappedTwice() {
        final WeekendsBeyondCoverage twice = new WeekendsBeyondCoverage(WRAPPED);

        assertThat(twice).isEqualTo(WRAPPED).hasSameHashCodeAs(WRAPPED);
        assertThat(twice.getName()).isEqualTo(WRAPPED.getName());
        assertThat(twice.isExtrapolated(BEYOND)).isTrue();
        assertThat(twice.isExtrapolated(COVERED)).isFalse();
    }
}
