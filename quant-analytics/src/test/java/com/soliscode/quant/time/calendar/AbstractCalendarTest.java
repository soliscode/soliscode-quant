package com.soliscode.quant.time.calendar;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.TemporalUnitAmount;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;

import one.util.streamex.StreamEx;

import static org.assertj.core.api.Assertions.assertThat;

public abstract class AbstractCalendarTest {

    /** The first year the year-by-year tests check. */
    private static final int FIRST_YEAR = 1990;

    /** The year after the last the year-by-year tests check. */
    private static final int LAST_YEAR = 2080;

    /** Calendar instance used in tests. */
    private Calendar calendar;

    protected AbstractCalendarTest(final Calendar calendarArg) {
        this.calendar = calendarArg;
    }

    protected Calendar getCalendar() {
        return calendar;
    }

    @Test
    public void testEquals() {
        assertThat(calendar.equals(calendar)).isTrue();
        assertThat(calendar.equals("Not a Calendar")).isFalse();
    }

    @Test
    @DisplayName("Test isHoliday and isBusinessDay")
    public void testHolidaysInIndexRange() {
        for (int y = FIRST_YEAR; y < LAST_YEAR; y++) {
            final int year = y;
            Set<LocalDate> holidayDates = Stream.of(year - 1, year, year + 1)
                    .flatMap((yy) -> calendar.getHolidays().stream()
                        .filter((h) -> h.existsInYear(yy))
                        .map((h) -> h.observedDateForYear(yy)))
                    .filter((d) -> d.getYear() == year)
                    .collect(Collectors.toSet());

            LocalDate startOfYear = LocalDate.of(year, 1, 1);
            LocalDate endOfYear = LocalDate.of(year, 12, 31);
            for (LocalDate date = startOfYear; date.isBefore(endOfYear); date = date.plusDays(1)) {
                if (holidayDates.contains(date) || calendar.getWeekendDays().contains(date.getDayOfWeek())) {
                    assertThat(calendar.isHoliday(date)).isTrue();
                    assertThat(calendar.isBusinessDay(date)).isFalse();
                } else {
                    assertThat(calendar.isHoliday(date)).isFalse();
                    assertThat(calendar.isBusinessDay(date)).isTrue();
                }
            }
        }
    }

    @Test
    @DisplayName("Test adding business days")
    public void testPlusBusinessDays() {
        for (int year = FIRST_YEAR; year < LAST_YEAR; year++) {
            LocalDate startOfYear = LocalDate.of(year, 1, 1);
            LocalDate endOfYear = LocalDate.of(year, 12, 31);
            for (LocalDate date = startOfYear; date.isBefore(endOfYear); date = date.plusDays(1)) {
                LocalDate expected = date;
                assertThat(calendar.plusBusinessDays(date, 0)).isEqualTo(date);
                for (int i = 1; i <= 5; i++) {
                    LocalDate newDate = calendar.plusBusinessDays(date, i);
                    expected = expected.plusDays(1);
                    while (calendar.isHoliday(expected)) {
                        expected = expected.plusDays(1);
                    }
                    assertThat(newDate).isEqualTo(expected);
                }
            }
        }
    }

    @Test
    @DisplayName("Test subtracting business days")
    public void testMinusBusinessDays() {
        for (int year = FIRST_YEAR; year < LAST_YEAR; year++) {
            LocalDate startOfYear = LocalDate.of(year, 1, 1);
            LocalDate endOfYear = LocalDate.of(year, 12, 31);
            for (LocalDate date = startOfYear; date.isBefore(endOfYear); date = date.plusDays(1)) {
                LocalDate expected = date;
                assertThat(calendar.minusBusinessDays(date, 0)).isEqualTo(date);
                for (int i = 1; i <= 5; i++) {
                    LocalDate newDate = calendar.minusBusinessDays(date, i);
                    expected = expected.minusDays(1);
                    while (calendar.isHoliday(expected)) {
                        expected = expected.minusDays(1);
                    }
                    assertThat(newDate).isEqualTo(expected);
                }
            }
        }
    }

    public static Stream<Arguments> temporalUnitProvider() {
        LocalDate date = LocalDate.of(2021, 2, 15);
        List<Arguments> arguments = new ArrayList<>();
        ChronoUnit[] units = new ChronoUnit[]{ChronoUnit.DAYS, ChronoUnit.MONTHS, ChronoUnit.YEARS};
        for (final ChronoUnit unit : units) {
            for (int i = 0; i < 6; i++) {
                for (final DateAdjustment adjuster: DateAdjustments.values()) {
                    arguments.add(Arguments.of(unit, i, adjuster, date));
                }
            }
        }
        return StreamEx.of(arguments);
    }

    @ParameterizedTest(name = "Move forward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveForwardByUnit(final ChronoUnit unit, final int number, final DateAdjustment adjuster,
        final LocalDate date) {
        LocalDate expected = adjuster.adjust(date.plus(number, unit), calendar);
        LocalDate actual = calendar.moveForward(date, number, unit, adjuster);
        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest(name = "Move backward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveBackwardByUnit(final ChronoUnit unit, final int number, final DateAdjustment adjuster,
        final LocalDate date) {
        LocalDate expected = adjuster.adjust(date.plus(-number, unit), calendar);
        LocalDate actual = calendar.moveBackward(date, number, unit, adjuster);
        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest(name = "Move forward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveForwardByPeriod(final ChronoUnit unit, final int number, final DateAdjustment adjuster,
        final LocalDate date) {
        LocalDate expected = date.plus(number, unit);
        Period period = Period.from(TemporalUnitAmount.of(number, unit));
        LocalDate actual = calendar.moveForward(date, period);
        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest(name = "Move forward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveForwardByPeriodAndAdjust(final ChronoUnit unit, final int number, final DateAdjustment adjuster,
        final LocalDate date) {
        LocalDate expected = adjuster.adjust(date.plus(number, unit), calendar);
        Period period = Period.from(TemporalUnitAmount.of(number, unit));
        LocalDate actual = calendar.moveForward(date, period, adjuster);
        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest(name = "Move backward by {1} {0} adjusted by {2}")
    @MethodSource("temporalUnitProvider")
    public void testMoveBackwardByPeriod(final ChronoUnit unit, final int number, final DateAdjustment adjuster,
        final LocalDate date) {
        LocalDate expected = adjuster.adjust(date.plus(-number, unit), calendar);
        Period period = Period.from(TemporalUnitAmount.of(-number, unit));
        LocalDate actual = calendar.moveForward(date, period, adjuster);
        assertThat(actual).isEqualTo(expected);
    }
}
