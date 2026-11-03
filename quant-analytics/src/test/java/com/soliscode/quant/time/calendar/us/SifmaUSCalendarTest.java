package com.soliscode.quant.time.calendar.us;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.AbstractCalendarTest;
import com.soliscode.quant.time.calendar.Holiday;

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
            USHolidays.MEMORIAL_DAY,
            USHolidays.INDEPENDENCE_DAY,
            USHolidays.JUNETEENTH,
            USHolidays.LABOR_DAY,
            USHolidays.COLUMBUS_DAY,
            USHolidays.VETERANS_DAY,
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

}
