package com.soliscode.quant.schedule;

import org.junit.jupiter.api.*;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendars;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for BackwardPeriodicSchedule")
class BackwardPeriodicScheduleTest {

    protected LocalDate date(final int year, final int month, final int day) {
        return LocalDate.of(year, month, day);
    }

    @Nested
    @DisplayName("the getPeriods() method")
    class GetPeriodsTest {

        @Test
        @DisplayName("handles short first periods")
        public void testGetPeriodsForShortFirstPeriod() {
            Schedule schedule = new BackwardPeriodicSchedule.Builder()
                    .setEffectiveDate(LocalDate.of(2012, 3, 8))
                    .setTerminationDate(LocalDate.of(2014, 8, 1))
                    .setPeriod(Frequency.SEMIANNUAL)
                    .setCalendar(Calendars.WEEKENDS_ONLY)
                    .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING)
                    .build();

            List<SchedulePeriod> periods = schedule.getPeriods();

            // CHECK.STYLE.OFF: LineLength
            Object[][] expected = {
             //   "Start",          "End"            "RefStart"         "RefEnd",         "Length"
                {date(2012, 3, 8), date(2012, 8, 1), date(2012, 2, 1), date(2012, 8, 1), PeriodLength.SHORT},
                {date(2012, 8, 1), date(2013, 2, 1), date(2012, 8, 1), date(2013, 2, 1), PeriodLength.REGULAR},
                {date(2013, 2, 1), date(2013, 8, 1), date(2013, 2, 1), date(2013, 8, 1), PeriodLength.REGULAR},
                {date(2013, 8, 1), date(2014, 2, 1), date(2013, 8, 1), date(2014, 2, 1), PeriodLength.REGULAR},
                {date(2014, 2, 1), date(2014, 8, 1), date(2014, 2, 1), date(2014, 8, 1), PeriodLength.REGULAR}
            };
            // CHECK.STYLE.ON: LineLength

            for (int i = 0; i < 4; i++) {
                assertEquals(expected[i][0], periods.get(i).getStartDate());
                assertEquals(expected[i][1], periods.get(i).getEndDate());
                assertEquals(expected[i][2], periods.get(i).getRefStartDate());
                assertEquals(expected[i][3], periods.get(i).getRefEndDate());
                assertEquals(expected[i][4], periods.get(i).getLength());
            }
        }
    }
}
