package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendars;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Test for ForwardPeriodicSchedule")
class ForwardPeriodicScheduleTest {

    @Nested
    @DisplayName("the getPeriods() method")
    class GetPeriodsTest {

        @Test
        @DisplayName("avoids duplicate end dates in the schedule")
        void testNoDuplicateEndDates() {
            LocalDate start = LocalDate.of(2012, 1, 17);

            Schedule schedule = new ForwardPeriodicSchedule.Builder()
                .setEffectiveDate(start)
                .setTerminationDate(start.plusDays(7))
                .setPeriod(Frequency.DAILY)
                .setCalendar(Calendars.WEEKENDS_ONLY)
                .setDateAdjustment(DateAdjustments.PRECEDING)
                .build();

            List<SchedulePeriod> periods = schedule.getPeriods();

            assertTrue(periods.get(0).isRegular());
            assertEquals(LocalDate.of(2012, 1, 17), periods.get(0).getStartDate());

            assertEquals(LocalDate.of(2012, 1, 18), periods.get(0).getEndDate());
            assertEquals(LocalDate.of(2012, 1, 19), periods.get(1).getEndDate());
            assertEquals(LocalDate.of(2012, 1, 20), periods.get(2).getEndDate());
            assertEquals(LocalDate.of(2012, 1, 23), periods.get(3).getEndDate());
            assertEquals(LocalDate.of(2012, 1, 24), periods.get(4).getEndDate());
        }

        @Test
        @DisplayName("adjust to the end of the month when using EOM adjustment")
        void testScheduleWithEndOfMonthAdjustment() {
            Schedule schedule = new ForwardPeriodicSchedule.Builder()
                .setEffectiveDate(LocalDate.of(2019, 5, 31))
                .setTerminationDate(LocalDate.of(2021, 11, 30))
                .setPeriod(Frequency.SEMIANNUAL)
                .setCalendar(Calendars.WEEKENDS_ONLY)
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING)
                .build();

            List<SchedulePeriod> periods = schedule.getPeriods();

            assertEquals(5, periods.size());

            assertEquals(LocalDate.of(2019, 11, 30), periods.get(0).getEndDate());
            assertEquals(LocalDate.of(2020, 5, 31), periods.get(1).getEndDate());
            assertEquals(LocalDate.of(2020, 11, 30), periods.get(2).getEndDate());
            assertEquals(LocalDate.of(2021, 5, 31), periods.get(3).getEndDate());
            assertEquals(LocalDate.of(2021, 11, 30), periods.get(4).getEndDate());
        }
    }
}
