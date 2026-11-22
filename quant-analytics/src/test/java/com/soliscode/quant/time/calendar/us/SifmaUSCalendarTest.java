/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.calendar.AbstractCalendarTest;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for SifmaUSCalendar")
public class SifmaUSCalendarTest extends AbstractCalendarTest {

    public SifmaUSCalendarTest() {
        super(new SifmaUSCalendar());
    }

    @Test
    public void testGetName() {
        final String actualName = getCalendar().getName();
        assertThat(actualName).isEqualTo(SifmaUSCalendar.NAME);
    }

    @Test
    @DisplayName("Contains the correct holidays")
    public void testGetHolidays() {
        List<Holiday> holidays = getCalendar().getHolidays();
        assertThat(holidays).containsExactly(
            USHolidays.NEW_YEARS_DAY,
            USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY,
            USHolidays.WASHINGTONS_BIRTHDAY,
            WesternHolidays.GOOD_FRIDAY,
            USHolidays.MEMORIAL_DAY,
            USHolidays.INDEPENDENCE_DAY,
            Holidays.startingIn(USHolidays.JUNETEENTH, 2022),
            USHolidays.LABOR_DAY,
            USHolidays.COLUMBUS_DAY,
            Holidays.observedSundayToMonday(USHolidays.VETERANS_DAY),
            USHolidays.THANKSGIVING_DAY,
            USHolidays.CHRISTMAS_DAY
        );
    }

    @Test
    @DisplayName("Contains the correct weekend days")
    public void testGetWeekendDays() {
        List<DayOfWeek> weekendDays = getCalendar().getWeekendDays();
        assertThat(weekendDays).containsExactly(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
    }

    @Test
    public void testHolidaysInIndexRange() {
        super.testHolidaysInIndexRange();
    }

    @Test
    public void testPlusBusinessDays() {
        super.testPlusBusinessDays();
    }

    @Test
    public void testMinusBusinessDays() {
        super.testMinusBusinessDays();
    }

    @ParameterizedTest(name = "Move forward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveForwardByUnit(final ChronoUnit unit, final int amount, final DateAdjustment adjuster,
            final LocalDate date) {
        super.testMoveForwardByUnit(unit, amount, adjuster, date);
    }

    @ParameterizedTest(name = "Move backward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveBackwardByUnit(final ChronoUnit unit, final int amount, final DateAdjustment adjuster,
            final LocalDate date) {
        super.testMoveBackwardByUnit(unit, amount, adjuster, date);
    }


    @ParameterizedTest(name = "Move forward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
     public void testMoveForwardByPeriod(final ChronoUnit unit, final int amount, final DateAdjustment adjuster,
            final LocalDate date) {
        super.testMoveForwardByPeriod(unit, amount, adjuster, date);
    }

    @ParameterizedTest(name = "Move forward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveForwardByPeriodAndAdjust(final ChronoUnit unit, final int amount, final DateAdjustment adjuster,
            final LocalDate date) {
        super.testMoveForwardByPeriodAndAdjust(unit, amount, adjuster, date);
    }

    @ParameterizedTest(name = "Move backward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveBackwardByPeriod(final ChronoUnit unit, final int amount, final DateAdjustment adjuster,
            final LocalDate date) {
        super.testMoveBackwardByPeriod(unit, amount, adjuster, date);
    }

    /// SIFMA's recommended full closes, as published: the 2024 schedule in SIFMA's *U.S. Holiday Archive* and the
    /// 2026 schedule in its *Holiday Schedule* (press release of 17 December 2025). Good Friday 2026, 3 April, is an
    /// early close only, which SIFMA says is not a good settlement day (press release of 20 March 2026).
    @ParameterizedTest(name = "{0} is not a business day")
    @CsvSource({
        "2024-01-01", "2024-01-15", "2024-02-19", "2024-03-29", "2024-05-27", "2024-06-19", "2024-07-04",
        "2024-09-02", "2024-10-14", "2024-11-11", "2024-11-28", "2024-12-25",
        "2026-01-01", "2026-01-19", "2026-02-16", "2026-04-03", "2026-05-25", "2026-06-19", "2026-07-03",
        "2026-09-07", "2026-10-12", "2026-11-11", "2026-11-26", "2026-12-25"})
    void publishedClosesAreHolidays(final LocalDate date) {
        assertThat(getCalendar().isBusinessDay(date)).isFalse();
    }

    /// SIFMA's dates for holidays on a weekend, and its other dated closes and non-closes, 1998 to 2027 (SIFMA's
    /// *U.S. Holiday Archive*, *Historical Holiday Recommendations 1996 - 2019* and 2026-2027 *Holiday Schedule*).
    @ParameterizedTest(name = "{0}: business day {1}")
    @CsvSource({
        // Good Friday: a full close, and an early close only (2015, 2021, 2023), never a settlement day
        "2027-03-26, false", "2015-04-03, false", "2021-04-02, false", "2023-04-07, false",
        // Juneteenth: no close in 2021 (a Saturday, before SIFMA's schedule had it), then from 2022
        "2021-06-18, true", "2022-06-20, false", "2023-06-19, false", "2025-06-19, false", "2027-06-18, false",
        // Independence Day on a Saturday closes the Friday before, on a Sunday the Monday after
        "1998-07-03, false", "2009-07-03, false", "2020-07-03, false", "2026-07-03, false",
        "1999-07-05, false", "2004-07-05, false", "2010-07-05, false", "2021-07-05, false", "2027-07-05, false",
        // Christmas on a Saturday and on a Sunday
        "1999-12-24, false", "2004-12-24, false", "2010-12-24, false", "2021-12-24, false", "2027-12-24, false",
        "2005-12-26, false", "2011-12-26, false", "2022-12-26, false",
        // New Year's Day on a Saturday closes no weekday; on a Sunday, the Monday after
        "2004-12-31, true", "2010-12-31, true", "2021-12-31, true", "2027-12-31, true",
        "2006-01-02, false", "2012-01-02, false", "2017-01-02, false", "2023-01-02, false",
        // Veterans Day on a Saturday closes no weekday, on a Sunday the Monday after; a full close on a weekday;
        // Columbus Day every year
        "2000-11-10, true", "2006-11-10, true", "2017-11-10, true", "2023-11-10, true",
        "2001-11-12, false", "2007-11-12, false", "2012-11-12, false", "2018-11-12, false",
        "2022-11-11, false", "2027-11-11, false",
        "2016-10-10, false", "2023-10-09, false", "2027-10-11, false"})
    void publishedWeekendRules(final LocalDate date, final boolean businessDay) {
        assertThat(getCalendar().isBusinessDay(date)).isEqualTo(businessDay);
    }

    @Test
    @DisplayName("is equal to a calendar with the same rules, whatever its name")
    void equalityByRules() {
        assertThat(getCalendar()).isEqualTo(new SifmaUSCalendar()).hasSameHashCodeAs(new SifmaUSCalendar())
            .isNotEqualTo(new FederalReserveCalendar());
    }
}
