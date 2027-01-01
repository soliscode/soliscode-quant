/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.CompoundedRates;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.Bus252DayCount;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

import static java.time.temporal.ChronoUnit.DAYS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// A projected index (F-002 design section 8.1). The curve is flat at 4%, continuously compounded on Actual/365, so
/// the simple forward on Actual/360 over n days is (e^(0.04·n/365) − 1)·360/n.
@DisplayName("ForwardRatePath")
class ForwardRatePathTest {

    private static final double ROUNDING = 1e-12;
    private static final Symbol<RatePath> INDEX = Symbol.of("INDEX", RatePath.class);
    private static final InterestRateBasis SIMPLE = new InterestRateBasis(DayCounts.ACTUAL_360,
            CompoundingMethod.SIMPLE, Frequency.QUARTERLY);
    /// A Thursday.
    private static final LocalDate TODAY = LocalDate.of(2026, 1, 15);
    private static final LocalDate YESTERDAY = LocalDate.of(2026, 1, 14);
    private static final LocalDate FRIDAY = LocalDate.of(2026, 1, 16);
    private static final CurveShift UP = CurveShift.parallel(0.01);

    private static ZeroRateCurve curve() {
        return new ZeroRateCurve.Builder().setBaseDate(TODAY).setBasis(new InterestRateBasis(
                        DayCounts.ACTUAL_365_FIXED, CompoundingMethod.CONTINUOUS, Frequency.ANNUAL))
                .addPoint(0.0, 0.04).addPoint(10.0, 0.04).build();
    }

    private static DoubleDateSeries fixing(final LocalDate date, final double rate) {
        return DoubleDateSeries.builder().add(date, rate).build();
    }

    private static double forward(final double rate, final int days) {
        return Math.expm1(rate * days / 365.0) * 360.0 / days;
    }

    @Test
    @DisplayName("A fixing before today, and forwards from today, which alone move with the curve")
    void term() {
        final ForwardRatePath path = new ForwardRatePath(INDEX, curve(), Period.ofMonths(3), SIMPLE,
                fixing(YESTERDAY, 0.05));

        assertThat(path.getAtDate(YESTERDAY)).isEqualTo(0.05);
        // 15 January to 15 April is 90 days.
        assertThat(path.getAtDate(TODAY)).isCloseTo(forward(0.04, 90), within(ROUNDING));
        assertThat(path.shifted(UP).getAtDate(YESTERDAY)).isEqualTo(0.05);
        assertThat(path.shifted(UP).getAtDate(TODAY)).isCloseTo(forward(0.05, 90), within(ROUNDING));
        assertThat(path.getRateAtDate(TODAY).getAnnualRate()).isEqualTo(path.getAtDate(TODAY));
        assertThat(path.getRateAtYears(0.0).getAnnualRate()).isEqualTo(path.getAtDate(TODAY));
        assertThat(path.isConstant()).isFalse();
        assertThat(path).isNotInstanceOf(CompoundedRates.class);
        assertThat(path.toString()).contains("INDEX", "fixings=1");
        assertThat(path.getIndex()).isEqualTo(INDEX);
        assertThat(path.getFixings().size()).isEqualTo(1);
        assertThat(path.getFirstProjected()).isEqualTo(TODAY);
        assertThat(path.getBasis()).isEqualTo(SIMPLE);
        assertThat(path.getProjection().getBaseDate()).isEqualTo(TODAY);
    }

    /// The simple forward on Actual/360 between two dates, on continuous zero rates of 3% at once to 5% in ten years.
    private static double slopedForward(final LocalDate from, final LocalDate to, final double shift) {
        final double start = DAYS.between(TODAY, from) / 365.0;
        final double end = DAYS.between(TODAY, to) / 365.0;
        return Math.expm1((0.03 + shift + 0.002 * end) * end - (0.03 + shift + 0.002 * start) * start) * 360.0
                / DAYS.between(from, to);
    }

    private static ZeroRateCurve sloped() {
        return new ZeroRateCurve.Builder().setBaseDate(TODAY).setBasis(new InterestRateBasis(
                        DayCounts.ACTUAL_365_FIXED, CompoundingMethod.CONTINUOUS, Frequency.ANNUAL))
                .addPoint(0.0, 0.03).addPoint(10.0, 0.05).build();
    }

    /// The fixing of Thursday 29 January 2026 is for a deposit from Monday 2 February, to Monday 4 May, 2 May being a
    /// Saturday.
    @Test
    @DisplayName("A rate fixed two days ahead has the forward of its deposit, and a shift keeps the days")
    void startingAfter() {
        final LocalDate fixed = LocalDate.of(2026, 1, 29);
        final LocalDate start = LocalDate.of(2026, 2, 2);
        final LocalDate end = LocalDate.of(2026, 5, 4);
        final ForwardRatePath own = new ForwardRatePath(INDEX, sloped(), Period.ofMonths(3), SIMPLE,
                fixing(YESTERDAY, 0.05));
        final ForwardRatePath path = own.startingAfter(2, Calendars.TARGET, DateAdjustments.MODIFIED_FOLLOWING);

        assertThat(path.getAtDate(fixed)).isCloseTo(slopedForward(start, end, 0.0), within(ROUNDING));
        assertThat(own.getAtDate(fixed)).isCloseTo(slopedForward(fixed, LocalDate.of(2026, 4, 29), 0.0),
                within(ROUNDING));
        assertThat(path.shifted(UP).getAtDate(fixed)).isCloseTo(slopedForward(start, end, 0.01), within(ROUNDING));
        assertThat(path.getAtDate(YESTERDAY)).isEqualTo(0.05);
        assertThat(path.shifted(UP).getAtDate(YESTERDAY)).isEqualTo(0.05);
        assertThat(path.getFirstProjected()).isEqualTo(TODAY);
        assertThat(path.startingAfter(0, Calendars.TARGET, DateAdjustments.NONE).getAtDate(fixed))
                .isEqualTo(own.getAtDate(fixed));
    }

    @Test
    @DisplayName("Only a term rate starts later, by no fewer than 0 days")
    void startingAfterRefused() {
        final DoubleDateSeries fixings = fixing(YESTERDAY, 0.05);
        final ForwardRatePath term = new ForwardRatePath(INDEX, curve(), Period.ofMonths(3), SIMPLE, fixings);

        assertThatIllegalArgumentException().isThrownBy(() -> term.startingAfter(-1, Calendars.TARGET,
                DateAdjustments.NONE)).withMessageStartingWith("businessDays");
        assertThatNullPointerException().isThrownBy(() -> term.startingAfter(2, null, DateAdjustments.NONE))
                .withMessage("calendar");
        assertThatNullPointerException().isThrownBy(() -> term.startingAfter(2, Calendars.TARGET, null))
                .withMessage("endAdjustment");
        for (final ForwardRatePath path : List.of(ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360,
                fixings, Calendars.TARGET, TODAY), ForwardRatePath.stepped(INDEX, curve(), Period.ofDays(91), SIMPLE,
                fixings, 7, TODAY))) {
            assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> path.startingAfter(2,
                    Calendars.TARGET, DateAdjustments.NONE));
        }
    }

    @Test
    @DisplayName("Today's rate is the fixing once it is published")
    void todayPublished() {
        final ForwardRatePath path = new ForwardRatePath(INDEX, curve(), Period.ofMonths(3), SIMPLE,
                fixing(TODAY, 0.05));

        assertThat(path.getAtDate(TODAY)).isEqualTo(0.05);
        assertThat(path.shifted(UP).getAtDate(TODAY)).isEqualTo(0.05);
    }

    @Test
    @DisplayName("A past fixing that is missing names the index and the date, and is never projected")
    void missingFixing() {
        final DoubleDateSeries old = fixing(LocalDate.of(2026, 1, 13), 0.05);
        final ForwardRatePath term = new ForwardRatePath(INDEX, curve(), Period.ofMonths(3), SIMPLE, old);
        final ForwardRatePath overnight = ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360, old,
                Calendars.WEEKENDS_ONLY, TODAY);
        final ForwardRatePath stepped = ForwardRatePath.stepped(INDEX, curve(), Period.ofDays(91), SIMPLE, old, 0,
                TODAY);

        for (final ForwardRatePath path : new ForwardRatePath[] {term, overnight, stepped, term.shifted(UP),
            overnight.shifted(UP), stepped.shifted(UP)}) {
            assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> path.getAtDate(YESTERDAY))
                    .withMessageContaining("INDEX").withMessageContaining("2026-01-14");
        }
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> new ForwardRatePath(INDEX, curve(),
                Period.ofMonths(3), SIMPLE, old, FRIDAY).getAtDate(TODAY)).withMessageContaining("2026-01-15");
    }

    @Test
    @DisplayName("An overnight forward runs to the next business day, and the weekend has Friday's")
    void overnight() {
        final ForwardRatePath path = ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360,
                fixing(YESTERDAY, 0.05), Calendars.WEEKENDS_ONLY, TODAY);

        assertThat(path.getAtDate(TODAY)).isCloseTo(forward(0.04, 1), within(1e-11));
        assertThat(path.getAtDate(FRIDAY)).isCloseTo(forward(0.04, 3), within(1e-11));
        assertThat(path.getAtDate(FRIDAY.plusDays(2))).isEqualTo(path.getAtDate(FRIDAY));
        assertThat(path.shifted(UP).getAtDate(FRIDAY)).isCloseTo(forward(0.05, 3), within(1e-11));
    }

    @Test
    @DisplayName("The one factor starts after the last fixing, or at the first projected date, and never before")
    void compoundedRates() {
        final CompoundedRates yesterday = overnightTo(YESTERDAY);
        final CompoundedRates today = overnightTo(TODAY);

        assertThat(yesterday.projectedFrom()).isEqualTo(TODAY);
        assertThat(today.projectedFrom()).isEqualTo(FRIDAY);
        assertThat(((CompoundedRates) ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360,
                DoubleDateSeries.builder().build(), Calendars.WEEKENDS_ONLY, FRIDAY.plusDays(1))).projectedFrom())
                .isEqualTo(FRIDAY.plusDays(3));
        assertThat(today.dayCount()).isEqualTo(DayCounts.ACTUAL_360);
        assertThat(today.fixingCalendar()).isEqualTo(Calendars.WEEKENDS_ONLY);
        assertThat(today.compoundFactor(FRIDAY, FRIDAY.plusDays(73))).isCloseTo(Math.exp(0.04 * 73.0 / 365.0),
                within(ROUNDING));
        assertThatIllegalArgumentException().isThrownBy(() -> today.compoundFactor(TODAY, FRIDAY))
                .withMessageContaining("from");
        assertThatIllegalArgumentException().isThrownBy(() -> today.compoundFactor(FRIDAY.plusDays(4), FRIDAY))
                .withMessageContaining("from");
    }

    private static CompoundedRates overnightTo(final LocalDate lastFixing) {
        return (CompoundedRates) ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360,
                fixing(lastFixing, 0.05), Calendars.WEEKENDS_ONLY, TODAY);
    }

    @Test
    @DisplayName("A rate set at auctions holds, does not move while it does, and is then projected")
    void stepped() {
        final LocalDate auction = LocalDate.of(2026, 1, 13);
        final ForwardRatePath path = ForwardRatePath.stepped(INDEX, curve(), Period.ofDays(91), SIMPLE,
                fixing(auction, 0.05), 7, TODAY);

        assertThat(path.getAtDate(YESTERDAY)).isEqualTo(0.05);
        assertThat(path.getAtDate(auction.plusDays(7))).isEqualTo(0.05);
        assertThat(path.shifted(UP).getAtDate(auction.plusDays(7))).isEqualTo(0.05);
        assertThat(path.getAtDate(auction.plusDays(8))).isCloseTo(forward(0.04, 91), within(ROUNDING));
        assertThat(path.shifted(UP).getAtDate(auction.plusDays(8))).isCloseTo(forward(0.05, 91), within(ROUNDING));
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> path.getAtDate(auction.minusDays(1)));
    }

    @Test
    @DisplayName("A tenor of nothing, a first date before the curve's or a negative hold is refused, naming it")
    void refusals() {
        final DoubleDateSeries none = DoubleDateSeries.builder().build();

        assertThatIllegalArgumentException().isThrownBy(() -> new ForwardRatePath(INDEX, curve(), Period.ZERO, SIMPLE,
                none)).withMessageContaining("tenor");
        // A day forwards from 1 January, and two back from 1 February.
        assertThatIllegalArgumentException().isThrownBy(() -> new ForwardRatePath(INDEX, curve(), Period.of(0, 1, -30),
                SIMPLE, none)).withMessageContaining("tenor");
        assertThatIllegalArgumentException().isThrownBy(() -> new ForwardRatePath(INDEX, curve(), Period.ofDays(1),
                SIMPLE, none, YESTERDAY)).withMessageContaining("firstProjected");
        assertThatIllegalArgumentException().isThrownBy(() -> ForwardRatePath.stepped(INDEX, curve(),
                Period.ofDays(1), SIMPLE, none, -1, TODAY)).withMessageContaining("maximumDaysHeld");
    }

    @Test
    @DisplayName("Every library calendar's overnight rate may be on its own business days over 252, as Brazil's is")
    void businessDayCounts() throws IllegalAccessException {
        int calendars = 0;
        for (final Field field : Calendars.class.getFields()) {
            if (field.get(null) instanceof Calendar calendar) {
                calendars++;
                final ForwardRatePath path = ForwardRatePath.overnight(INDEX, curve(), new Bus252DayCount(calendar),
                        fixing(YESTERDAY, 0.05), calendar, TODAY);
                assertThat(((CompoundedRates) path).projectedFrom()).as(field.getName()).isBefore(LocalDate.MAX);
                assertThat(path.getAtDate(TODAY)).as(field.getName()).isPositive();
            }
        }
        assertThat(calendars).isGreaterThan(20);
        // One business day in Brazil, from Thursday to Friday: (e^(0.04/365) - 1)·252.
        assertThat(ForwardRatePath.overnight(INDEX, curve(), DayCounts.BUS_252, fixing(YESTERDAY, 0.05),
                Calendars.BRAZIL, TODAY).getAtDate(TODAY)).isCloseTo(Math.expm1(0.04 / 365.0) * 252.0, within(1e-10));
    }

    @Test
    @DisplayName("A night with no time on the day count has no forward, and the one factor is not offered over it")
    void nightsWithNoTime() {
        final LocalDate thirtieth = LocalDate.of(2026, 7, 30);
        final ForwardRatePath thirty = ForwardRatePath.overnight(INDEX, curve(), DayCounts.THIRTY_E_360,
                fixing(YESTERDAY, 0.05), Calendars.WEEKENDS_ONLY, TODAY);
        // Business days over 252 without weekends, for a rate published every day: none from Saturday to Sunday.
        final ForwardRatePath mismatched = ForwardRatePath.overnight(INDEX, curve(),
                new Bus252DayCount(Calendars.WEEKENDS_ONLY), fixing(YESTERDAY, 0.05), Calendars.NONE, TODAY);

        assertThat(thirty.getAtDate(TODAY)).isCloseTo(forward(0.04, 1), within(1e-11));
        assertThatIllegalArgumentException().isThrownBy(() -> thirty.getAtDate(thirtieth))
                .withMessageContaining("dayCount").withMessageContaining("INDEX");
        assertThatIllegalArgumentException().isThrownBy(() -> mismatched.getAtDate(FRIDAY.plusDays(1)))
                .withMessageContaining("dayCount");
        for (final ForwardRatePath path : List.of(thirty, mismatched, thirty.shifted(UP))) {
            final CompoundedRates rates = (CompoundedRates) path;
            assertThat(rates.projectedFrom()).isEqualTo(LocalDate.MAX);
            assertThatIllegalArgumentException().isThrownBy(() -> rates.compoundFactor(TODAY, FRIDAY));
        }
    }

    /// Actual days over 360, from 2026 on: a caller's own.
    private static final class From2026 implements DayCount {

        @Override
        public String name() {
            return "From 2026";
        }

        @Override
        public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
            if (firstDate.getYear() < 2026) {
                throw new YearNotCoveredException(name(), firstDate.getYear(), new YearRange(2026, 2100));
            }
            return DayCounts.ACTUAL_360.daysBetween(firstDate, secondDate);
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
            return daysBetween(firstDate, secondDate) / 360.0;
        }

        @Override
        public double yearFraction(final LocalDate firstDate, final LocalDate secondDate,
                final LocalDate refPeriodStart, final LocalDate refPeriodEnd) {
            return yearFraction(firstDate, secondDate);
        }
    }

    @Test
    @DisplayName("A day count that covers only later years makes a path, without the one factor")
    void dayCountOfLaterYears() {
        final ForwardRatePath path = ForwardRatePath.overnight(INDEX, curve(), new From2026(),
                fixing(YESTERDAY, 0.05), Calendars.WEEKENDS_ONLY, TODAY);

        assertThat(path.getAtDate(FRIDAY)).isCloseTo(forward(0.04, 3), within(1e-11));
        assertThat(((CompoundedRates) path).projectedFrom()).isEqualTo(LocalDate.MAX);
    }

    @Test
    @DisplayName("A price index does not move with the nominal curve")
    void indexPath() {
        final IndexPath prices = new IndexPath() {
            @Override
            public double getLevel(final YearMonth month) {
                return 100.0;
            }

            @Override
            public YearMonth getLastPublishedMonth() {
                return YearMonth.of(2025, 12);
            }
        };

        assertThat(prices.shifted(UP)).isSameAs(prices);
    }

    @Test
    @DisplayName("A basis that compounds no times a year is refused")
    void compoundsNoTimesAYear() {
        for (final Compounding compounding : List.of(CompoundingMethod.PERIODIC, CompoundingMethod.SIMPLE_FRACTION)) {
            assertThatIllegalArgumentException().isThrownBy(() -> new ForwardRatePath(INDEX, curve(),
                    Period.ofMonths(3), new InterestRateBasis(DayCounts.ACTUAL_360, compounding,
                            Frequency.AT_MATURITY), DoubleDateSeries.empty())).withMessageStartingWith("basis");
        }
        assertThat(new ForwardRatePath(INDEX, curve(), Period.ofMonths(3), new InterestRateBasis(DayCounts.ACTUAL_360,
                CompoundingMethod.SIMPLE, Frequency.AT_MATURITY), DoubleDateSeries.empty()).getAtDate(TODAY))
                .isPositive();
    }

    @Test
    @DisplayName("A forward over days that the day count gives no time is refused, whatever the compounding")
    void forwardWithoutTime() {
        final LocalDate thirtieth = LocalDate.of(2026, 1, 30);
        for (final Compounding compounding : CompoundingMethod.VALUES) {
            final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_E_360, compounding,
                    Frequency.ANNUAL);
            final ForwardRatePath path = new ForwardRatePath(INDEX, curve(), Period.ofDays(1), basis,
                    DoubleDateSeries.empty());
            final ForwardRatePath stepped = ForwardRatePath.stepped(INDEX, curve(), Period.ofDays(1), basis,
                    DoubleDateSeries.empty(), 0, TODAY);

            assertThat(path.getAtDate(thirtieth.minusDays(1))).isPositive();
            assertThatIllegalArgumentException().isThrownBy(() -> path.getAtDate(thirtieth))
                    .withMessageStartingWith("dayCount");
            assertThatIllegalArgumentException().isThrownBy(() -> stepped.getAtDate(thirtieth))
                    .withMessageStartingWith("dayCount");
        }
    }

    @Test
    @DisplayName("An overnight path read night by night is made without asking the calendar for the day after a fixing")
    void overnightAtTheEndOfItsCalendar() {
        // Tokyo's calendar covers the years to 2099.
        final LocalDate last = LocalDate.of(2099, 12, 30);
        final ForwardRatePath path = ForwardRatePath.overnight(INDEX, curve(), DayCounts.THIRTY_E_360,
                fixing(last, 0.05), Calendars.TOKYO, last);

        assertThat(path.getAtDate(last)).isEqualTo(0.05);
        assertThat(((CompoundedRates) path).projectedFrom()).isEqualTo(LocalDate.MAX);
    }
}
