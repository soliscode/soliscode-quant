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

import java.lang.reflect.Modifier;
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
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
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

        /// Worked by hand: back from 28 February 2027, end of month, the regular dates are 31 August and 28
        /// February, so an explicit first regular date of 28 August 2025 is off the grid (#44, L11). The dates
        /// overshoot it to 28 February 2025, leaving a short stub 28 to 31 August measured against 28 February to
        /// 31 August 2025; the explicit stub, 28 February to 28 August 2025, is measured against 28 August less six
        /// months, rolled from 28 August (not a month end, so not rolled), which is the stub itself.
        @Test
        @DisplayName("makes two stubs before an explicit first regular date on the unrolled day")
        void testExplicitDateOnTheUnrolledDay() {
            PeriodicSchedule schedule = builder(date(2025, 2, 28), date(2027, 2, 28), P6M)
                .setFirstRegularDate(date(2025, 8, 28)).build();

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(date(2025, 2, 28), date(2025, 8, 28), date(2025, 2, 28), date(2025, 8, 28),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 8, 28), date(2025, 8, 31), date(2025, 2, 28), date(2025, 8, 31),
                    PeriodLength.SHORT),
                new SchedulePeriod(date(2025, 8, 31), date(2026, 2, 28), date(2025, 8, 31), date(2026, 2, 28),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 2, 28), date(2026, 8, 31), date(2026, 2, 28), date(2026, 8, 31),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 8, 31), date(2027, 2, 28), date(2026, 8, 31), date(2027, 2, 28),
                    PeriodLength.REGULAR));
            assertEquals(date(2025, 8, 28), schedule.getFirstRegularDate());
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
        @DisplayName("a period that is zero or negative")
        void testBadPeriods() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_17, SEP_17, Frequency.AT_MATURITY.getPeriod()).build())
                .withMessageContaining("period");
            assertThatIllegalArgumentException().isThrownBy(() -> builder(JUN_17, SEP_17, Period.ofMonths(-1)).build())
                .withMessageContaining("period");
            assertThatIllegalArgumentException().isThrownBy(() -> builder(JUN_17, SEP_17, Period.of(0, 1, -1)).build())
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
        @DisplayName("an explicit regular date that the regular periods do not reach, when the stub convention is NONE")
        void testUnalignedExplicitDate() {
            // Backward from 17 September the regular dates are on the 17th, so 4 July is not one of them. Under the
            // other conventions the days left over make a second stub (OffGridTest); NONE allows no stub.
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(JUN_04, SEP_17, P1M).setRollConvention(NONE).setFirstRegularDate(JUL_04)
                    .setStubConvention(StubConvention.NONE).build())
                .withMessageContaining("stubConvention");
            // Under SHORT_INITIAL the same dates build: 4 June to 4 July is the explicit stub, measured against 4
            // June to 4 July (4 July less a month), and 4 to 17 July the stub left over, against 17 June to 17 July.
            assertThat(builder(JUN_04, SEP_17, P1M).setRollConvention(NONE).setFirstRegularDate(JUL_04).build()
                .getPeriods()).startsWith(
                    new SchedulePeriod(JUN_04, JUL_04, JUN_04, JUL_04, PeriodLength.REGULAR),
                    new SchedulePeriod(JUL_04, JUL_17, JUN_17, JUL_17, PeriodLength.SHORT));
            // Forward from 4 June they are on the 4th, so 17 August is not one of them: 4 to 17 August is left over,
            // against 4 August to 4 September, and 17 August to 17 September is the explicit stub.
            assertThat(builder(JUN_04, SEP_17, P1M).setRollConvention(NONE)
                .setStubConvention(StubConvention.SHORT_FINAL).setLastRegularDate(AUG_17).build().getPeriods())
                .endsWith(
                    new SchedulePeriod(AUG_04, AUG_17, AUG_04, SEP_04, PeriodLength.SHORT),
                    new SchedulePeriod(AUG_17, SEP_17, AUG_17, SEP_17, PeriodLength.REGULAR));
        }
    }

    /// The year fraction of a period by Actual/Actual (ICMA) against its reference period.
    private static double icma(final SchedulePeriod period) {
        return DayCounts.ACTUAL_ACTUAL_ICMA.yearFraction(period.getStartDate(), period.getEndDate(),
            period.getRefStartDate(), period.getRefEndDate());
    }

    /// An explicit regular date at the far end that the regular dates do not reach (#44, L11): the days left over make
    /// a second stub beside it, with the reference periods of the imported code's `BackwardPeriodicSchedule` and
    /// `ForwardPeriodicSchedule`. Every date is worked by hand from the rule in [PeriodicSchedule]'s description, and
    /// every coupon is 5% of 100 times its Actual/Actual (ICMA) fraction, the days of the stub over twice the days of
    /// its semiannual reference period (ICMA Rule 251), counted by hand.
    @Nested
    @DisplayName("with an explicit regular date off the grid")
    class OffGridTest {

        private static final double COUPON = 100 * 0.05;
        private static final double TOLERANCE = 1e-14;

        private static final LocalDate EFFECTIVE = date(2025, 1, 10);
        private static final LocalDate TERMINATION = date(2027, 6, 15);
        private static final LocalDate FIRST = date(2025, 3, 1);

        /// Backward from 15 June 2027 the regular dates are on the 15th of June and December, and overshoot 1 March
        /// 2025 to 15 December 2024. The explicit stub, 10 January to 1 March 2025, is measured against 1 September
        /// 2024 to 1 March 2025 (1 March less six months), 181 days, and holds 50 (21 + 28 + 1): a coupon of
        /// 5 * 50/362. The stub left over, 1 March to 15 June 2025, is measured against 15 December 2024 to 15 June
        /// 2025, 182 days (16 + 31 + 28 + 31 + 30 + 31 + 15), and holds 106 (31 + 30 + 31 + 14): 5 * 106/364.
        @Test
        @DisplayName("going backward, a short stub left over after the explicit stub")
        void testBackwardShort() {
            PeriodicSchedule schedule = builder(EFFECTIVE, TERMINATION, P6M).setFirstRegularDate(FIRST).build();

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(EFFECTIVE, FIRST, date(2024, 9, 1), FIRST, PeriodLength.SHORT),
                new SchedulePeriod(FIRST, date(2025, 6, 15), date(2024, 12, 15), date(2025, 6, 15),
                    PeriodLength.SHORT),
                new SchedulePeriod(date(2025, 6, 15), date(2025, 12, 15), date(2025, 6, 15), date(2025, 12, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 12, 15), date(2026, 6, 15), date(2025, 12, 15), date(2026, 6, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 6, 15), date(2026, 12, 15), date(2026, 6, 15), date(2026, 12, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 12, 15), TERMINATION, date(2026, 12, 15), TERMINATION,
                    PeriodLength.REGULAR));
            assertThat(COUPON * icma(schedule.getPeriods().get(0))).isCloseTo(5.0 * 50 / 362, within(TOLERANCE));
            assertThat(COUPON * icma(schedule.getPeriods().get(1))).isCloseTo(5.0 * 106 / 364, within(TOLERANCE));
            assertEquals(FIRST, schedule.getFirstRegularDate());
            assertEquals(TERMINATION, schedule.getLastRegularDate());
        }

        /// The same with a day-of-month roll on the 15th, which 1 March is not on (#44, code review): the explicit
        /// stub is still measured against 1 September 2024 to 1 March 2025, one period before F unrolled, 181 days,
        /// not against a date rolled to 15 September (167 days), so its coupon is still 5 * 50/362. The regular dates
        /// and the stub left over are those of the end-of-month case, since the 15th is their day either way.
        @Test
        @DisplayName("going backward with a day-of-month roll that F is not on, the explicit stub is one period long")
        void testBackwardDayOfMonthRoll() {
            PeriodicSchedule schedule = builder(EFFECTIVE, TERMINATION, P6M).setFirstRegularDate(FIRST)
                .setRollConvention(RollConventions.dayOfMonth(15)).build();

            assertThat(schedule.getPeriods()).startsWith(
                new SchedulePeriod(EFFECTIVE, FIRST, date(2024, 9, 1), FIRST, PeriodLength.SHORT),
                new SchedulePeriod(FIRST, date(2025, 6, 15), date(2024, 12, 15), date(2025, 6, 15),
                    PeriodLength.SHORT));
            assertThat(COUPON * icma(schedule.getPeriods().get(0))).isCloseTo(5.0 * 50 / 362, within(TOLERANCE));
        }

        /// Forward from 15 January 2025 on a day-of-month roll on the 15th, with an explicit last regular date of
        /// 1 October 2026, which is not on the 15th: the explicit stub, 1 October 2026 to 15 June 2027, is measured
        /// against 1 October 2026 to 1 April 2027, one period after L unrolled, not against 15 April 2027.
        @Test
        @DisplayName("going forward with a day-of-month roll that L is not on, the explicit stub is one period long")
        void testForwardDayOfMonthRoll() {
            LocalDate start = date(2025, 1, 15);
            LocalDate last = date(2026, 10, 1);
            PeriodicSchedule schedule = builder(start, TERMINATION, P6M).setLastRegularDate(last)
                .setStubConvention(StubConvention.SHORT_FINAL).setRollConvention(RollConventions.dayOfMonth(15))
                .build();

            SchedulePeriod explicit = schedule.getPeriods().getLast();
            assertEquals(last, explicit.getStartDate());
            assertEquals(TERMINATION, explicit.getEndDate());
            assertEquals(last, explicit.getRefStartDate());
            assertEquals(date(2027, 4, 1), explicit.getRefEndDate());
        }

        /// The same under a long initial stub: the period left over is joined to the regular period after it, so it
        /// runs 1 March to 15 December 2025, measured against 15 June to 15 December 2025. Its fraction is the 106
        /// days of 182 in the quasi-coupon period before 15 June, then one whole period: (106/182 + 1)/2.
        @Test
        @DisplayName("going backward, a long stub left over after the explicit stub")
        void testBackwardLong() {
            PeriodicSchedule schedule = builder(EFFECTIVE, TERMINATION, P6M).setFirstRegularDate(FIRST)
                .setStubConvention(StubConvention.LONG_INITIAL).build();

            assertThat(schedule.getPeriods()).startsWith(
                new SchedulePeriod(EFFECTIVE, FIRST, date(2024, 9, 1), FIRST, PeriodLength.SHORT),
                new SchedulePeriod(FIRST, date(2025, 12, 15), date(2025, 6, 15), date(2025, 12, 15),
                    PeriodLength.LONG),
                new SchedulePeriod(date(2025, 12, 15), date(2026, 6, 15), date(2025, 12, 15), date(2026, 6, 15),
                    PeriodLength.REGULAR));
            assertThat(schedule.getPeriods()).hasSize(5);
            assertThat(COUPON * icma(schedule.getPeriods().get(0))).isCloseTo(5.0 * 50 / 362, within(TOLERANCE));
            assertThat(COUPON * icma(schedule.getPeriods().get(1))).isCloseTo(5.0 * (106.0 / 182 + 1) / 2,
                within(TOLERANCE));
        }

        /// Forward from 15 January 2025 the regular dates are on the 15th of January and July, and overshoot 1
        /// October 2026 to 15 January 2027. The stub left over, 15 July to 1 October 2026, is measured against 15 July
        /// 2026 to 15 January 2027, 184 days (16 + 31 + 30 + 31 + 30 + 31 + 15), and holds 78 (16 + 31 + 30 + 1): 5 *
        /// 78/368. The explicit stub, 1 October to 20 December 2026, is measured against 1 October 2026 to 1 April
        /// 2027 (1 October plus six months), 182 days, and holds 80 (31 + 30 + 19): 5 * 80/364.
        @Test
        @DisplayName("going forward, a short stub left over before the explicit stub")
        void testForwardShort() {
            PeriodicSchedule schedule = builder(date(2025, 1, 15), date(2026, 12, 20), P6M)
                .setStubConvention(StubConvention.SHORT_FINAL).setLastRegularDate(date(2026, 10, 1)).build();

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(date(2025, 1, 15), date(2025, 7, 15), date(2025, 1, 15), date(2025, 7, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 7, 15), date(2026, 1, 15), date(2025, 7, 15), date(2026, 1, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 1, 15), date(2026, 7, 15), date(2026, 1, 15), date(2026, 7, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 7, 15), date(2026, 10, 1), date(2026, 7, 15), date(2027, 1, 15),
                    PeriodLength.SHORT),
                new SchedulePeriod(date(2026, 10, 1), date(2026, 12, 20), date(2026, 10, 1), date(2027, 4, 1),
                    PeriodLength.SHORT));
            assertThat(COUPON * icma(schedule.getPeriods().get(3))).isCloseTo(5.0 * 78 / 368, within(TOLERANCE));
            assertThat(COUPON * icma(schedule.getPeriods().get(4))).isCloseTo(5.0 * 80 / 364, within(TOLERANCE));
            assertEquals(date(2025, 1, 15), schedule.getFirstRegularDate());
            assertEquals(date(2026, 10, 1), schedule.getLastRegularDate());
        }

        /// The same under a long final stub: the period left over is joined to the regular period before it, so it
        /// runs 15 January to 1 October 2026, measured against 15 January to 15 July 2026. Its fraction is one whole
        /// period, then the 78 days of 184 in the quasi-coupon period after 15 July: (1 + 78/184)/2.
        @Test
        @DisplayName("going forward, a long stub left over before the explicit stub")
        void testForwardLong() {
            PeriodicSchedule schedule = builder(date(2025, 1, 15), date(2026, 12, 20), P6M)
                .setStubConvention(StubConvention.LONG_FINAL).setLastRegularDate(date(2026, 10, 1)).build();

            assertThat(schedule.getPeriods()).endsWith(
                new SchedulePeriod(date(2025, 7, 15), date(2026, 1, 15), date(2025, 7, 15), date(2026, 1, 15),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2026, 1, 15), date(2026, 10, 1), date(2026, 1, 15), date(2026, 7, 15),
                    PeriodLength.LONG),
                new SchedulePeriod(date(2026, 10, 1), date(2026, 12, 20), date(2026, 10, 1), date(2027, 4, 1),
                    PeriodLength.SHORT));
            assertThat(schedule.getPeriods()).hasSize(4);
            assertThat(COUPON * icma(schedule.getPeriods().get(2))).isCloseTo(5.0 * (1 + 78.0 / 184) / 2,
                within(TOLERANCE));
        }

        @Test
        @DisplayName("refused when the stub convention is NONE")
        void testNoneRefuses() {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> builder(EFFECTIVE, TERMINATION, P6M).setFirstRegularDate(FIRST)
                    .setStubConvention(StubConvention.NONE).build())
                .withMessageContaining("stubConvention");
        }
    }

    /// Periods that mix months and days (#44, L10): regular date k is `anchor.plus(period.multipliedBy(k))`, the
    /// months then the days, worked by hand. They are not rolled.
    @Nested
    @DisplayName("with a period mixing months and days")
    class MixedPeriodTest {

        private static final Period P1M15D = Period.of(0, 1, 15);

        /// From 15 January 2025: one period is 15 February plus 15 days, 2 March; two are 15 March plus 30 days, 14
        /// April (not 2 March plus a period, 17 April); three are 15 April plus 45 days, 30 May, past 1 May, so 14
        /// April to 1 May is a short final stub measured against 14 April to 30 May.
        @Test
        @DisplayName("generates the dates k periods from the anchor going forward")
        void testForward() {
            PeriodicSchedule schedule = builder(date(2025, 1, 15), date(2025, 5, 1), P1M15D)
                .setStubConvention(StubConvention.SHORT_FINAL).build();

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(date(2025, 1, 15), date(2025, 3, 2), date(2025, 1, 15), date(2025, 3, 2),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 3, 2), date(2025, 4, 14), date(2025, 3, 2), date(2025, 4, 14),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 4, 14), date(2025, 5, 1), date(2025, 4, 14), date(2025, 5, 30),
                    PeriodLength.SHORT));
        }

        /// Back from 14 April 2025: one period is 14 March less 15 days, 27 February; two are 14 February less 30
        /// days, 15 January; three are 14 January less 45 days, 30 November 2024, before 1 January, so 1 to 15
        /// January is a short initial stub measured against 30 November 2024 to 15 January 2025.
        @Test
        @DisplayName("generates the dates k periods from the anchor going backward")
        void testBackward() {
            PeriodicSchedule schedule = builder(date(2025, 1, 1), date(2025, 4, 14), P1M15D).build();

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(date(2025, 1, 1), date(2025, 1, 15), date(2024, 11, 30), date(2025, 1, 15),
                    PeriodLength.SHORT),
                new SchedulePeriod(date(2025, 1, 15), date(2025, 2, 27), date(2025, 1, 15), date(2025, 2, 27),
                    PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 2, 27), date(2025, 4, 14), date(2025, 2, 27), date(2025, 4, 14),
                    PeriodLength.REGULAR));
        }

        /// A roll convention set with a mixed period is accepted and has no effect. From 31 January 2025, a month end:
        /// one period is 28 February plus 15 days, 15 March, and two are 31 March plus 30 days, 30 April, whether the
        /// roll is none, end of month or day 20.
        @Test
        @DisplayName("accepts a roll convention and does not roll")
        void testRollIgnored() {
            List<LocalDate> expected = List.of(date(2025, 1, 31), date(2025, 3, 15), date(2025, 4, 30));
            for (final RollConvention roll : List.of(NONE, EOM, RollConventions.dayOfMonth(20))) {
                PeriodicSchedule schedule = builder(date(2025, 1, 31), date(2025, 4, 30), P1M15D)
                    .setStubConvention(StubConvention.SHORT_FINAL).setRollConvention(roll).build();
                assertThat(unadjusted(schedule)).as(roll.getName()).containsExactlyElementsOf(expected);
                assertThat(schedule.getRollConvention()).isEqualTo(roll);
            }
        }

        @Test
        @DisplayName("refuses to measure time in coupon periods")
        void testCouponPeriodDayCountRefuses() {
            PeriodicSchedule schedule = builder(date(2025, 1, 15), date(2025, 4, 14), P1M15D)
                .setStubConvention(StubConvention.SHORT_FINAL).build();

            assertThatIllegalArgumentException()
                .isThrownBy(() -> schedule.couponPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA,
                    CouponPeriodDayCount.PeriodLength.COUNTED))
                .withMessageContaining("period P1M15D");
        }
    }

    /// A subclass that generates two periods: one period from the effective date, then a stub to the termination
    /// date measured against a whole period, paid on the weekends-only calendar by Following. The dates are worked by
    /// hand: Saturday 4 January 2025 is paid on Monday 6 January, Friday 4 April 2025 on itself, Sunday 1 June 2025
    /// on Monday 2 June (weekdays from Python's `datetime`).
    private static final class TwoPeriodSchedule extends PeriodicSchedule {

        TwoPeriodSchedule(final LocalDate start, final LocalDate end) {
            super(start, end, P3M, Calendars.WEEKENDS_ONLY, DateAdjustments.FOLLOWING, RollConventions.NONE,
                StubConvention.SHORT_INITIAL, Optional.empty(), Optional.empty());
        }

        @Override
        protected List<SchedulePeriod> generatePeriods() {
            LocalDate middle = getEffectiveDate().plus(getPeriod());
            LocalDate refEnd = middle.plus(getPeriod());
            return List.of(
                new SchedulePeriod(getEffectiveDate(), middle, adjust(getEffectiveDate()), adjust(middle),
                    getEffectiveDate(), middle, PeriodLength.REGULAR),
                new SchedulePeriod(middle, getTerminationDate(), adjust(middle), adjust(getTerminationDate()),
                    middle, refEnd, PeriodLength.basedOnEndDate(refEnd, getTerminationDate())));
        }
    }

    /// A subclass that generates the periods it is given, to show what the constructor refuses.
    private static final class GivenPeriodsSchedule extends PeriodicSchedule {

        GivenPeriodsSchedule(final LocalDate start, final LocalDate end) {
            super(start, end, P1M, Calendars.NONE, DateAdjustments.NONE, RollConventions.NONE,
                StubConvention.SHORT_INITIAL, Optional.empty(), Optional.empty());
        }

        @Override
        protected List<SchedulePeriod> generatePeriods() {
            if (getTerminationDate().equals(JUL_17)) {
                return List.of();
            }
            // a gap: 17 July to 17 August is missing
            return List.of(new SchedulePeriod(JUN_17, JUL_17, JUN_17, JUL_17, PeriodLength.REGULAR),
                new SchedulePeriod(AUG_17, SEP_17, AUG_17, SEP_17, PeriodLength.REGULAR));
        }
    }

    /// `PeriodicSchedule` may be subclassed (#44, L9).
    @Nested
    @DisplayName("subclassed")
    class SubclassTest {

        @Test
        @DisplayName("takes the periods the subclass generates, with its business-day adjustment")
        void testSubclassGenerates() {
            PeriodicSchedule schedule = new TwoPeriodSchedule(date(2025, 1, 4), date(2025, 6, 1));

            assertThat(schedule.getPeriods()).containsExactly(
                new SchedulePeriod(date(2025, 1, 4), date(2025, 4, 4), date(2025, 1, 6), date(2025, 4, 4),
                    date(2025, 1, 4), date(2025, 4, 4), PeriodLength.REGULAR),
                new SchedulePeriod(date(2025, 4, 4), date(2025, 6, 1), date(2025, 4, 4), date(2025, 6, 2),
                    date(2025, 4, 4), date(2025, 7, 4), PeriodLength.SHORT));
            assertThat(schedule.getDates()).containsExactly(date(2025, 4, 4), date(2025, 6, 1));
            // no explicit regular dates: the start of the first regular period and the end of the last
            assertEquals(date(2025, 1, 4), schedule.getFirstRegularDate());
            assertEquals(date(2025, 4, 4), schedule.getLastRegularDate());
            assertThatThrownBy(() -> schedule.getPeriods().clear()).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("refuses no periods, or periods with a gap, naming generatePeriods")
        void testSubclassRefused() {
            assertThatIllegalArgumentException().isThrownBy(() -> new GivenPeriodsSchedule(JUN_17, JUL_17))
                .withMessageContaining("generatePeriods");
            assertThatIllegalArgumentException().isThrownBy(() -> new GivenPeriodsSchedule(JUN_17, SEP_17))
                .withMessageContaining("generatePeriods").withMessageContaining("contiguous");
            // the builder's values are validated before the periods are generated
            assertThatIllegalArgumentException().isThrownBy(() -> new GivenPeriodsSchedule(SEP_17, JUN_17))
                .withMessageContaining("terminationDate");
        }

        @Test
        @DisplayName("keeps the periods and dates final, and generatePeriods open")
        void testWhatASubclassMayOverride() throws NoSuchMethodException {
            assertThat(Modifier.isFinal(PeriodicSchedule.class.getModifiers())).isFalse();
            assertThat(Modifier.isFinal(
                PeriodicSchedule.class.getMethod("getPeriods").getModifiers())).isTrue();
            assertThat(Modifier.isFinal(
                PeriodicSchedule.class.getMethod("getDates").getModifiers())).isTrue();
            int generate = PeriodicSchedule.class.getDeclaredMethod("generatePeriods").getModifiers();
            assertThat(Modifier.isProtected(generate)).isTrue();
            assertThat(Modifier.isFinal(generate)).isFalse();
            int adjust = PeriodicSchedule.class.getDeclaredMethod("adjust", LocalDate.class).getModifiers();
            assertThat(Modifier.isProtected(adjust) && Modifier.isFinal(adjust))
                .isTrue();
        }
    }
}
