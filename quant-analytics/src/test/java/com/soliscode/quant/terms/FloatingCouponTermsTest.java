/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.terms.Floaters.ACT_360;
import static com.soliscode.quant.terms.Floaters.INDEX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// A floating coupon's rate: its limits at each level, and the observations that read a rate once or at resets
/// (F-002 requirements R-10, R-11). The figures are worked by hand in each test.
@DisplayName("FloatingCouponTerms")
class FloatingCouponTermsTest {

    private static final double ROUNDING = 1e-14;
    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    /// -2% for Monday and 4% for Tuesday.
    private static final RatePath TWO_DAYS = Floaters.fixings(Floaters.percents("2026-03-02 -2, 2026-03-03 4"));
    private static final OvernightObservation AVERAGE = new OvernightObservation(Averaging.SIMPLE,
            AccrualDays.BUSINESS_DAYS, 0, 0, 0, false, Calendars.WEEKENDS_ONLY);

    private static double rate(final IndexedRate rate) {
        return Floaters.coupon(MONDAY, MONDAY.plusDays(2), new FloatingCouponTerms(rate, ACT_360, AVERAGE))
                .getCashAmount(Floaters.scenario(TWO_DAYS), 1.0) * 360.0 / 2.0;
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"INDEX_DAILY, 0.03", "RATE_DAILY, 0.025", "PERIOD_RATE, 0.02", "COUPON, 0.02"})
    @DisplayName("A floor of 0% on a rate of -2% and then 4%, plus 1%, at each level")
    void floorAtEachLevel(final LimitLevel level, final double expected) {
        // The index floored: (0 + 4)/2 + 1. The rate floored: (0 + 5)/2. The period: (-2 + 4)/2 + 1, above the floor.
        assertThat(rate(IndexedRate.of(INDEX, 0.01).withLimits(Optional.empty(), Optional.of(0.0), level)))
                .isCloseTo(expected, within(ROUNDING));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"INDEX_DAILY, 0.005", "RATE_DAILY, 0.0", "PERIOD_RATE, 0.01", "COUPON, 0.01"})
    @DisplayName("A cap of 1% on the same rate, at each level")
    void capAtEachLevel(final LimitLevel level, final double expected) {
        // The index capped: (-2 + 1)/2 + 1. The rate capped: (-1 + 1)/2. The period: 2, capped at 1.
        assertThat(rate(IndexedRate.of(INDEX, 0.01).withLimits(Optional.of(0.01), Optional.empty(), level)))
                .isCloseTo(expected, within(ROUNDING));
    }

    @Test
    @DisplayName("An inverse floater is limited on its rate, not the other way about on its index")
    void inverseFloater() {
        // 3% less the index: 5% and -1%, floored each day at 0% and capped at 4%.
        final IndexedRate inverse = IndexedRate.of(INDEX, 0.03).withMultiplier(-1.0)
                .withLimits(Optional.of(0.04), Optional.of(0.0), LimitLevel.RATE_DAILY);

        assertThat(rate(inverse)).isCloseTo(0.02, within(ROUNDING));
    }

    @Test
    @DisplayName("A coupon floored at zero pays nothing, and one of a negative notional is not paid for")
    void couponFloor() {
        final IndexedRate rate = IndexedRate.of(INDEX, -0.02).withLimits(Optional.empty(), Optional.of(0.0),
                LimitLevel.COUPON);
        final InterestPayment coupon = Floaters.coupon(MONDAY, MONDAY.plusDays(2), new FloatingCouponTerms(rate,
                ACT_360, AVERAGE));

        assertThat(coupon.getCashAmount(Floaters.scenario(TWO_DAYS), 100.0)).isZero();
        assertThat(coupon.getCashAmount(Floaters.scenario(TWO_DAYS), -100.0)).isZero();
        assertThat(coupon.isLimited()).isTrue();
        assertThat(LimitLevel.COUPON.isDaily()).isFalse();
    }

    @Test
    @DisplayName("A term rate is read the lag's business days before the period's start or its end")
    void termRate() {
        // Two business days before Monday 2 March is Thursday 26 February, and before Thursday 4 June, Tuesday 2 June.
        final RatePath path = Floaters.fixings(Floaters.percents("2026-02-26 2, 2026-06-02 3"));
        final LocalDate end = LocalDate.of(2026, 6, 4);

        for (final FixingTime time : FixingTime.values()) {
            final InterestPayment coupon = Floaters.coupon(MONDAY, end, new FloatingCouponTerms(
                    IndexedRate.of(INDEX, 0.001), ACT_360, new TermRateObservation(2, Calendars.WEEKENDS_ONLY, time)));
            final double rate = time == FixingTime.IN_ADVANCE ? 0.021 : 0.031;
            // 94 days; and 10 of them by 12 March at the same rate.
            assertThat(coupon.getCashAmount(Floaters.scenario(path), 100.0))
                    .isCloseTo(100.0 * rate * 94.0 / 360.0, within(1e-12));
            assertThat(coupon.accruedInterest(Floaters.scenario(path), LocalDate.of(2026, 3, 12), 100.0))
                    .isCloseTo(100.0 * rate * 10.0 / 360.0, within(1e-12));
        }
        assertThat(new TermRateObservation(0, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE)
                .observedFor(LocalDate.of(2026, 3, 8))).isEqualTo(LocalDate.of(2026, 3, 6));
    }

    @Test
    @DisplayName("Italy's CCTeu: 6-month EURIBOR plus 1.1% on Actual/360, the coupon not negative")
    void cctEu() {
        // EURIBOR of -1.5% takes the rate to -0.4%, and the Ministry's rule to a coupon of nothing.
        final IndexedRate rate = IndexedRate.of(INDEX, 0.011).withLimits(Optional.empty(), Optional.of(0.0),
                LimitLevel.COUPON);
        final FloatingCouponTerms terms = new FloatingCouponTerms(rate, ACT_360, new TermRateObservation(2,
                Calendars.TARGET, FixingTime.IN_ADVANCE));
        final InterestPayment coupon = Floaters.coupon(LocalDate.of(2026, 4, 15), LocalDate.of(2026, 10, 15), terms);

        assertThat(coupon.getCashAmount(Floaters.scenario(Floaters.fixings(Floaters.percents("2026-04-13 -1.5"))),
                100.0)).isZero();
        // 183 days at 3.344%.
        assertThat(coupon.getCashAmount(Floaters.scenario(Floaters.fixings(Floaters.percents("2026-04-13 2.244"))),
                100.0)).isCloseTo(100.0 * 0.03344 * 183.0 / 360.0, within(1e-12));
    }

    @Test
    @DisplayName("Resets averaged over a period give today's FloatingCoupon, limits at RATE_DAILY included")
    void resetAverage() {
        final RatePath path = Floaters.fixings(Floaters.percents("2026-01-15 1, 2026-02-15 3, 2026-03-15 6"));
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final LocalDate end = LocalDate.of(2026, 4, 15);
        final FloatingCoupon today = new FloatingCoupon(new FloatingRate(INDEX.getKey(), 1.5, 0.001, ACT_360,
                Frequency.MONTHLY, Optional.of(0.05), Optional.of(0.02)), new SchedulePeriod(start, end, start, end,
                start, end, PeriodLength.REGULAR));
        final InterestPayment coupon = Floaters.coupon(start, end, new FloatingCouponTerms(new IndexedRate(INDEX, 1.5,
                0.001, Optional.of(0.05), Optional.of(0.02), LimitLevel.RATE_DAILY), ACT_360,
                new ResetAverageObservation(Frequency.MONTHLY)));

        // By hand: 31 days at the floor of 2%, 28 at 4.6%, 31 at the cap of 5%.
        final double expected = 100.0 * (31 * 0.02 + 28 * 0.046 + 31 * 0.05) / 360.0;
        assertThat(coupon.getCashAmount(Floaters.scenario(path), 100.0)).isCloseTo(expected, within(1e-12));
        assertThat(today.getCashAmount(Floaters.scenario(path), 100.0)).isCloseTo(expected, within(1e-12));
        assertThat(today.isLimited()).isTrue();
        final RateObservation observation = new ResetAverageObservation(Frequency.MONTHLY);
        assertThat(observation.observedFor(start)).isEqualTo(start);
        assertThat(observation.lastObserved(start)).isEqualTo(start);
    }

    @Test
    @DisplayName("No interest accrues on the first day or after the last, and the index is not read for it")
    void nothingAccrued() {
        final InterestPayment coupon = Floaters.coupon(MONDAY, MONDAY.plusDays(2), new FloatingCouponTerms(
                IndexedRate.of(INDEX, 0.0), ACT_360, AVERAGE));
        final Scenario nothing = Floaters.scenario(Floaters.fixings(Floaters.percents("2020-01-01 1")));

        assertThat(coupon.accruedInterest(nothing, MONDAY, 100.0)).isZero();
        assertThat(coupon.accruedInterest(nothing, MONDAY.plusDays(3), 100.0)).isZero();
    }

    @Test
    @DisplayName("The coupon names its index and its dates, and is not certain")
    void parts() {
        final FloatingCouponTerms terms = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360, AVERAGE);
        final InterestPayment coupon = Floaters.coupon(MONDAY, LocalDate.of(2026, 3, 7), terms);

        assertThat(coupon.isCertain()).isFalse();
        assertThat(coupon.isLimited()).isFalse();
        assertThat(coupon.getScenarioSymbols()).isEqualTo(List.of(INDEX));
        assertThat(coupon.getScheduledDate()).isEqualTo(LocalDate.of(2026, 3, 7));
        assertThat(coupon.getDate()).isEqualTo(LocalDate.of(2026, 3, 9));
        assertThat(coupon.hasExCouponDate()).isFalse();
        assertThat(coupon.getExCouponDate()).isEqualTo(coupon.getAccrualEndDate());
        assertThat(terms.rateBasis()).contains(ACT_360);
    }

    @Test
    @DisplayName("A rate that takes the notional to nothing or beyond is refused, naming it, paid or accrued")
    void rateOutsideTheDomain() {
        // Ten times an index of -20% is -200% a year: over two years compounded annually, (1 - 2)² - 1 is 0.
        final InterestRateBasis annual = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);
        final LocalDate end = MONDAY.plusDays(730);
        final SchedulePeriod period = new SchedulePeriod(MONDAY, end, MONDAY, end, PeriodLength.REGULAR);
        final InterestPayment coupon = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0).withMultiplier(10.0), annual,
                new TermRateObservation(0, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE)).coupon(new CouponPeriod(
                period, period, Optional.empty(), List.of(MONDAY, end), true, true));
        final Scenario scenario = Floaters.scenario(Floaters.fixings(Floaters.percents("2026-03-02 -20")));

        assertThatIllegalArgumentException().isThrownBy(() -> coupon.getCashAmount(scenario, 100.0))
                .withMessageContaining("rate: -2.0").withMessageContaining("INDEX");
        assertThatIllegalArgumentException().isThrownBy(() -> coupon.accruedInterest(scenario,
                MONDAY.plusDays(400), 100.0)).withMessageContaining("rate: -2.0");
    }

    @Test
    @DisplayName("Two dates with no time between them on 30E/360 accrue nothing, however the index is observed")
    void noTimeElapsed() {
        final LocalDate start = LocalDate.of(2026, 1, 30);
        final Scenario scenario = Floaters.scenario(Floaters.fixings(Floaters.percents("2026-01-30 5")));

        for (final RateObservation observation : List.of(AVERAGE, Floaters.COMPOUNDED,
                new ResetAverageObservation(Frequency.QUARTERLY))) {
            final FloatingCouponTerms terms = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0),
                    Floaters.simple(DayCounts.THIRTY_E_360), observation);
            assertThat(Floaters.coupon(start, start.plusMonths(3), terms).accruedInterest(scenario,
                    start.plusDays(1), 100.0)).isZero();
            assertThat(Floaters.coupon(start, start.plusDays(1), terms).getCashAmount(scenario, 100.0)).isZero();
        }
    }

    @Test
    @DisplayName("Terms that make no floating rate are refused, naming the part")
    void refusals() {
        final IndexedRate rate = IndexedRate.of(INDEX, 0.0);

        assertThatIllegalArgumentException().isThrownBy(() -> rate.withMultiplier(0.0))
                .withMessageContaining("multiplier");
        assertThatIllegalArgumentException().isThrownBy(() -> IndexedRate.of(INDEX, Double.NaN))
                .withMessageContaining("spread");
        assertThatIllegalArgumentException().isThrownBy(() -> rate.withLimits(Optional.of(0.01), Optional.of(0.02),
                LimitLevel.PERIOD_RATE)).withMessageContaining("cap");
        assertThatIllegalArgumentException().isThrownBy(() -> rate.withLimits(Optional.empty(),
                Optional.of(Double.POSITIVE_INFINITY), LimitLevel.PERIOD_RATE)).withMessageContaining("floor");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermRateObservation(-1, Calendars.WEEKENDS_ONLY,
                FixingTime.IN_ADVANCE)).withMessageContaining("fixingLag");
        assertThatIllegalArgumentException().isThrownBy(() -> new ResetAverageObservation(Frequency.AT_MATURITY))
                .withMessageContaining("reset");
        assertThatIllegalArgumentException().isThrownBy(() -> new FloatingCouponTerms(rate, new InterestRateBasis(
                DayCounts.ACTUAL_360, CompoundingMethod.PERIODIC, Frequency.AT_MATURITY), AVERAGE))
                .withMessageContaining("basis");
    }
}
