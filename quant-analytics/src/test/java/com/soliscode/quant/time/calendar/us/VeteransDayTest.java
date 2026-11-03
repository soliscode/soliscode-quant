package com.soliscode.quant.time.calendar.us;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class VeteransDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
            // year holiday observed
            Arguments.of(2021, LocalDate.of(2021, 11, 11), LocalDate.of(2021, 11, 11)),
            Arguments.of(2022, LocalDate.of(2022, 11, 11), LocalDate.of(2022, 11, 11)),
            Arguments.of(2023, LocalDate.of(2023, 11, 11), LocalDate.of(2023, 11, 11)),
            Arguments.of(2024, LocalDate.of(2024, 11, 11), LocalDate.of(2024, 11, 11)),
            Arguments.of(2025, LocalDate.of(2025, 11, 11), LocalDate.of(2025, 11, 11)),
            Arguments.of(2026, LocalDate.of(2026, 11, 11), LocalDate.of(2026, 11, 11)),
            Arguments.of(2027, LocalDate.of(2027, 11, 11), LocalDate.of(2027, 11, 11))
        );
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Veteran's Day", USHolidays.VETERANS_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.VETERANS_DAY.isHoliday(holiday));
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.VETERANS_DAY.isObserved(observed));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.VETERANS_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.VETERANS_DAY.observedDateForYear(year));
    }

    @DisplayName(" test that it does not return true for dates in years before 1938")
    @Test
    void testNoHolidaysBefore1938() {
        assertFalse(USHolidays.VETERANS_DAY.isHoliday(LocalDate.of(1937, 11, 11)));
        assertFalse(USHolidays.VETERANS_DAY.isObserved(LocalDate.of(1937, 11, 11)));
    }

    @DisplayName(" test that it does not return holidays for years before 1938")
    @Test
    void testDateForYearBefore1938() {
        assertThrows(IllegalArgumentException.class, () -> {
            USHolidays.VETERANS_DAY.dateForYear(1937);
        });
    }
}
