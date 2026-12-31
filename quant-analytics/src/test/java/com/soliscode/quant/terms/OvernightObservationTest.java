/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.CompoundedRates;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

import static com.soliscode.quant.terms.Floaters.ACT_360;
import static com.soliscode.quant.terms.Floaters.INDEX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The daily observations of a floating coupon (F-002 requirements R-10): the figures that the central banks and the
/// exchange publish, the lockout's count, and the one factor of a projected path against the days one by one.
@DisplayName("OvernightObservation")
class OvernightObservationTest {

    /// Sums and products of some ninety doubles near 1.
    private static final double ROUNDING = 1e-13;

    /// Monday to Friday, five rates that no sum of others gives by chance.
    private static final DoubleDateSeries FIVE_RATES = Floaters.percents("2026-03-02 1, 2026-03-03 2, 2026-03-04 4, "
            + "2026-03-05 8, 2026-03-06 16");

    /// TONA for the 61 business days of the Osaka Exchange's example.
    private static final String TONA = """
            2021-09-15 -0.033, 2021-09-16 -0.026, 2021-09-17 -0.022, 2021-09-21 -0.022,
            2021-09-22 -0.021, 2021-09-24 -0.022, 2021-09-27 -0.024, 2021-09-28 -0.025,
            2021-09-29 -0.025, 2021-09-30 -0.049, 2021-10-01 -0.018, 2021-10-04 -0.017,
            2021-10-05 -0.015, 2021-10-06 -0.012, 2021-10-07 -0.009, 2021-10-08 -0.008,
            2021-10-11 -0.021, 2021-10-12 -0.032, 2021-10-13 -0.040, 2021-10-14 -0.052,
            2021-10-15 -0.046, 2021-10-18 -0.039, 2021-10-19 -0.038, 2021-10-20 -0.036,
            2021-10-21 -0.031, 2021-10-22 -0.028, 2021-10-25 -0.027, 2021-10-26 -0.026,
            2021-10-27 -0.027, 2021-10-28 -0.027, 2021-10-29 -0.027, 2021-11-01 -0.029,
            2021-11-02 -0.031, 2021-11-04 -0.033, 2021-11-05 -0.036, 2021-11-08 -0.045,
            2021-11-09 -0.051, 2021-11-10 -0.049, 2021-11-11 -0.047, 2021-11-12 -0.038,
            2021-11-15 -0.030, 2021-11-16 -0.037, 2021-11-17 -0.037, 2021-11-18 -0.038,
            2021-11-19 -0.037, 2021-11-22 -0.038, 2021-11-24 -0.041, 2021-11-25 -0.042,
            2021-11-26 -0.043, 2021-11-29 -0.047, 2021-11-30 -0.048, 2021-12-01 -0.050,
            2021-12-02 -0.050, 2021-12-03 -0.043, 2021-12-06 -0.035, 2021-12-07 -0.028,
            2021-12-08 -0.022, 2021-12-09 -0.015, 2021-12-10 -0.008, 2021-12-13 -0.009,
            2021-12-14 -0.014
            """;

    private static FloatingCouponTerms terms(final OvernightObservation observation, final InterestRateBasis basis) {
        return new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), basis, observation);
    }

    /// The interest on 1 for the period.
    private static double interest(final LocalDate start, final LocalDate end, final FloatingCouponTerms terms,
            final RatePath path) {
        return Floaters.coupon(start, end, terms).getCashAmount(Floaters.scenario(path), 1.0);
    }

    private static OvernightObservation observation(final Averaging averaging, final AccrualDays days,
            final int lookback, final int shift, final int lockout, final boolean beforeSettlement) {
        return new OvernightObservation(averaging, days, lookback, shift, lockout, beforeSettlement,
                Calendars.WEEKENDS_ONLY);
    }

    // The published figures

    @ParameterizedTest(name = "to {0}")
    @CsvSource({"2018-04-03, 1.00005000", "2018-04-04, 1.00010084", "2018-04-05, 1.00014917",
        "2018-04-06, 1.00019779", "2018-04-09, 1.00034365"})
    @DisplayName("SOFR compounds to the SOFR Index (Federal Reserve Bank of New York)")
    void sofrIndex(final LocalDate end, final double index) {
        final RatePath path = Floaters.fixings(Floaters.percents("2018-04-02 1.80, 2018-04-03 1.83, 2018-04-04 1.74, "
                + "2018-04-05 1.75, 2018-04-06 1.75"));

        assertThat(1.0 + interest(LocalDate.of(2018, 4, 2), end, terms(Floaters.COMPOUNDED, ACT_360), path))
                .isCloseTo(index, within(5e-9));
    }

    @Test
    @DisplayName("SOFR averages to the simple interest of the ARRC's User's Guide, and compounds to its product")
    void arrcExample() {
        final RatePath path = Floaters.fixings(Floaters.percents("2019-01-07 2.41, 2019-01-08 2.42, 2019-01-09 2.45, "
                + "2019-01-10 2.43, 2019-01-11 2.41"));
        final LocalDate start = LocalDate.of(2019, 1, 7);
        final LocalDate end = LocalDate.of(2019, 1, 14);

        assertThat(1e6 * interest(start, end, terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 0, 0,
                false), ACT_360), path)).isCloseTo(470.56, within(5e-3));
        // The guide prints a balance of 1,000,470.63, which it rounds each day; the product itself is 470.637.
        assertThat(1e6 * interest(start, end, terms(Floaters.COMPOUNDED, ACT_360), path))
                .isCloseTo(470.637, within(5e-4));
    }

    @Test
    @DisplayName("SONIA compounds from one value of the Bank of England's index to the next")
    void soniaIndex() {
        final RatePath path = Floaters.fixings(Floaters.percents("2020-01-06 0.7124, 2020-01-07 0.7120, "
                + "2020-01-08 0.7124, 2020-01-09 0.7123, 2020-01-10 0.7117"));
        final double interest = interest(LocalDate.of(2020, 1, 6), LocalDate.of(2020, 1, 13),
                terms(Floaters.COMPOUNDED, Floaters.simple(DayCounts.ACTUAL_365_FIXED)), path);

        assertThat(101.14238727 * (1.0 + interest)).isCloseTo(101.15619931, within(1e-8));
        assertThat(interest * 365.0 / 7.0).isCloseTo(0.007121, within(5e-7));
    }

    @Test
    @DisplayName("€STR compounds from one value of the ECB's index to the next, at negative rates")
    void estrIndex() {
        // The ECB's €STR for each TARGET day, series EST.B.EU000A2X2A25.WT of its Data Portal.
        final RatePath path = Floaters.fixings(Floaters.percents("2020-02-11 -0.541, 2020-02-12 -0.541, "
                + "2020-02-13 -0.540, 2020-02-14 -0.538, 2020-02-17 -0.541, 2020-02-18 -0.536, 2020-02-19 -0.538, "
                + "2020-02-20 -0.538, 2020-02-21 -0.539, 2020-02-24 -0.540, 2020-02-25 -0.539, 2020-02-26 -0.539, "
                + "2020-02-27 -0.538"));
        final double interest = interest(LocalDate.of(2020, 2, 11), LocalDate.of(2020, 2, 28),
                terms(OvernightObservation.compounded(Calendars.TARGET), ACT_360), path);

        assertThat(99.80028570 * (1.0 + interest)).isCloseTo(99.77488944, within(1e-8));
        assertThat(interest * 360.0 / 17.0).isCloseTo(-0.0053888, within(5e-8));
    }

    @Test
    @DisplayName("TONA compounds to the final settlement rate of the Osaka Exchange's example, over its holidays")
    void tonaExample() {
        final double interest = interest(LocalDate.of(2021, 9, 15), LocalDate.of(2021, 12, 15),
                terms(OvernightObservation.compounded(Calendars.TOKYO), Floaters.simple(DayCounts.ACTUAL_365_FIXED)),
                Floaters.fixings(Floaters.percents(TONA)));

        assertThat(interest * 365.0 / 91.0).isCloseTo(-0.000305, within(5e-7));
        // The exchange prints -0.03054… before it rounds.
        assertThat(interest * 365.0 / 91.0).isBetween(-0.0003055, -0.0003054);
    }

    @Test
    @DisplayName("A period that starts on a holiday starts with the rate of the business day before it")
    void startOnHoliday() {
        // The exchange's own rule: TONA of Friday 1% for Saturday and Sunday, then 2% for Monday, 365 days.
        final double interest = interest(LocalDate.of(2026, 3, 7), LocalDate.of(2026, 3, 10),
                terms(Floaters.COMPOUNDED, Floaters.simple(DayCounts.ACTUAL_365_FIXED)),
                Floaters.fixings(Floaters.percents("2026-03-06 1, 2026-03-09 2")));

        assertThat(interest).isCloseTo((1.0 + 0.01 * 2.0 / 365.0) * (1.0 + 0.02 / 365.0) - 1.0, within(ROUNDING));
    }

    // Lookback and shift

    @Test
    @DisplayName("A lookback takes an earlier rate with the day's own weight, and a shift the earlier day's weight too")
    void lookbackAndShift() {
        // Friday 6 to Tuesday 10 March: Friday weighs three days and Monday one. One business day back, Thursday
        // weighs one and Friday three.
        final LocalDate start = LocalDate.of(2026, 3, 6);
        final LocalDate end = LocalDate.of(2026, 3, 10);
        final RatePath path = Floaters.fixings(FIVE_RATES);

        assertThat(interest(start, end, terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 1, 0, 0, false),
                ACT_360), path)).isCloseTo((0.08 * 3 + 0.16) / 360.0, within(ROUNDING));
        assertThat(interest(start, end, terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 1, 0, false),
                ACT_360), path)).isCloseTo((0.08 + 0.16 * 3) / 360.0, within(ROUNDING));
        // Both: the shifted days' weights, with the rates of Wednesday and Thursday.
        assertThat(interest(start, end, terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 1, 1, 0, false),
                ACT_360), path)).isCloseTo((0.04 + 0.08 * 3) / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("A lookback from a period's start on a Saturday is counted from the Friday whose rate it has")
    void lookbackFromHoliday() {
        // Saturday 7 to Tuesday 10 March: two days at Friday's rate and one at Monday's, or one business day back, two
        // at Thursday's 8% and one at Friday's 16%.
        final LocalDate start = LocalDate.of(2026, 3, 7);
        final LocalDate end = LocalDate.of(2026, 3, 10);

        assertThat(interest(start, end, terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 1, 0, 0, false),
                ACT_360), Floaters.fixings(FIVE_RATES))).isCloseTo((2 * 0.08 + 0.16) / 360.0, within(ROUNDING));
        assertThat(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 1, 0, 0, false).observedFor(start))
                .isEqualTo(LocalDate.of(2026, 3, 5));
        assertThat(observation(Averaging.SIMPLE, AccrualDays.CALENDAR_DAYS, 1, 0, 0, false).observedFor(start))
                .isEqualTo(LocalDate.of(2026, 3, 6));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"BUSINESS_DAYS, 0.03", "CALENDAR_DAYS, 0.02"})
    @DisplayName("A shifted period with days but no time on 30E/360 takes the rate its lockout holds")
    void shiftedPeriodWithNoTime(final AccrualDays days, final double held) {
        // Friday 31 July to Monday 3 August is 3 days on 30E/360, and one business day back, 30 to 31 July, is none.
        // By business day the locked 30th takes the 29th's rate. By calendar day it is a first day, and takes the rate
        // held by the lockout before it, on the 29th: the 28th's.
        final double interest = interest(LocalDate.of(2026, 7, 31), LocalDate.of(2026, 8, 3),
                terms(observation(Averaging.SIMPLE, days, 0, 1, 1, false), Floaters.simple(DayCounts.THIRTY_E_360)),
                Floaters.fixings(Floaters.percents("2026-07-28 2, 2026-07-29 3, 2026-07-30 4")));

        assertThat(interest).isCloseTo(held * 3.0 / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("A shift that leaves the observed period no days gives the rate of its one date")
    void emptyShiftedPeriod() {
        // From Saturday to a settlement on Monday, two business days back, is Thursday to Thursday.
        final InterestPayment coupon = Floaters.coupon(LocalDate.of(2026, 3, 7), LocalDate.of(2026, 4, 7),
                terms(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 0, 2, 0, false), ACT_360));

        assertThat(coupon.accruedInterest(Floaters.scenario(Floaters.fixings(FIVE_RATES)), LocalDate.of(2026, 3, 9),
                100.0)).isCloseTo(8.0 * 2 / 360.0, within(ROUNDING));
        // A lookback of one day beside the shift goes on to Wednesday.
        assertThat(Floaters.coupon(LocalDate.of(2026, 3, 7), LocalDate.of(2026, 4, 7),
                terms(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 1, 2, 0, false), ACT_360))
                .accruedInterest(Floaters.scenario(Floaters.fixings(FIVE_RATES)), LocalDate.of(2026, 3, 9), 100.0))
                .isCloseTo(4.0 * 2 / 360.0, within(ROUNDING));
    }

    @ParameterizedTest(name = "{0}, lockout {1}, before settlement {2}")
    @CsvSource({"BUSINESS_DAYS, 2, true, 2", "CALENDAR_DAYS, 2, true, 2", "BUSINESS_DAYS, 1, false, 16",
        "CALENDAR_DAYS, 1, false, 4"})
    @DisplayName("A shift that leaves the days before settlement one date gives the rate a lockout holds for it")
    void emptyShiftedPeriodLocked(final AccrualDays days, final int lockout, final boolean beforeSettlement,
            final double percent) {
        // From Saturday to a settlement on Monday, one business day back, is Friday to Friday, at 16%. Two days locked
        // before settlement are Wednesday and Thursday, and hold Tuesday's 2%. A lockout at the periods' ends alone
        // does not reach the Friday by business day; by calendar day the first day takes the rate held before it.
        final InterestPayment coupon = Floaters.coupon(LocalDate.of(2026, 3, 7), LocalDate.of(2026, 4, 7),
                terms(observation(Averaging.SIMPLE, days, 0, 1, lockout, beforeSettlement), ACT_360));

        assertThat(coupon.accruedInterest(Floaters.scenario(Floaters.fixings(FIVE_RATES)), LocalDate.of(2026, 3, 9),
                100.0)).isCloseTo(percent * 2 / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("A shift that leaves a whole period one date gives the rate its lockout holds")
    void emptyShiftedWholePeriodLocked() {
        // Friday to Friday again: Thursday is locked, and holds Wednesday's 4%.
        assertThat(interest(LocalDate.of(2026, 3, 7), LocalDate.of(2026, 3, 9), terms(observation(Averaging.SIMPLE,
                AccrualDays.BUSINESS_DAYS, 0, 1, 1, false), ACT_360), Floaters.fixings(FIVE_RATES)))
                .isCloseTo(0.04 * 2 / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("A rate for each calendar day asks nothing of a calendar that ends before the period")
    void calendarDaysPastTheCalendar() {
        final OvernightObservation daily = new OvernightObservation(Averaging.SIMPLE, AccrualDays.CALENDAR_DAYS, 0, 0,
                0, false, Calendars.TARGET);

        assertThat(interest(LocalDate.of(2300, 1, 15), LocalDate.of(2300, 4, 15), terms(daily, ACT_360),
                new ConstantRatePath(0.04, ACT_360, 0.25))).isCloseTo(0.04 * 90 / 360.0, within(ROUNDING));
    }

    // The lockout

    @ParameterizedTest(name = "lockout {0}")
    @CsvSource({"0, 31", "1, 23", "2, 15"})
    @DisplayName("The lockout is the number of business days whose own rate is not used")
    void lockoutCount(final int lockout, final double sumOfPercents) {
        // Monday to Saturday is five days of one day each: 1+2+4+8+16, then 1+2+4+8+8, then 1+2+4+4+4.
        final double interest = interest(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 7),
                terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 0, lockout, false), ACT_360),
                Floaters.fixings(FIVE_RATES));

        assertThat(interest).isCloseTo(sumOfPercents / 100.0 / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("By calendar day, a lockout before a Thursday leaves Saturday to Wednesday on Friday's rate")
    void treasuryLockoutByCalendarDay() {
        // Auctions on Friday 6, Monday 9 and Tuesday 10 March 2026 take effect on the 7th, 10th and 11th. The payment
        // is on Thursday 12, so Tuesday and Wednesday are locked at the rate in effect on Monday.
        final RatePath path = Floaters.fixings(daily(LocalDate.of(2026, 2, 27), LocalDate.of(2026, 3, 13),
                "2026-02-27 1, 2026-03-07 2, 2026-03-10 4, 2026-03-11 8"));

        // Thursday 5 and Friday 6 at 1%, five days at 2%.
        assertThat(interest(LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 12), terms(Floaters.TREASURY, ACT_360),
                path)).isCloseTo((2 * 0.01 + 5 * 0.02) / 360.0, within(ROUNDING));
        // The next period starts on the payment date at the rate still held, and then takes the last one set.
        assertThat(interest(LocalDate.of(2026, 3, 12), LocalDate.of(2026, 3, 14), terms(Floaters.TREASURY, ACT_360),
                path)).isCloseTo((0.02 + 0.08) / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("By calendar day, a rate that takes effect on a holiday outside the lockout applies on it")
    void rateEffectiveOnHoliday() {
        // Veterans Day is Wednesday 11 November 2026: the auction is on Tuesday the 10th, and its rate takes effect on
        // the holiday.
        final RatePath path = Floaters.fixings(daily(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 30),
                "2026-11-02 1, 2026-11-11 2"));

        // 9 and 10 November at 1%, 11 to 19 November at 2%.
        assertThat(interest(LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 20), terms(Floaters.TREASURY, ACT_360),
                path)).isCloseTo((2 * 0.01 + 9 * 0.02) / 360.0, within(ROUNDING));
    }

    @Test
    @DisplayName("Accrued interest leaves out the lockout before settlement only where the terms say so")
    void lockoutBeforeSettlement() {
        // To Friday 6 March, four days: 1, 2, 4 and 8, or with Wednesday and Thursday held at Tuesday's 2.
        final LocalDate start = LocalDate.of(2026, 3, 2);
        final LocalDate settle = LocalDate.of(2026, 3, 6);
        final RatePath path = Floaters.fixings(FIVE_RATES);

        assertThat(accrued(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 0, 2, false), start, settle,
                path)).isCloseTo(15.0 / 360.0, within(ROUNDING * 100));
        assertThat(accrued(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 0, 2, true), start, settle,
                path)).isCloseTo(7.0 / 360.0, within(ROUNDING * 100));
    }

    @Test
    @DisplayName("Accrued interest inside the lockout at the period's end takes the rate held there")
    void settlementInsideLockout() {
        // The period ends on Saturday 7 March, with Thursday and Friday held at Wednesday's 4.
        final InterestPayment coupon = Floaters.coupon(LocalDate.of(2026, 3, 2), LocalDate.of(2026, 3, 7),
                terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 0, 2, false), ACT_360));

        assertThat(coupon.accruedInterest(Floaters.scenario(Floaters.fixings(FIVE_RATES)), LocalDate.of(2026, 3, 6),
                100.0)).isCloseTo((1 + 2 + 4 + 4) / 360.0, within(ROUNDING * 100));
    }

    @Test
    @DisplayName("The rate for settlement is the day's, moved by the shift and the lookback, or held by a lockout")
    void observedForSettlement() {
        final LocalDate monday = LocalDate.of(2026, 3, 9);

        assertThat(Floaters.COMPOUNDED.observedFor(LocalDate.of(2026, 3, 8))).isEqualTo(LocalDate.of(2026, 3, 6));
        assertThat(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 2, 1, 0, false).observedFor(monday))
                .isEqualTo(LocalDate.of(2026, 3, 4));
        assertThat(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 2, 1, 1, false).lastObserved(monday))
                .isEqualTo(monday);
        // Locked: Thursday and Friday. Their rate is Wednesday's.
        assertThat(Floaters.TREASURY.observedFor(monday)).isEqualTo(LocalDate.of(2026, 3, 4));
        assertThat(Floaters.TREASURY.lastObserved(monday)).isEqualTo(LocalDate.of(2026, 3, 4));
    }

    // The one factor of a projected path

    @ParameterizedTest(name = "to {0}, fixed to {1}, shift {2}, bump {3}")
    @CsvSource({"2026-04-15, 2026-01-14, 0, 0", "2026-04-15, 2026-01-15, 0, 0", "2026-04-15, 2026-01-15, 0, 0.0025",
        "2026-04-15, 2026-01-14, 0, 0.0025", "2026-04-18, 2026-01-15, 0, 0", "2026-04-19, 2026-01-14, 0, -0.0025",
        "2026-04-15, 2026-01-15, 2, 0", "2026-04-18, 2026-01-14, 2, 0.0025"})
    @DisplayName("The days one by one and the one factor give the same coupon")
    void routesAgree(final LocalDate end, final LocalDate lastFixing, final int shift, final double bump) {
        final LocalDate start = LocalDate.of(2026, 1, 10);
        final LocalDate today = LocalDate.of(2026, 1, 15);
        final ForwardRatePath path = overnight(today, lastFixing, Calendars.WEEKENDS_ONLY)
                .shifted(CurveShift.parallel(bump));
        final FloatingCouponTerms terms = terms(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 0, shift,
                0, false), ACT_360);
        final CountingRates byDay = new CountingRates(path);
        final double daily = interest(start, end, terms, byDay);

        final CountingFactors atOnce = new CountingFactors(path);

        assertThat(interest(start, end, terms, path)).isCloseTo(daily, within(1e-12));
        assertThat(byDay.reads()).isGreaterThan(60);
        assertThat(interest(start, end, terms, atOnce)).isCloseTo(daily, within(1e-12));
        // The days before today, or today's fixing, and at most the last business day are read one by one.
        assertThat(atOnce.reads()).isLessThan(10);
    }

    @Test
    @DisplayName("A lookback, a daily limit, another day count or another calendar takes the days one by one")
    void routesThatNeedTheDays() {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final LocalDate end = LocalDate.of(2026, 4, 15);
        final ForwardRatePath path = overnight(start, LocalDate.of(2026, 1, 14), Calendars.WEEKENDS_ONLY);
        final IndexedRate floored = IndexedRate.of(INDEX, 0.0).withLimits(Optional.empty(), Optional.of(0.031),
                LimitLevel.INDEX_DAILY);

        for (final FloatingCouponTerms terms : new FloatingCouponTerms[] {
            terms(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 2, 0, 0, false), ACT_360),
            terms(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 2, 2, 0, false), ACT_360),
            terms(observation(Averaging.COMPOUNDED, AccrualDays.BUSINESS_DAYS, 0, 0, 1, false), ACT_360),
            terms(observation(Averaging.SIMPLE, AccrualDays.BUSINESS_DAYS, 0, 0, 0, false), ACT_360),
            terms(Floaters.COMPOUNDED, Floaters.simple(DayCounts.ACTUAL_365_FIXED)),
            terms(OvernightObservation.compounded(Calendars.US_FEDERAL_RESERVE), ACT_360),
            new FloatingCouponTerms(floored, ACT_360, Floaters.COMPOUNDED)}) {
            assertThat(interest(start, end, terms, path)).as("%s", terms)
                    .isCloseTo(interest(start, end, terms, new CountingRates(path)), within(1e-12));
        }
        // The floor is above some of the forwards, so it is worth something.
        assertThat(interest(start, end, new FloatingCouponTerms(floored, ACT_360, Floaters.COMPOUNDED), path))
                .isGreaterThan(interest(start, end, terms(Floaters.COMPOUNDED, ACT_360), path) + 1e-6);
    }

    @Test
    @DisplayName("Daily rates that take the notional below zero are refused, though two of them multiply to a plus")
    void dailyRateOutsideTheDomain() {
        // -720 a year is -2 a day on Actual/360: a factor of -1 each day, and of 1 over the two.
        final RatePath path = Floaters.fixings(Floaters.percents("2026-03-02 -72000, 2026-03-03 -72000"));

        assertThatIllegalArgumentException().isThrownBy(() -> interest(LocalDate.of(2026, 3, 2),
                LocalDate.of(2026, 3, 4), terms(Floaters.COMPOUNDED, ACT_360), path))
                .withMessageContaining("rate: -720.0 for 2026-03-02").withMessageContaining("INDEX");
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Averaging.class)
    @DisplayName("A rate at a daily cap of zero pays nothing where the days of a 30/360 period do not add up to it")
    void dailyLimitOnThirty360(final Averaging averaging) {
        // From the 29th to the 31st of January is 2 days on US 30/360, and the days in it count 1 and 0. The index of
        // 2% plus 1% is capped at 0 on both.
        final IndexedRate capped = IndexedRate.of(INDEX, 0.01).withLimits(Optional.of(0.0), Optional.empty(),
                LimitLevel.RATE_DAILY);
        final FloatingCouponTerms coupon = new FloatingCouponTerms(capped, Floaters.simple(DayCounts.THIRTY_360_ISDA),
                observation(averaging, AccrualDays.CALENDAR_DAYS, 0, 0, 0, false));

        assertThat(interest(LocalDate.of(2026, 1, 29), LocalDate.of(2026, 1, 31), coupon,
                Floaters.fixings(Floaters.percents("2026-01-29 2, 2026-01-30 2")))).isCloseTo(0.0, within(ROUNDING));
    }

    @Test
    @DisplayName("A negative number of days is refused, naming it")
    void refusals() {
        assertThatIllegalArgumentException().isThrownBy(() -> observation(Averaging.SIMPLE,
                AccrualDays.BUSINESS_DAYS, -1, 0, 0, false)).withMessageContaining("lookback");
        assertThatIllegalArgumentException().isThrownBy(() -> observation(Averaging.SIMPLE,
                AccrualDays.BUSINESS_DAYS, 0, -1, 0, false)).withMessageContaining("observationShift");
        assertThatIllegalArgumentException().isThrownBy(() -> observation(Averaging.SIMPLE,
                AccrualDays.BUSINESS_DAYS, 0, 0, -1, false)).withMessageContaining("lockout");
    }

    private static double accrued(final OvernightObservation observation, final LocalDate start,
            final LocalDate settle, final RatePath path) {
        return Floaters.coupon(start, start.plusMonths(1), terms(observation, ACT_360))
                .accruedInterest(Floaters.scenario(path), settle, 100.0);
    }

    /// A rate for every day of a range, each holding until the next is set.
    private static DoubleDateSeries daily(final LocalDate from, final LocalDate to, final String effective) {
        final DoubleDateSeries set = Floaters.percents(effective);
        final DoubleDateSeries.Builder days = DoubleDateSeries.builder();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            days.add(day, set.stepValue(day));
        }
        return days.build();
    }

    /// An overnight path on a sloped curve, with fixings of 3% to 3.1% for each weekday up to one.
    private static ForwardRatePath overnight(final LocalDate today, final LocalDate lastFixing,
            final Calendar calendar) {
        final DoubleDateSeries.Builder fixings = DoubleDateSeries.builder();
        int day = 0;
        for (LocalDate date = LocalDate.of(2026, 1, 5); !date.isAfter(lastFixing); date = date.plusDays(1)) {
            if (calendar.isBusinessDay(date)) {
                fixings.add(date, 0.03 + 0.0001 * day++);
            }
        }
        final ZeroRateCurve curve = Floaters.curve(today, 0.03, 0.06);
        return ForwardRatePath.overnight(INDEX, curve, DayCounts.ACTUAL_360, fixings.build(), calendar, today);
    }

    /// A path that hides all but the rates of another, and counts how many are read.
    private static class CountingRates implements RatePath {

        private final RatePath path;
        private int reads;

        CountingRates(final RatePath pathArg) {
            this.path = pathArg;
        }

        int reads() {
            return reads;
        }

        @Override
        public Double getAtDate(final LocalDate date) {
            reads++;
            return path.getAtDate(date);
        }

        @Override
        public boolean isConstant() {
            return false;
        }

        @Override
        public FixedRate getRateAtDate(final LocalDate date) {
            return path.getRateAtDate(date);
        }

        @Override
        public FixedRate getRateAtYears(final double years) {
            return path.getRateAtYears(years);
        }

        @Override
        public InterestRateBasis getBasis() {
            return path.getBasis();
        }
    }

    /// The same, for a path that compounds many days at once.
    private static final class CountingFactors extends CountingRates implements CompoundedRates {

        private final CompoundedRates factors;

        CountingFactors(final ForwardRatePath pathArg) {
            super(pathArg);
            this.factors = (CompoundedRates) pathArg;
        }

        @Override
        public LocalDate projectedFrom() {
            return factors.projectedFrom();
        }

        @Override
        public DayCount dayCount() {
            return factors.dayCount();
        }

        @Override
        public Calendar fixingCalendar() {
            return factors.fixingCalendar();
        }

        @Override
        public double compoundFactor(final LocalDate from, final LocalDate to) {
            return factors.compoundFactor(from, to);
        }
    }
}
