/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.middleeast;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.WeekendsBeyondCoverage;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.Bus252DayCount;

import static org.assertj.core.api.Assertions.assertThat;

/// The constants in `Calendars` of the Middle East's calendars, and their use with `Calendars.join`,
/// `WeekendsBeyondCoverage` and `Bus252DayCount` (F-008 R-02, R-03).
@DisplayName("Tests for the Middle East's calendars in Calendars")
class MiddleEasternCalendarsTest {

    @Test
    @DisplayName("the constant is its calendar, with its name")
    void constantIsTheCalendar() {
        assertThat(Calendars.TEL_AVIV).isEqualTo(new TelAvivCalendar()).hasSameHashCodeAs(new TelAvivCalendar());
        assertThat(Calendars.TEL_AVIV.getName()).isEqualTo("Tel Aviv");
    }

    @Test
    @DisplayName("it joins with New York, and goes on with weekends past its years")
    void joinsAndGoesOn() {
        final Calendar joint = Calendars.join(Calendars.TEL_AVIV, Calendars.SIFMA_US);
        assertThat(joint.getCoveredYears()).isEqualTo(new YearRange(2014, 2028));
        // Purim, Tuesday 23 March 2027 (Zahav), is a business day in New York, and Good Friday, 26 March, in Tel Aviv.
        assertThat(joint.isBusinessDay(LocalDate.of(2027, 3, 23))).isFalse();
        assertThat(joint.isBusinessDay(LocalDate.of(2027, 3, 26))).isFalse();
        final WeekendsBeyondCoverage beyond = new WeekendsBeyondCoverage(Calendars.TEL_AVIV);
        assertThat(beyond.isBusinessDay(LocalDate.of(2027, 3, 23))).isFalse();
        // Friday 5 and Sunday 7 January 2029.
        assertThat(beyond.isBusinessDay(LocalDate.of(2029, 1, 5))).isTrue();
        assertThat(beyond.isBusinessDay(LocalDate.of(2029, 1, 7))).isFalse();
    }

    @Test
    @DisplayName("Business/252 counts its business days")
    void bus252() {
        // From Monday 22 to Monday 29 March 2027: the 22nd, 24th, 25th and 26th, the 23rd being Purim (Zahav).
        assertThat(new Bus252DayCount(Calendars.TEL_AVIV)
            .daysBetween(LocalDate.of(2027, 3, 22), LocalDate.of(2027, 3, 29))).isEqualTo(4);
    }
}
