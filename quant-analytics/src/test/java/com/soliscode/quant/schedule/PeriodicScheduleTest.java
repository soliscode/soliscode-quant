/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("PeriodicSchedule")
class PeriodicScheduleTest {

    private static final Period P1M = Period.ofMonths(1);
    private static final Period P2M = Period.ofMonths(2);
    private static final Period P3M = Period.ofMonths(3);
    private static final Period P6M = Period.ofMonths(6);
    private static final Period P12M = Period.ofMonths(12);
    private static final Period P2Y = Period.ofYears(2);

    private static final RollConvention NONE = RollConventions.NONE;
    private static final RollConvention EOM = RollConventions.END_OF_MONTH;

    // The dates of OpenGamma Strata's tests, all in 2014.
    private static final LocalDate JUN_04 = date(2014, 6, 4);
    private static final LocalDate JUN_17 = date(2014, 6, 17);
    private static final LocalDate JUL_04 = date(2014, 7, 4);
    private static final LocalDate JUL_11 = date(2014, 7, 11);
    private static final LocalDate JUL_17 = date(2014, 7, 17);
    private static final LocalDate AUG_04 = date(2014, 8, 4);
    private static final LocalDate AUG_11 = date(2014, 8, 11);
    private static final LocalDate AUG_17 = date(2014, 8, 17);
    private static final LocalDate AUG_18 = date(2014, 8, 18);
    private static final LocalDate SEP_04 = date(2014, 9, 4);
    private static final LocalDate SEP_11 = date(2014, 9, 11);
    private static final LocalDate SEP_17 = date(2014, 9, 17);
    private static final LocalDate OCT_17 = date(2014, 10, 17);

    private static LocalDate date(final int year, final int month, final int day) {
        return LocalDate.of(year, month, day);
    }

    /// The unadjusted period boundaries: the first period's start, then each period's end.
    private static List<LocalDate> unadjusted(final Schedule schedule) {
        List<LocalDate> dates = new ArrayList<>();
        dates.add(schedule.getPeriods().getFirst().getStartDate());
        dates.addAll(schedule.getDates());
        return dates;
    }

    /// The adjusted period boundaries: the first period's adjusted start, then each period's adjusted end.
    private static List<LocalDate> adjusted(final Schedule schedule) {
        List<LocalDate> dates = new ArrayList<>();
        dates.add(schedule.getPeriods().getFirst().getAdjustedStartDate());
        dates.addAll(schedule.getAdjustedDates());
        return dates;
    }

    private static PeriodicSchedule.Builder builder(final LocalDate start, final LocalDate end, final Period period) {
        return PeriodicSchedule.builder().setEffectiveDate(start).setTerminationDate(end).setPeriod(period);
    }

    /// The rows of OpenGamma Strata's `PeriodicScheduleTest.data_generation` (Strata 2.12.48,
    /// `modules/basics/src/test/java/com/opengamma/strata/basics/schedule/PeriodicScheduleTest.java`), whose
    /// schedules roll on unadjusted dates and then adjust by Modified Following on a Saturday and Sunday calendar.
    /// Columns: start, end, period, stub convention, roll convention, first and last regular dates, the unadjusted
    /// dates and the adjusted dates Strata expects.
    ///
    /// Strata's conventions map to these: a null stub is the default, [StubConvention#SHORT_INITIAL]; Strata's
    /// `SMART_INITIAL` and `SMART_FINAL` rows are taken only where they make a short stub, as
    /// [StubConvention#SHORT_INITIAL] and [StubConvention#SHORT_FINAL]; a null roll convention, which Strata takes
    /// from the anchor's day, is [RollConventions#NONE], or [RollConventions#END_OF_MONTH] where Strata finds the
    /// anchor at a month end; `DAY_30` and `DAY_22` are [RollConventions#dayOfMonth(int)]. Strata generates a
    /// `STUB_NONE` schedule forward, so its two end-of-month rows anchored at the start are given here as
    /// [StubConvention#SHORT_FINAL], whose dates are generated forward too. Strata's `STUB_BOTH` rows, which set both
    /// regular dates, are given with [StubConvention#SHORT_INITIAL]: with both dates explicit, the convention only
    /// picks the direction, and the regular dates fill the periods between them either way.
    static Stream<Arguments> strataRows() {
        StubConvention si = StubConvention.SHORT_INITIAL;
        StubConvention li = StubConvention.LONG_INITIAL;
        StubConvention sf = StubConvention.SHORT_FINAL;
        StubConvention lf = StubConvention.LONG_FINAL;
        StubConvention none = StubConvention.NONE;
        return Stream.of(
            // stub NONE
            arguments(JUN_17, SEP_17, P1M, none, NONE, null, null,
                List.of(JUN_17, JUL_17, AUG_17, SEP_17), List.of(JUN_17, JUL_17, AUG_18, SEP_17)),
            arguments(JUN_17, JUL_17, P1M, none, NONE, null, null,
                List.of(JUN_17, JUL_17), List.of(JUN_17, JUL_17)),
            // stub SHORT_INITIAL
            arguments(JUN_04, SEP_17, P1M, si, NONE, null, null,
                List.of(JUN_04, JUN_17, JUL_17, AUG_17, SEP_17), List.of(JUN_04, JUN_17, JUL_17, AUG_18, SEP_17)),
            arguments(JUN_17, JUL_04, P1M, si, NONE, null, null,
                List.of(JUN_17, JUL_04), List.of(JUN_17, JUL_04)),
            arguments(date(2011, 6, 28), date(2011, 6, 30), P1M, si, EOM, null, null,
                List.of(date(2011, 6, 28), date(2011, 6, 30)), List.of(date(2011, 6, 28), date(2011, 6, 30))),
            arguments(date(2014, 12, 12), date(2015, 8, 24), P3M, si, NONE, null, null,
                List.of(date(2014, 12, 12), date(2015, 2, 24), date(2015, 5, 24), date(2015, 8, 24)),
                List.of(date(2014, 12, 12), date(2015, 2, 24), date(2015, 5, 25), date(2015, 8, 24))),
            // stub LONG_INITIAL
            arguments(JUN_04, SEP_17, P1M, li, NONE, null, null,
                List.of(JUN_04, JUL_17, AUG_17, SEP_17), List.of(JUN_04, JUL_17, AUG_18, SEP_17)),
            arguments(JUN_17, JUL_04, P1M, li, NONE, null, null,
                List.of(JUN_17, JUL_04), List.of(JUN_17, JUL_04)),
            arguments(JUN_17, AUG_04, P1M, li, NONE, null, null,
                List.of(JUN_17, AUG_04), List.of(JUN_17, AUG_04)),
            // stub SHORT_FINAL
            arguments(JUN_04, SEP_17, P1M, sf, NONE, null, null,
                List.of(JUN_04, JUL_04, AUG_04, SEP_04, SEP_17), List.of(JUN_04, JUL_04, AUG_04, SEP_04, SEP_17)),
            arguments(JUN_17, JUL_04, P1M, sf, NONE, null, null,
                List.of(JUN_17, JUL_04), List.of(JUN_17, JUL_04)),
            arguments(date(2011, 6, 28), date(2011, 6, 30), P1M, sf, EOM, null, null,
                List.of(date(2011, 6, 28), date(2011, 6, 30)), List.of(date(2011, 6, 28), date(2011, 6, 30))),
            arguments(date(2014, 11, 29), date(2015, 9, 2), P3M, sf, NONE, null, null,
                List.of(date(2014, 11, 29), date(2015, 2, 28), date(2015, 5, 29), date(2015, 8, 29),
                    date(2015, 9, 2)),
                List.of(date(2014, 11, 28), date(2015, 2, 27), date(2015, 5, 29), date(2015, 8, 31),
                    date(2015, 9, 2))),
            // stub LONG_FINAL
            arguments(JUN_04, SEP_17, P1M, lf, NONE, null, null,
                List.of(JUN_04, JUL_04, AUG_04, SEP_17), List.of(JUN_04, JUL_04, AUG_04, SEP_17)),
            arguments(JUN_17, AUG_04, P1M, lf, NONE, null, null,
                List.of(JUN_17, AUG_04), List.of(JUN_17, AUG_04)),
            // explicit initial stub
            arguments(JUN_04, SEP_17, P1M, si, NONE, JUN_17, null,
                List.of(JUN_04, JUN_17, JUL_17, AUG_17, SEP_17), List.of(JUN_04, JUN_17, JUL_17, AUG_18, SEP_17)),
            arguments(JUN_17, SEP_17, P1M, si, NONE, JUN_17, null,
                List.of(JUN_17, JUL_17, AUG_17, SEP_17), List.of(JUN_17, JUL_17, AUG_18, SEP_17)),
            arguments(JUN_04, SEP_04, P1M, sf, NONE, JUN_17, null,
                List.of(JUN_04, JUN_17, JUL_17, AUG_17, SEP_04), List.of(JUN_04, JUN_17, JUL_17, AUG_18, SEP_04)),
            // explicit final stub
            arguments(JUN_04, SEP_17, P1M, si, NONE, null, AUG_04,
                List.of(JUN_04, JUL_04, AUG_04, SEP_17), List.of(JUN_04, JUL_04, AUG_04, SEP_17)),
            arguments(JUN_17, SEP_17, P1M, si, NONE, null, AUG_17,
                List.of(JUN_17, JUL_17, AUG_17, SEP_17), List.of(JUN_17, JUL_17, AUG_18, SEP_17)),
            arguments(JUN_04, SEP_04, P1M, si, NONE, null, AUG_17,
                List.of(JUN_04, JUN_17, JUL_17, AUG_17, SEP_04), List.of(JUN_04, JUN_17, JUL_17, AUG_18, SEP_04)),
            // explicit double stub
            arguments(JUN_04, SEP_17, P1M, si, NONE, JUL_11, AUG_11,
                List.of(JUN_04, JUL_11, AUG_11, SEP_17), List.of(JUN_04, JUL_11, AUG_11, SEP_17)),
            arguments(JUN_04, OCT_17, P1M, si, NONE, JUL_11, SEP_11,
                List.of(JUN_04, JUL_11, AUG_11, SEP_11, OCT_17), List.of(JUN_04, JUL_11, AUG_11, SEP_11, OCT_17)),
            arguments(JUN_17, SEP_17, P1M, si, NONE, JUN_17, SEP_17,
                List.of(JUN_17, JUL_17, AUG_17, SEP_17), List.of(JUN_17, JUL_17, AUG_18, SEP_17)),
            // near the end of the month: without the end-of-month rule the dates roll on the 30th, with it at the
            // month end
            arguments(date(2013, 11, 30), date(2014, 11, 30), P3M, none, NONE, null, null,
                List.of(date(2013, 11, 30), date(2014, 2, 28), date(2014, 5, 30), date(2014, 8, 30),
                    date(2014, 11, 30)),
                List.of(date(2013, 11, 29), date(2014, 2, 28), date(2014, 5, 30), date(2014, 8, 29),
                    date(2014, 11, 28))),
            arguments(date(2013, 11, 30), date(2014, 11, 30), P3M, none, EOM, null, null,
                List.of(date(2013, 11, 30), date(2014, 2, 28), date(2014, 5, 31), date(2014, 8, 31),
                    date(2014, 11, 30)),
                List.of(date(2013, 11, 29), date(2014, 2, 28), date(2014, 5, 30), date(2014, 8, 29),
                    date(2014, 11, 28))),
            arguments(date(2011, 6, 2), date(2011, 8, 31), P1M, si, EOM, null, null,
                List.of(date(2011, 6, 2), date(2011, 6, 30), date(2011, 7, 31), date(2011, 8, 31)),
                List.of(date(2011, 6, 2), date(2011, 6, 30), date(2011, 7, 29), date(2011, 8, 31))),
            arguments(date(2011, 6, 2), date(2011, 8, 31), P1M, si, EOM, date(2011, 6, 30), null,
                List.of(date(2011, 6, 2), date(2011, 6, 30), date(2011, 7, 31), date(2011, 8, 31)),
                List.of(date(2011, 6, 2), date(2011, 6, 30), date(2011, 7, 29), date(2011, 8, 31))),
            arguments(date(2011, 7, 31), date(2011, 10, 10), P1M, si, EOM, null, date(2011, 9, 30),
                List.of(date(2011, 7, 31), date(2011, 8, 31), date(2011, 9, 30), date(2011, 10, 10)),
                List.of(date(2011, 7, 29), date(2011, 8, 31), date(2011, 9, 30), date(2011, 10, 10))),
            arguments(date(2011, 2, 2), date(2011, 5, 30), P1M, si, RollConventions.dayOfMonth(30),
                date(2011, 2, 28), null,
                List.of(date(2011, 2, 2), date(2011, 2, 28), date(2011, 3, 30), date(2011, 4, 30),
                    date(2011, 5, 30)),
                List.of(date(2011, 2, 2), date(2011, 2, 28), date(2011, 3, 30), date(2011, 4, 29),
                    date(2011, 5, 30))),
            // end of month at the start, but the end on the start's day: the end is regular
            arguments(date(2018, 2, 28), date(2024, 2, 28), P2Y, sf, EOM, null, null,
                List.of(date(2018, 2, 28), date(2020, 2, 29), date(2022, 2, 28), date(2024, 2, 28)),
                List.of(date(2018, 2, 28), date(2020, 2, 28), date(2022, 2, 28), date(2024, 2, 28))),
            arguments(date(2018, 4, 30), date(2018, 10, 30), P2M, sf, EOM, null, null,
                List.of(date(2018, 4, 30), date(2018, 6, 30), date(2018, 8, 31), date(2018, 10, 30)),
                List.of(date(2018, 4, 30), date(2018, 6, 29), date(2018, 8, 31), date(2018, 10, 30))),
            // a term period, all stub
            arguments(JUN_04, SEP_17, P12M, si, NONE, SEP_17, null,
                List.of(JUN_04, SEP_17), List.of(JUN_04, SEP_17)),
            arguments(JUN_04, SEP_17, P12M, si, NONE, null, JUN_04,
                List.of(JUN_04, SEP_17), List.of(JUN_04, SEP_17)),
            arguments(date(2014, 9, 24), date(2016, 11, 24), P2Y, si, NONE, null, null,
                List.of(date(2014, 9, 24), date(2014, 11, 24), date(2016, 11, 24)),
                List.of(date(2014, 9, 24), date(2014, 11, 24), date(2016, 11, 24))),
            // roll day 30 from the end of February
            arguments(date(2015, 2, 28), date(2015, 4, 30), P1M, none, RollConventions.dayOfMonth(30), null, null,
                List.of(date(2015, 2, 28), date(2015, 3, 30), date(2015, 4, 30)),
                List.of(date(2015, 2, 27), date(2015, 3, 30), date(2015, 4, 30))),
            arguments(date(2015, 2, 28), date(2015, 4, 30), P1M, si, RollConventions.dayOfMonth(30), null, null,
                List.of(date(2015, 2, 28), date(2015, 3, 30), date(2015, 4, 30)),
                List.of(date(2015, 2, 27), date(2015, 3, 30), date(2015, 4, 30))),
            // two stubs and no regular period
            arguments(date(2019, 1, 16), date(2020, 10, 22), P12M, si, RollConventions.dayOfMonth(22),
                date(2020, 1, 22), date(2020, 1, 22),
                List.of(date(2019, 1, 16), date(2020, 1, 22), date(2020, 10, 22)),
                List.of(date(2019, 1, 16), date(2020, 1, 22), date(2020, 10, 22))));
    }

    @ParameterizedTest(name = "{0} to {1}, {2}, {3}, {4}, first {5}, last {6}")
    @MethodSource("strataRows")
    @DisplayName("generates OpenGamma Strata's unadjusted and Modified Following dates")
    void generatesStrataDates(final LocalDate start, final LocalDate end, final Period period,
            final StubConvention stub, final RollConvention roll, final LocalDate first, final LocalDate last,
            final List<LocalDate> expectedUnadjusted, final List<LocalDate> expectedAdjusted) {
        PeriodicSchedule.Builder builder = builder(start, end, period)
            .setCalendar(Calendars.WEEKENDS_ONLY)
            .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING)
            .setStubConvention(stub)
            .setRollConvention(roll)
            .setFirstRegularDate(Optional.ofNullable(first))
            .setLastRegularDate(Optional.ofNullable(last));

        PeriodicSchedule schedule = builder.build();

        assertThat(unadjusted(schedule)).containsExactlyElementsOf(expectedUnadjusted);
        assertThat(adjusted(schedule)).containsExactlyElementsOf(expectedAdjusted);
    }

    /// QuantLib 1.36, `test-suite/schedule.cpp`, the end-of-month cases without business-day adjustment
    /// (`Unadjusted`, so the calendar does not matter). QuantLib's end-of-month cases with an adjustment move to the
    /// last business day of the month, which is not this rule (see [RollConventions]), so they are not used.
    static Stream<Arguments> quantLibRows() {
        return Stream.of(
            // testForwardDatesWithEomAdjustment
            arguments(date(1996, 8, 31), date(1997, 9, 15), StubConvention.SHORT_FINAL, null,
                List.of(date(1996, 8, 31), date(1997, 2, 28), date(1997, 8, 31), date(1997, 9, 15))),
            // testBackwardDatesWithEomAdjustment
            arguments(date(1996, 8, 22), date(1997, 8, 31), StubConvention.SHORT_INITIAL, null,
                List.of(date(1996, 8, 22), date(1996, 8, 31), date(1997, 2, 28), date(1997, 8, 31))),
            // testEffectiveDateWithEomAdjustment: monthly, first date 31 January 2023, forward
            arguments(date(2023, 1, 16), date(2023, 3, 16), StubConvention.SHORT_FINAL, date(2023, 1, 31),
                List.of(date(2023, 1, 16), date(2023, 1, 31), date(2023, 2, 28), date(2023, 3, 16))));
    }

    @ParameterizedTest(name = "{0} to {1}, {2}")
    @MethodSource("quantLibRows")
    @DisplayName("generates QuantLib's end-of-month dates")
    void generatesQuantLibDates(final LocalDate start, final LocalDate end, final StubConvention stub,
            final LocalDate first, final List<LocalDate> expected) {
        Period period = first == null ? P6M : P1M;
        PeriodicSchedule schedule = builder(start, end, period)
            .setRollConvention(EOM)
            .setStubConvention(stub)
            .setFirstRegularDate(Optional.ofNullable(first))
            .build();

        assertThat(unadjusted(schedule)).containsExactlyElementsOf(expected);
        assertThat(adjusted(schedule)).containsExactlyElementsOf(expected);
    }

    @Nested
    @DisplayName("for US Treasury notes")
    class TreasuryTest {

        /// The 5-year note V-2030, CUSIP 91282CMQ1 (Treasury offering announcement, February 20, 2025): dated
        /// February 28, 2025, maturing February 28, 2030, "Interest Payment Dates: Last calendar day of August and
        /// February". A payment date that is not a business day is paid "on the next business day" (31 CFR
        /// 356.30(a)), a day the Federal Reserve is open: 31 August 2025 is a Sunday and 1 September 2025 Labor Day,
        /// so it is paid on 2 September; 28 February 2026 is a Saturday, 28 February 2027 a Sunday.
        @Test
        @DisplayName("put month-end coupons on the last calendar day and pay them on the next business day")
        void testMonthEndCouponsAcrossLaborDay() {
            PeriodicSchedule schedule = builder(date(2025, 2, 28), date(2030, 2, 28), P6M)
                .setCalendar(Calendars.US_FEDERAL_RESERVE)
                .setDateAdjustment(DateAdjustments.FOLLOWING)
                .build();

            assertThat(schedule.getDates()).containsExactly(
                date(2025, 8, 31), date(2026, 2, 28), date(2026, 8, 31), date(2027, 2, 28), date(2027, 8, 31),
                date(2028, 2, 29), date(2028, 8, 31), date(2029, 2, 28), date(2029, 8, 31), date(2030, 2, 28));
            assertThat(schedule.getAdjustedDates()).containsExactly(
                date(2025, 9, 2), date(2026, 3, 2), date(2026, 8, 31), date(2027, 3, 1), date(2027, 8, 31),
                date(2028, 2, 29), date(2028, 8, 31), date(2029, 2, 28), date(2029, 8, 31), date(2030, 2, 28));
            assertThat(schedule.getPeriods()).allMatch(SchedulePeriod::isRegular);
        }

        /// Without the end-of-month rule, the same note's coupons would fall on the 28th of August, which is not
        /// the Treasury's "last calendar day".
        @Test
        @DisplayName("need the end-of-month rule for those dates")
        void testWithoutEndOfMonth() {
            PeriodicSchedule schedule = builder(date(2025, 2, 28), date(2030, 2, 28), P6M)
                .setRollConvention(NONE)
                .build();

            assertEquals(date(2025, 8, 28), schedule.getDates().getFirst());
        }

        /// The 2-year note AY-2028, CUSIP 91282CQB0 (Treasury offering announcement, February 19, 2026): dated
        /// February 28, 2026, a Saturday, maturing February 29, 2028, interest on the last calendar day of August
        /// and February. The dated date accrues unadjusted; its adjusted date is Monday 2 March 2026.
        @Test
        @DisplayName("roll from a leap-year maturity on 29 February")
        void testLeapYearMaturity() {
            PeriodicSchedule schedule = builder(date(2026, 2, 28), date(2028, 2, 29), Frequency.SEMIANNUAL.getPeriod())
                .setCalendar(Calendars.US_FEDERAL_RESERVE)
                .build();

            assertThat(unadjusted(schedule)).containsExactly(
                date(2026, 2, 28), date(2026, 8, 31), date(2027, 2, 28), date(2027, 8, 31), date(2028, 2, 29));
            assertThat(adjusted(schedule)).containsExactly(
                date(2026, 3, 2), date(2026, 8, 31), date(2027, 3, 1), date(2027, 8, 31), date(2028, 2, 29));
        }
    }

    @Nested
    @DisplayName("going backward from a month end")
    class BackwardMonthEndTest {

        /// QuantLib's `testBackwardDatesWithEomAdjustment` pattern, and the Treasury's "last calendar day of August
        /// and February": back from 28 February 1997 with end of month, the regular dates are 31 August and 28
        /// February, so an effective date of 28 August 1996 leaves a short stub to 31 August. The unrolled 28 August
        /// is not a regular date.
        @Test
        @DisplayName("keeps the month-end date after an effective date on the unrolled day")
        void testEffectiveDateOnTheUnrolledDay() {
            PeriodicSchedule schedule = builder(date(1996, 8, 28), date(1997, 2, 28), P6M).build();

            assertThat(unadjusted(schedule)).containsExactly(date(1996, 8, 28), date(1996, 8, 31), date(1997, 2, 28));
            assertEquals(PeriodLength.SHORT, schedule.getPeriods().getFirst().getLength());
            assertThat(unadjusted(builder(date(1996, 8, 29), date(1997, 2, 28), P6M).build()))
                .containsExactly(date(1996, 8, 29), date(1996, 8, 31), date(1997, 2, 28));
        }

        /// Worked by hand: roll day 30 back from 28 February 2027 gives 30 August 2026, after the effective date.
        @Test
        @DisplayName("keeps the roll day after an effective date on the unrolled day")
        void testRollDayAfterTheUnrolledDay() {
            PeriodicSchedule schedule = builder(date(2026, 8, 28), date(2027, 2, 28), P6M)
                .setRollConvention(RollConventions.dayOfMonth(30))
                .build();

            assertThat(unadjusted(schedule)).containsExactly(date(2026, 8, 28), date(2026, 8, 30), date(2027, 2, 28));
        }

        @Test
        @DisplayName("refuses an explicit first regular date on the unrolled day")
        void testExplicitDateOnTheUnrolledDay() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(date(2025, 2, 28), date(2027, 2, 28), P6M)
                    .setFirstRegularDate(date(2025, 8, 28)).build())
                .withMessageContaining("firstRegularDate");
        }
    }

    @Nested
    @DisplayName("gives each period")
    class PeriodTest {

        @Test
        @DisplayName("the same first and last regular dates when there is no regular period")
        void testRegularDatesWithOnlyAStub() {
            PeriodicSchedule shortStub = builder(JUN_17, JUL_04, P1M).setRollConvention(NONE).build();
            PeriodicSchedule longStub = builder(JUN_17, AUG_04, P1M).setRollConvention(NONE)
                .setStubConvention(StubConvention.LONG_INITIAL).build();

            assertEquals(JUL_04, shortStub.getFirstRegularDate());
            assertEquals(JUL_04, shortStub.getLastRegularDate());
            assertEquals(AUG_04, longStub.getFirstRegularDate());
            assertEquals(AUG_04, longStub.getLastRegularDate());
        }

        /// Worked by hand: semiannual from 1 August 2014 back, the regular dates are 1 February and 1 August, so
        /// the first period, from 8 March 2012, is a short stub measured against 1 February to 1 August 2012.
        @Test
        @DisplayName("a reference period and length for a short initial stub")
        void testShortInitialStub() {
            PeriodicSchedule schedule = builder(date(2012, 3, 8), date(2014, 8, 1), P6M)
                .setCalendar(Calendars.WEEKENDS_ONLY)
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING)
                .build();

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(date(2012, 3, 8), date(2012, 8, 1), date(2012, 3, 8), date(2012, 8, 1),
                    date(2012, 2, 1), date(2012, 8, 1), PeriodLength.SHORT),
                new SchedulePeriod(date(2012, 8, 1), date(2013, 2, 1), date(2012, 8, 1), date(2013, 2, 1),
                    date(2012, 8, 1), date(2013, 2, 1), PeriodLength.REGULAR),
                new SchedulePeriod(date(2013, 2, 1), date(2013, 8, 1), date(2013, 2, 1), date(2013, 8, 1),
                    date(2013, 2, 1), date(2013, 8, 1), PeriodLength.REGULAR),
                new SchedulePeriod(date(2013, 8, 1), date(2014, 2, 1), date(2013, 8, 1), date(2014, 2, 3),
                    date(2013, 8, 1), date(2014, 2, 1), PeriodLength.REGULAR),
                new SchedulePeriod(date(2014, 2, 1), date(2014, 8, 1), date(2014, 2, 3), date(2014, 8, 1),
                    date(2014, 2, 1), date(2014, 8, 1), PeriodLength.REGULAR));
            assertEquals(date(2012, 8, 1), schedule.getFirstRegularDate());
            assertEquals(date(2014, 8, 1), schedule.getLastRegularDate());
        }

        /// A long initial stub joins the period left over (4 to 17 June) to the next regular one, and is measured
        /// against that regular period, 17 June to 17 July (the Strata row above gives the dates).
        @Test
        @DisplayName("a reference period and length for a long initial stub")
        void testLongInitialStub() {
            PeriodicSchedule schedule = builder(JUN_04, SEP_17, P1M)
                .setRollConvention(NONE)
                .setStubConvention(StubConvention.LONG_INITIAL)
                .build();

            SchedulePeriod first = schedule.getPeriods().getFirst();
            assertEquals(JUN_04, first.getStartDate());
            assertEquals(JUL_17, first.getEndDate());
            assertEquals(JUN_17, first.getRefStartDate());
            assertEquals(JUL_17, first.getRefEndDate());
            assertEquals(PeriodLength.LONG, first.getLength());
            assertEquals(JUL_17, schedule.getFirstRegularDate());
        }

        @Test
        @DisplayName("a reference period and length for short and long final stubs")
        void testFinalStubs() {
            SchedulePeriod shortStub = builder(JUN_04, SEP_17, P1M).setRollConvention(NONE)
                .setStubConvention(StubConvention.SHORT_FINAL).build().getPeriods().getLast();
            SchedulePeriod longStub = builder(JUN_04, SEP_17, P1M).setRollConvention(NONE)
                .setStubConvention(StubConvention.LONG_FINAL).build().getPeriods().getLast();

            assertEquals(new SchedulePeriod(SEP_04, SEP_17, SEP_04, date(2014, 10, 4), PeriodLength.SHORT), shortStub);
            assertEquals(new SchedulePeriod(AUG_04, SEP_17, AUG_04, SEP_04, PeriodLength.LONG), longStub);
        }

        /// An explicit first regular date of 17 June makes 4 May to 17 June the initial stub, longer than the
        /// regular period 17 May to 17 June it is measured against.
        @Test
        @DisplayName("a reference period and length for an explicit long initial stub")
        void testExplicitLongInitialStub() {
            PeriodicSchedule schedule = builder(date(2014, 5, 4), SEP_17, P1M)
                .setRollConvention(NONE)
                .setFirstRegularDate(JUN_17)
                .build();

            assertEquals(new SchedulePeriod(date(2014, 5, 4), JUN_17, date(2014, 5, 17), JUN_17, PeriodLength.LONG),
                schedule.getPeriods().getFirst());
            assertEquals(Optional.of(JUN_17), schedule.getFirstRegularDateOption());
            assertEquals(JUN_17, schedule.getFirstRegularDate());
        }

        /// An explicit last regular date of 4 August makes 4 August to 17 September the final stub, longer than
        /// the regular period 4 August to 4 September.
        @Test
        @DisplayName("a reference period and length for an explicit final stub")
        void testExplicitFinalStub() {
            PeriodicSchedule schedule = builder(JUN_04, SEP_17, P1M)
                .setRollConvention(NONE)
                .setLastRegularDate(AUG_04)
                .build();

            assertEquals(new SchedulePeriod(AUG_04, SEP_17, AUG_04, SEP_04, PeriodLength.LONG),
                schedule.getPeriods().getLast());
            assertEquals(AUG_04, schedule.getLastRegularDate());
            assertEquals(Optional.of(AUG_04), schedule.getLastRegularDateOption());
        }

        /// Worked by hand: daily periods each accrue one day on the unadjusted dates; under Preceding, Saturday 21
        /// and Sunday 22 January 2012 are paid on Friday 20 January.
        @Test
        @DisplayName("one day, unadjusted, for a daily schedule over a weekend")
        void testDailySchedule() {
            LocalDate start = date(2012, 1, 17);
            PeriodicSchedule schedule = builder(start, start.plusDays(7), Frequency.DAILY.getPeriod())
                .setCalendar(Calendars.WEEKENDS_ONLY)
                .setDateAdjustment(DateAdjustments.PRECEDING)
                .build();

            assertThat(schedule.getDates()).containsExactly(date(2012, 1, 18), date(2012, 1, 19), date(2012, 1, 20),
                date(2012, 1, 21), date(2012, 1, 22), date(2012, 1, 23), date(2012, 1, 24));
            assertThat(schedule.getAdjustedDates()).containsExactly(date(2012, 1, 18), date(2012, 1, 19),
                date(2012, 1, 20), date(2012, 1, 20), date(2012, 1, 20), date(2012, 1, 23), date(2012, 1, 24));
        }

        @Test
        @DisplayName("periods that cannot be changed")
        void testPeriodsUnmodifiable() {
            PeriodicSchedule schedule = builder(JUN_17, SEP_17, P1M).build();

            assertThatThrownBy(() -> schedule.getPeriods().clear()).isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> schedule.getDates().clear()).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("is built")
    class BuilderTest {

        @Test
        @DisplayName("with the defaults")
        void testDefaults() {
            PeriodicSchedule schedule = builder(JUN_17, SEP_17, P1M).build();

            assertEquals(RollConventions.DEFAULT, schedule.getRollConvention());
            assertEquals(StubConvention.DEFAULT, schedule.getStubConvention());
            assertEquals(Calendars.NONE, schedule.getCalendar());
            assertEquals(DateAdjustments.NONE, schedule.getDateAdjustment());
            assertEquals(JUN_17, schedule.getEffectiveDate());
            assertEquals(SEP_17, schedule.getTerminationDate());
            assertEquals(P1M, schedule.getPeriod());
            assertEquals(Optional.empty(), schedule.getFirstRegularDateOption());
            assertEquals(Optional.empty(), schedule.getLastRegularDateOption());
        }

        @Test
        @DisplayName("following a calendar's business days when one is set")
        void testDefaultAdjustmentWithCalendar() {
            PeriodicSchedule schedule = builder(JUN_17, SEP_17, P1M).setCalendar(Calendars.WEEKENDS_ONLY).build();

            assertEquals(DateAdjustments.FOLLOWING, schedule.getDateAdjustment());
        }

        @Test
        @DisplayName("from a copy of a builder")
        void testCopy() {
            PeriodicSchedule.Builder builder = builder(JUN_04, SEP_17, P1M)
                .setStubConvention(StubConvention.LONG_FINAL);
            PeriodicSchedule.Builder copy = builder.copy();
            builder.setStubConvention(StubConvention.SHORT_INITIAL);

            assertEquals(StubConvention.LONG_FINAL, copy.build().getStubConvention());
            assertEquals(StubConvention.SHORT_INITIAL, builder.build().getStubConvention());
        }

        @Test
        @DisplayName("only with an effective date, termination date and period")
        void testIncomplete() {
            assertThatThrownBy(() -> PeriodicSchedule.builder().setEffectiveDate(JUN_17).setPeriod(P1M).build())
                .isInstanceOf(IncompleteBuilderException.class);
            assertThatThrownBy(() -> PeriodicSchedule.builder().setTerminationDate(SEP_17).setPeriod(P1M).build())
                .isInstanceOf(IncompleteBuilderException.class);
            assertThatThrownBy(() -> PeriodicSchedule.builder().setEffectiveDate(JUN_17).setTerminationDate(SEP_17)
                .build()).isInstanceOf(IncompleteBuilderException.class);
        }

        @Test
        @DisplayName("refusing null arguments by name")
        void testNulls() {
            PeriodicSchedule.Builder builder = PeriodicSchedule.builder();
            assertThatNullPointerException().isThrownBy(() -> builder.setEffectiveDate(null))
                .withMessage("effectiveDate");
            assertThatNullPointerException().isThrownBy(() -> builder.setTerminationDate(null))
                .withMessage("terminationDate");
            assertThatNullPointerException().isThrownBy(() -> builder.setPeriod((Period) null)).withMessage("period");
            assertThatNullPointerException().isThrownBy(() -> builder.setPeriod((Frequency) null))
                .withMessage("frequency");
            assertThatNullPointerException().isThrownBy(() -> builder.setCalendar(null)).withMessage("calendar");
            assertThatNullPointerException().isThrownBy(() -> builder.setDateAdjustment(null))
                .withMessage("dateAdjustment");
            assertThatNullPointerException().isThrownBy(() -> builder.setRollConvention(null))
                .withMessage("rollConvention");
            assertThatNullPointerException().isThrownBy(() -> builder.setStubConvention(null))
                .withMessage("stubConvention");
            assertThatNullPointerException().isThrownBy(() -> builder.setFirstRegularDate((LocalDate) null))
                .withMessage("firstRegularDate");
            assertThatNullPointerException().isThrownBy(() -> builder.setLastRegularDate((LocalDate) null))
                .withMessage("lastRegularDate");
        }
    }

    @Nested
    @DisplayName("refuses")
    class RefusalTest {

        @Test
        @DisplayName("a termination date that is not after the effective date")
        void testTerminationNotAfterEffective() {
            assertThatIllegalArgumentException().isThrownBy(() -> builder(SEP_17, SEP_17, P1M).build())
                .withMessageContaining("terminationDate");
            assertThatIllegalArgumentException().isThrownBy(() -> builder(SEP_17, JUN_17, P1M).build())
                .withMessageContaining("terminationDate");
        }

        @Test
        @DisplayName("a period that is zero, negative, or mixes months and days")
        void testBadPeriods() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_17, SEP_17, Frequency.AT_MATURITY.getPeriod()).build())
                .withMessageContaining("period");
            assertThatIllegalArgumentException().isThrownBy(() -> builder(JUN_17, SEP_17, Period.ofMonths(-1)).build())
                .withMessageContaining("period");
            assertThatIllegalArgumentException().isThrownBy(() -> builder(JUN_17, SEP_17, Period.of(0, 1, 1)).build())
                .withMessageContaining("period");
        }

        @Test
        @DisplayName("a first regular date outside the schedule")
        void testFirstRegularDateOutside() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_17, SEP_17, P1M).setFirstRegularDate(JUN_04).build())
                .withMessageContaining("firstRegularDate");
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_17, SEP_17, P1M).setFirstRegularDate(OCT_17).build())
                .withMessageContaining("firstRegularDate");
        }

        @Test
        @DisplayName("a last regular date outside the schedule")
        void testLastRegularDateOutside() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_17, SEP_17, P1M).setLastRegularDate(JUN_04).build())
                .withMessageContaining("lastRegularDate");
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_17, SEP_17, P1M).setLastRegularDate(OCT_17).build())
                .withMessageContaining("lastRegularDate");
        }

        @Test
        @DisplayName("a first regular date after the last")
        void testFirstAfterLast() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_04, OCT_17, P1M).setFirstRegularDate(SEP_11).setLastRegularDate(JUL_11)
                    .build())
                .withMessageContaining("firstRegularDate");
        }

        @Test
        @DisplayName("an anchor that is not on the roll day")
        void testAnchorNotOnRollDay() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_04, AUG_17, P1M).setRollConvention(RollConventions.dayOfMonth(30))
                    .build())
                .withMessageContaining("rollConvention");
        }

        @Test
        @DisplayName("a period left over when the stub convention is NONE")
        void testStubWithNone() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_04, SEP_17, P1M).setStubConvention(StubConvention.NONE).build())
                .withMessageContaining("stubConvention");
        }

        @Test
        @DisplayName("an explicit regular date that the regular periods do not reach")
        void testUnalignedExplicitDate() {
            // Backward from 17 September the regular dates are on the 17th, so 4 July is not one of them.
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_04, SEP_17, P1M).setRollConvention(NONE).setFirstRegularDate(JUL_04)
                    .build())
                .withMessageContaining("firstRegularDate");
            // Forward from 4 June they are on the 4th, so 17 August is not one of them.
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_04, SEP_17, P1M).setRollConvention(NONE)
                    .setStubConvention(StubConvention.SHORT_FINAL).setLastRegularDate(AUG_17).build())
                .withMessageContaining("lastRegularDate");
        }
    }
}
