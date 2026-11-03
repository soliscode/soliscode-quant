package com.soliscode.quant.time.calendar.us;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Test for IndependenceDay class")
public final class IndependenceDayTest {

    public static Stream<Arguments> holidayData() {
        return Stream.of(
                // year holiday observed
                Arguments.of(2015, LocalDate.of(2015, 7, 4), LocalDate.of(2015, 7, 3)),
                Arguments.of(2016, LocalDate.of(2016, 7, 4), LocalDate.of(2016, 7, 4)),
                Arguments.of(2017, LocalDate.of(2017, 7, 4), LocalDate.of(2017, 7, 4)),
                Arguments.of(2018, LocalDate.of(2018, 7, 4), LocalDate.of(2018, 7, 4)),
                Arguments.of(2019, LocalDate.of(2019, 7, 4), LocalDate.of(2019, 7, 4)),
                Arguments.of(2020, LocalDate.of(2020, 7, 4), LocalDate.of(2020, 7, 3)),
                Arguments.of(2021, LocalDate.of(2021, 7, 4), LocalDate.of(2021, 7, 5)),
                Arguments.of(2022, LocalDate.of(2022, 7, 4), LocalDate.of(2022, 7, 4)),
                Arguments.of(2023, LocalDate.of(2023, 7, 4), LocalDate.of(2023, 7, 4)));
    }

    @DisplayName(" has the correct name")
    @Test
    void testIsName() {
        assertEquals("Independence Day", USHolidays.INDEPENDENCE_DAY.getName());
    }

    @DisplayName(" isHoliday() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsHoliday(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.minusMonths(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.minusDays(1)));
        assertTrue(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.plusDays(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isHoliday(holiday.plusMonths(1)));
    }

    @DisplayName(" isObserved() works correctly")
    @ParameterizedTest(name = " for year {0}: {1}, {2} observed")
    @MethodSource("holidayData")
    void testIsObserved(final int year, final LocalDate holiday, final LocalDate observed) {
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.minusMonths(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.minusDays(1)));
        assertTrue(USHolidays.INDEPENDENCE_DAY.isObserved(observed));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.plusDays(1)));
        assertFalse(USHolidays.INDEPENDENCE_DAY.isObserved(observed.plusMonths(1)));
    }

    @DisplayName(" dateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(holiday, USHolidays.INDEPENDENCE_DAY.dateForYear(year));
    }

    @DisplayName(" observedDateForYear() works correctly")
    @ParameterizedTest(name = " for year {0}: {1},  {2} observed")
    @MethodSource("holidayData")
    void testObservedDateForYear(final int year, final LocalDate holiday, final LocalDate observed) {
        assertEquals(observed, USHolidays.INDEPENDENCE_DAY.observedDateForYear(year));
    }
}
