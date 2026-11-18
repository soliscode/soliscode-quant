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
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/// Checks a calendar against the holidays its source publishes (F-008 design section 7).
public final class CalendarTestSupport {

    private CalendarTestSupport() {
    }

    /// Asserts that a calendar's holidays on the weekdays of a year are exactly the given dates, so that a holiday
    /// the calendar adds or misses fails.
    ///
    /// @param calendar the calendar
    /// @param year the year
    /// @param isoDates the weekday holidays its source publishes for the year, in ISO form
    public static void assertWeekdayHolidays(final Calendar calendar, final int year, final String... isoDates) {
        final List<LocalDate> expected = new ArrayList<>();
        for (final String isoDate : isoDates) {
            final LocalDate date = LocalDate.parse(isoDate);
            assertThat(date.getYear()).as("%s is in %d", date, year).isEqualTo(year);
            assertThat(isWeekend(date)).as("%s is a weekday", date).isFalse();
            expected.add(date);
        }
        final List<LocalDate> actual = new ArrayList<>();
        for (LocalDate date = LocalDate.of(year, 1, 1); date.getYear() == year; date = date.plusDays(1)) {
            if (!isWeekend(date) && calendar.isHoliday(date)) {
                actual.add(date);
            }
        }
        assertThat(actual).as("the weekday holidays of %s in %d", calendar.getName(), year)
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    /// Asserts that a calendar covers the given years, and that a date at each end outside them throws
    /// [YearNotCoveredException] naming the calendar and the year.
    ///
    /// @param calendar the calendar
    /// @param years the years it covers
    public static void assertCoveredYears(final Calendar calendar, final YearRange years) {
        assertThat(calendar.getCoveredYears()).isEqualTo(years);
        final LocalDate before = LocalDate.of(years.first(), 1, 1).minusDays(1);
        final LocalDate after = LocalDate.of(years.last(), 12, 31).plusDays(1);
        for (final LocalDate date : List.of(before, after)) {
            assertThatExceptionOfType(YearNotCoveredException.class).isThrownBy(() -> calendar.isHoliday(date))
                .satisfies(e -> {
                    assertThat(e.getCalendarName()).isEqualTo(calendar.getName());
                    assertThat(e.getYear()).isEqualTo(date.getYear());
                    assertThat(e.getCoveredYears()).isEqualTo(years);
                });
        }
        calendar.isHoliday(LocalDate.of(years.first(), 1, 1));
        calendar.isHoliday(LocalDate.of(years.last(), 12, 31));
    }

    private static boolean isWeekend(final LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
    }
}
