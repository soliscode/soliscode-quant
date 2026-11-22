/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for NoHolidaysCalendar")
public class NoHolidaysCalendarTest {

    private static Calendar calendar = new NoHolidaysCalendar();

    @Test
    public void testGetHolidays() {
        assertThat(calendar.getHolidays()).isEmpty();
    }

    @Test
    public void testGetWeekendDays() {
        assertThat(calendar.getWeekendDays()).isEmpty();
    }

    @Test
    public void testIsWeekendDay() {

    }
}
