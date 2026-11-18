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
import java.time.Month;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.us.FederalReserveCalendar;
import com.soliscode.quant.time.calendar.us.SifmaUSCalendar;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/// The years a calendar covers, and what a date outside them gives (F-008 R-06, R-07, R-09; design section 2).
@DisplayName("Tests for the years a calendar covers")
class CalendarCoverageTest {

    private static final YearRange EASTER_TABLE = new YearRange(1901, 2199);

    @Test
    @DisplayName("SIFMA US covers the Easter table's years, and the other existing calendars every year")
    void existingCalendars() {
        assertThat(Calendars.SIFMA_US.getCoveredYears()).isEqualTo(EASTER_TABLE);
        assertThat(Calendars.US_FEDERAL_RESERVE.getCoveredYears()).isEqualTo(YearRange.ALL);
        assertThat(Calendars.WEEKENDS_ONLY.getCoveredYears()).isEqualTo(YearRange.ALL);
        assertThat(Calendars.NONE.getCoveredYears()).isEqualTo(YearRange.ALL);
    }

    @Test
    @DisplayName("a date outside the years throws, naming the calendar, the year and the years covered")
    void outsideThrows() {
        final Calendar sifma = Calendars.SIFMA_US;
        for (final LocalDate date : List.of(LocalDate.of(1900, 12, 31), LocalDate.of(2200, 1, 1))) {
            assertThatExceptionOfType(YearNotCoveredException.class).isThrownBy(() -> sifma.isHoliday(date))
                .withMessage("SIFMA U.S. Holiday Calendar covers 1901 to 2199, not " + date.getYear())
                .satisfies(e -> {
                    assertThat(e.getCalendarName()).isEqualTo("SIFMA U.S. Holiday Calendar");
                    assertThat(e.getYear()).isEqualTo(date.getYear());
                    assertThat(e.getCoveredYears()).isEqualTo(EASTER_TABLE);
                });
        }
        // A weekend day outside the years throws too: the calendar does not know that year (Saturday 2200-01-04).
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.isHoliday(LocalDate.of(2200, 1, 4)));
        // Good Friday is a SIFMA holiday at each end of the years: 1901-04-05 and 2199-04-12 (Easter Sundays 7 April
        // 1901 and 14 April 2199, by the Gregorian computus of J. Meeus, Astronomical Algorithms, 2nd ed., ch. 8).
        assertThat(sifma.isHoliday(LocalDate.of(1901, 4, 5))).isTrue();
        assertThat(sifma.isHoliday(LocalDate.of(2199, 4, 12))).isTrue();
    }

    @Test
    @DisplayName("every business-day method throws for the dates it looks at outside the years")
    void businessDayMethodsThrow() {
        final Calendar sifma = Calendars.SIFMA_US;
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.isBusinessDay(LocalDate.of(2200, 1, 2)));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.isBusinessDay(LocalDate.of(1900, 12, 31)));
        // Tuesday 1901-01-01 is New Year's Day and the first covered day, so the business day before it is outside.
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.previousBusinessDate(LocalDate.of(1901, 1, 2)));
        // Tuesday 2199-12-31 is the last covered day, so the business day after it is outside.
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.nextBusinessDate(LocalDate.of(2199, 12, 31)));
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.plusBusinessDays(LocalDate.of(2199, 12, 30), 3));
        // Thursday 1901-01-03 back three: 2 January, 1 January (New Year's Day), then 31 December 1900, outside.
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> sifma.minusBusinessDays(LocalDate.of(1901, 1, 3), 2));
        // Saturday 2199-12-28 plus one business day is Monday 2199-12-30, inside.
        assertThat(sifma.plusBusinessDays(LocalDate.of(2199, 12, 28), 1)).isEqualTo(LocalDate.of(2199, 12, 30));
        // The Federal Reserve covers every year.
        assertThat(Calendars.US_FEDERAL_RESERVE.isHoliday(LocalDate.of(LocalDate.MIN.getYear(), 1, 3))).isFalse();
    }

    @Test
    @DisplayName("a joint calendar covers the years all of its calendars cover, and names itself outside them")
    void jointCalendar() {
        final Calendar joint = Calendars.join(Calendars.SIFMA_US, Calendars.US_FEDERAL_RESERVE);
        assertThat(joint.getCoveredYears()).isEqualTo(EASTER_TABLE);
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> joint.isHoliday(LocalDate.of(2200, 1, 3)))
            .withMessage(joint.getName() + " covers 1901 to 2199, not 2200")
            .satisfies(e -> {
                assertThat(e.getCalendarName()).isEqualTo(joint.getName());
                assertThat(e.getYear()).isEqualTo(2200);
                assertThat(e.getCoveredYears()).isEqualTo(EASTER_TABLE);
            });
        final Calendar early = new Limited("early", new YearRange(1950, 1990));
        assertThat(Calendars.join(early, Calendars.SIFMA_US).getCoveredYears()).isEqualTo(new YearRange(1950, 1990));
        final Calendar late = new AbstractCalendar("late", new YearRange(2300, 2400)) {
            @Override
            public List<Holiday> getHolidays() {
                return List.of(WesternHolidays.LABOUR_DAY);
            }
        };
        assertThat(late.getCoveredYears()).isEqualTo(new YearRange(2300, 2400));
        assertThatIllegalArgumentException().isThrownBy(() -> Calendars.join(Calendars.SIFMA_US, late))
            .withMessageContaining("no year in common");
    }

    @Test
    @DisplayName("a calendar covers the years its sources give that all of its holidays cover")
    void ownYears() {
        assertThat(new Limited("limited", new YearRange(1999, 2300)).getCoveredYears())
            .isEqualTo(new YearRange(1999, 2199));
        assertThat(new Limited("limited", new YearRange(1999, 2300)).isHoliday(LocalDate.of(1999, 4, 2))).isTrue();
        assertThatExceptionOfType(YearNotCoveredException.class)
            .isThrownBy(() -> new Limited("limited", new YearRange(1999, 2300)).isHoliday(LocalDate.of(1998, 6, 1)))
            .withMessage("limited covers 1999 to 2199, not 1998");
    }

    @Test
    @DisplayName("a calendar whose holidays share no year fails when its years are asked for")
    void noYearInCommon() {
        final Calendar broken = new AbstractCalendar("broken", new YearRange(2300, 2400)) {
            @Override
            public List<Holiday> getHolidays() {
                return List.of(WesternHolidays.GOOD_FRIDAY);
            }
        };
        assertThatIllegalStateException().isThrownBy(broken::getCoveredYears).withMessageContaining("broken");
        assertThatIllegalStateException().isThrownBy(() -> broken.isHoliday(LocalDate.of(2300, 1, 2)));
    }

    @Test
    @DisplayName("calendars with the same holidays but other years are not equal")
    void equalityComparesYears() {
        final Limited a = new Limited("a", new YearRange(1999, 2199));
        final Limited b = new Limited("b", new YearRange(1999, 2199));
        final Limited c = new Limited("c", new YearRange(2000, 2199));
        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b).isNotEqualTo(c);
        assertThat(new SifmaUSCalendar()).isEqualTo(Calendars.SIFMA_US);
        assertThat(new FederalReserveCalendar()).isEqualTo(Calendars.US_FEDERAL_RESERVE);
    }

    /// A calendar of Labour Day and Good Friday, from the years given.
    private static final class Limited extends AbstractCalendar {

        Limited(final String name, final YearRange years) {
            super(name, years);
        }

        @Override
        public List<Holiday> getHolidays() {
            return List.of(Holidays.fixed("Labour Day", Month.MAY, 1), WesternHolidays.GOOD_FRIDAY);
        }
    }
}
