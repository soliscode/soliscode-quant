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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.western.WesternHolidays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/// The working weekend days of [AbstractCalendar] and [JointCalendar] (F-008 design section 5.4).
@DisplayName("Tests for working weekend days")
class WorkingWeekendDaysTest {

    /// Saturday 7 November 2026, a Sunday 1 November, and a weekday, Monday 2 November.
    private static final LocalDate SATURDAY = LocalDate.of(2026, 11, 7);

    private static final LocalDate SUNDAY = LocalDate.of(2026, 11, 1);

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 2);

    /// A calendar of Christmas Day, covering 2000 to 2099, with the given working weekend days.
    private static final class Working extends AbstractCalendar {

        private final Set<LocalDate> working;

        Working(final Set<LocalDate> workingArg) {
            super("Working", new YearRange(2000, 2099));
            this.working = Set.copyOf(workingArg);
        }

        @Override
        public List<Holiday> getHolidays() {
            return List.of(WesternHolidays.CHRISTMAS_DAY);
        }

        @Override
        public Set<LocalDate> getWorkingWeekendDays() {
            return working;
        }
    }

    @Test
    @DisplayName("a working weekend day is a business day, and still a weekend day")
    void businessDay() {
        final Calendar calendar = new Working(Set.of(SATURDAY));
        assertThat(calendar.isBusinessDay(SATURDAY)).isTrue();
        assertThat(calendar.isWeekendDay(SATURDAY)).isTrue();
        assertThat(calendar.isBusinessDay(SUNDAY)).isFalse();
        assertThat(calendar.nextBusinessDate(LocalDate.of(2026, 11, 6))).isEqualTo(SATURDAY);
    }

    @Test
    @DisplayName("a holiday on a working weekend day still closes it")
    void holidayCloses() {
        // Christmas Day 2027 is a Saturday.
        final LocalDate christmas = LocalDate.of(2027, 12, 25);
        assertThat(new Working(Set.of(christmas)).isBusinessDay(christmas)).isFalse();
    }

    @Test
    @DisplayName("equality compares the working weekend days")
    void equality() {
        assertThat(new Working(Set.of(SATURDAY))).isEqualTo(new Working(Set.of(SATURDAY)))
            .hasSameHashCodeAs(new Working(Set.of(SATURDAY)))
            .isNotEqualTo(new Working(Set.of(SUNDAY)))
            .isNotEqualTo(new Working(Set.of()));
    }

    @Test
    @DisplayName("a working weekend day not on a weekend day, or outside the years, is refused")
    void refused() {
        assertThatIllegalStateException().isThrownBy(() -> new Working(Set.of(MONDAY)).isHoliday(SATURDAY))
            .withMessageContaining("2026-11-02");
        final LocalDate outside = LocalDate.of(2100, 1, 2);
        assertThatIllegalStateException().isThrownBy(() -> new Working(Set.of(outside)).isHoliday(SATURDAY))
            .withMessageContaining("2100-01-02");
    }

    /// A calendar of no holidays and no weekend days, covering 2020 to 2030.
    private static final class OpenEveryDay extends AbstractCalendar {

        OpenEveryDay() {
            super("Open", new YearRange(2020, 2030));
        }

        @Override
        public List<Holiday> getHolidays() {
            return List.of();
        }

        @Override
        public List<DayOfWeek> getWeekendDays() {
            return List.of();
        }
    }

    @Test
    @DisplayName("a joint calendar keeps only the working weekend days in the years it covers")
    void jointYears() {
        // Saturday 6 January 2001 is outside the years the second calendar covers, and is not asked of it.
        final Calendar joint = Calendars.join(new Working(Set.of(SATURDAY, LocalDate.of(2001, 1, 6))),
            new OpenEveryDay());
        assertThat(joint.getCoveredYears()).isEqualTo(new YearRange(2020, 2030));
        assertThat(joint.getWorkingWeekendDays()).containsExactly(SATURDAY);
        assertThat(joint.isBusinessDay(SATURDAY)).isTrue();
    }

    @Test
    @DisplayName("a joint calendar keeps a working weekend day only where each calendar is open")
    void joint() {
        final Calendar working = new Working(Set.of(SATURDAY, SUNDAY));
        assertThat(Calendars.join(working, Calendars.NONE).getWorkingWeekendDays())
            .containsExactlyInAnyOrder(SATURDAY, SUNDAY);
        assertThat(Calendars.join(working, Calendars.WEEKENDS_ONLY).getWorkingWeekendDays()).isEmpty();
        assertThat(Calendars.join(working, new Working(Set.of(SUNDAY))).getWorkingWeekendDays())
            .containsExactly(SUNDAY);
        assertThat(Calendars.join(working, new Working(Set.of(SUNDAY))).isBusinessDay(SATURDAY)).isFalse();
    }

    @Test
    @DisplayName("a caller's own calendar has none")
    void defaultNone() {
        assertThat(Calendars.SIFMA_US.getWorkingWeekendDays()).isEmpty();
        assertThat(Calendars.WEEKENDS_ONLY.getWorkingWeekendDays()).isEmpty();
    }
}
