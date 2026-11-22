/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

@DisplayName("Tests for JointCalendar")
class JointCalendarTest extends AbstractCalendarTest {

    JointCalendarTest() {
        super(Calendars.join(Calendars.SIFMA_US, Calendars.US_FEDERAL_RESERVE));
    }

    @Test
    @DisplayName("a date is a holiday if either calendar has it")
    void union() {
        // Good Friday 2024 is a SIFMA holiday, not a Federal Reserve one (each calendar's own test cites it).
        assertThat(Calendars.SIFMA_US.isHoliday(LocalDate.of(2024, 3, 29))).isTrue();
        assertThat(Calendars.US_FEDERAL_RESERVE.isHoliday(LocalDate.of(2024, 3, 29))).isFalse();
        assertThat(getCalendar().isHoliday(LocalDate.of(2024, 3, 29))).isTrue();
        // Friday 2026-07-03, before a Saturday Independence Day: SIFMA closes, the Reserve Banks open.
        assertThat(getCalendar().isHoliday(LocalDate.of(2026, 7, 3))).isTrue();
        assertThat(getCalendar().isBusinessDay(LocalDate.of(2026, 7, 2))).isTrue();
    }

    @Test
    void namesAndFlattening() {
        assertThat(getCalendar().getName()).isEqualTo(Calendars.SIFMA_US.getName() + " + "
            + Calendars.US_FEDERAL_RESERVE.getName());
        final Calendar nested = Calendars.join(getCalendar(), Calendars.SIFMA_US, Calendars.WEEKENDS_ONLY);
        assertThat(((JointCalendar) nested).getCalendars())
            .containsExactly(Calendars.SIFMA_US, Calendars.US_FEDERAL_RESERVE, Calendars.WEEKENDS_ONLY);
    }

    @Test
    @DisplayName("is equal to any calendar with the same rules")
    void equalityByRules() {
        assertThat(Calendars.join(Calendars.SIFMA_US)).isEqualTo(Calendars.SIFMA_US)
            .hasSameHashCodeAs(Calendars.SIFMA_US);
        assertThat(Calendars.join(Calendars.WEEKENDS_ONLY, Calendars.WEEKENDS_ONLY)).isEqualTo(Calendars.WEEKENDS_ONLY);
        assertThat(getCalendar()).isEqualTo(Calendars.join(Calendars.US_FEDERAL_RESERVE, Calendars.SIFMA_US))
            .isNotEqualTo(Calendars.SIFMA_US);
        assertThat(Calendars.join(Calendars.NONE, Calendars.WEEKENDS_ONLY)).isEqualTo(Calendars.WEEKENDS_ONLY);
    }

    @Test
    void refusesNoCalendarsAndNull() {
        assertThatIllegalArgumentException().isThrownBy(Calendars::join).withMessageContaining("calendars");
        assertThatNullPointerException().isThrownBy(() -> Calendars.join(Calendars.SIFMA_US, null))
            .withMessageContaining("calendars");
        assertThatNullPointerException().isThrownBy(() -> Calendars.join((Calendar[]) null))
            .withMessageContaining("calendars");
    }

    @Test
    @DisplayName("the public constructor joins as join does, and refuses as join does")
    void constructor() {
        assertThat(new JointCalendar(List.of(Calendars.SIFMA_US, Calendars.US_FEDERAL_RESERVE)))
            .isEqualTo(getCalendar());
        assertThatIllegalArgumentException().isThrownBy(() -> new JointCalendar(List.of()))
            .withMessageContaining("calendars");
        assertThatNullPointerException().isThrownBy(() -> new JointCalendar(null))
            .withMessageContaining("calendars");
        assertThatNullPointerException().isThrownBy(() -> new JointCalendar(Arrays.asList(Calendars.SIFMA_US, null)))
            .withMessageContaining("calendars");
        final Calendar late = new AbstractCalendar("late", new YearRange(2300, 2400)) {
            @Override
            public List<Holiday> getHolidays() {
                return List.of();
            }
        };
        assertThatIllegalArgumentException().isThrownBy(() -> new JointCalendar(List.of(Calendars.SIFMA_US, late)))
            .withMessageContaining("no year in common");
    }
}
