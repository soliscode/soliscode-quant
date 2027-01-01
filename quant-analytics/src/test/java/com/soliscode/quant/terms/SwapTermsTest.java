/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.Swaps;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.SwapMarkets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The terms of a swap, and what its par rate asks of a leg's parts (F-002 requirements R-05 and R-39, design section
/// 8.2).
@DisplayName("SwapTerms")
class SwapTermsTest {

    private static final LocalDate START = Swaps.START;
    private static final LocalDate MATURITY = START.plusYears(1);
    private static final Leg PAY = Swaps.oneYear(Side.PAY, Swaps.fixed(0.04));
    private static final Leg RECEIVE = Swaps.oneYear(Side.RECEIVE, Swaps.floating(Floaters.INDEX, 0.0));

    private static void assertRefused(final String part, final Market market, final Leg... legs) {
        assertThatIllegalArgumentException().isThrownBy(() -> SwapTerms.of(market, legs)).withMessageStartingWith(part);
    }

    @Test
    @DisplayName("The legs are kept in their order, on the market's calendar, and cannot be changed")
    void parts() {
        final List<Leg> legs = new ArrayList<>(List.of(PAY, RECEIVE));
        final SwapTerms terms = new SwapTerms(Swaps.MARKET, legs, Calendars.LONDON);
        legs.clear();

        assertThat(terms.legs()).containsExactly(PAY, RECEIVE);
        assertThat(terms.settlementCalendar()).isEqualTo(Calendars.LONDON);
        assertThat(SwapTerms.of(Swaps.MARKET, PAY, RECEIVE).settlementCalendar()).isEqualTo(Calendars.NONE);
        assertThat(terms.currency()).isEqualTo(Swaps.MARKET.getCurrency());
    }

    @Test
    @DisplayName("Fewer than two legs, or none on a side, are refused")
    void sides() {
        assertRefused("legs", Swaps.MARKET, PAY);
        assertRefused("legs", Swaps.MARKET);
        assertRefused("legs", Swaps.MARKET, PAY, PAY);
        assertRefused("legs", Swaps.MARKET, RECEIVE, RECEIVE);
    }

    @Test
    @DisplayName("A leg in another currency, indexed, perpetual or with an ex-coupon rule is refused, naming the part")
    void legs() {
        final ExCouponRule rule = ExCouponRule.builder().setCount(7, ExCouponRule.DayKind.BUSINESS_DAYS)
                .setAnchor(ExCouponRule.Anchor.PAYMENT_DATE).setCalendar(Calendars.LONDON)
                .setFirstWithout(ExCouponRule.FirstWithout.NEXT_DAY).build();

        assertRefused("currency", SwapMarkets.GBP, PAY, RECEIVE);
        assertRefused("indexation", Swaps.MARKET, RECEIVE, PAY.toBuilder().setPrincipal(BulletPrincipal.AT_PAR)
                .setIndexation(Linkers.flat()).build());
        assertRefused("maturity", Swaps.MARKET, RECEIVE, PAY.toBuilder().setPrincipal(BulletPrincipal.AT_PAR)
                .setMaturity(Maturity.perpetual()).build());
        assertRefused("exCoupon", Swaps.MARKET, RECEIVE, Swaps.leg(Side.PAY, START, MATURITY, Swaps.fixed(0.04),
                Swaps.every(Period.ofYears(1)).setExCoupon(rule)));
    }

    @Test
    @DisplayName("Nulls are refused, by name")
    void nulls() {
        assertThatNullPointerException().isThrownBy(() -> new SwapTerms(null, List.of(PAY, RECEIVE), Calendars.NONE))
                .withMessage("market");
        assertThatNullPointerException().isThrownBy(() -> new SwapTerms(Swaps.MARKET, null, Calendars.NONE))
                .withMessage("legs");
        assertThatNullPointerException().isThrownBy(() -> new SwapTerms(Swaps.MARKET, List.of(PAY, RECEIVE), null))
                .withMessage("settlementCalendar");
        assertThatNullPointerException().isThrownBy(() -> SwapTerms.of(null, PAY, RECEIVE)).withMessage("market");
    }

    @Test
    @DisplayName("A fixed coupon at another rate has it in every period, and is linear in it with simple interest")
    void fixedCoupon() {
        final FixedCouponTerms stepped = TestLegs.fixed(0.01).setRates(List.of(new RateStep(LocalDate.MIN, 0.04),
                new RateStep(START.plusMonths(6), 0.05))).build();

        assertThat(stepped.withRate(0.03)).contains(TestLegs.fixed(0.03).build());
        assertThat(stepped.isLinearInRate()).isTrue();
        assertThat(Swaps.fixed(0.04, DayCounts.ACTUAL_360, CompoundingMethod.CONTINUOUS).isLinearInRate()).isFalse();
    }

    @Test
    @DisplayName("Interest at maturity has a rate too")
    void interestAtMaturity() {
        final InterestAtMaturityTerms simple = new InterestAtMaturityTerms(0.04, TestLegs.THIRTY_360);

        assertThat(simple.withRate(0.03)).contains(new InterestAtMaturityTerms(0.03, TestLegs.THIRTY_360));
        assertThat(simple.isLinearInRate()).isTrue();
        assertThat(new InterestAtMaturityTerms(0.04, new InterestRateBasis(DayCounts.ACTUAL_360,
                CompoundingMethod.CONTINUOUS, Frequency.ANNUAL)).isLinearInRate()).isFalse();
    }

    @Test
    @DisplayName("A floating coupon's rate is its spread, linear unless it is limited or compounded with the index")
    void floatingCoupon() {
        final IndexedRate rate = IndexedRate.of(Floaters.INDEX, 0.01).withMultiplier(2.0);
        final FloatingCouponTerms coupon = Swaps.floating(rate);
        final InterestRateBasis continuous = new InterestRateBasis(DayCounts.ACTUAL_360,
                CompoundingMethod.CONTINUOUS, Frequency.ANNUAL);

        assertThat(coupon.withRate(0.02)).contains(Swaps.floating(rate.withSpread(0.02)));
        assertThat(rate.withSpread(0.02).multiplier()).isEqualTo(2.0);
        assertThat(coupon.isLinearInRate()).isTrue();
        for (final RateObservation own : List.of(Floaters.COMPOUNDED, Floaters.TREASURY,
                new ResetAverageObservation(Frequency.WEEKLY))) {
            assertThat(own.isLinearInSpread()).isTrue();
        }
        final RateObservation caller = (index, indexed, basis, period) -> 0.0;
        assertThat(new FloatingCouponTerms(rate, Floaters.ACT_360, caller).isLinearInRate()).isFalse();
        assertThat(new FloatingCouponTerms(rate, continuous, coupon.observation()).isLinearInRate()).isFalse();
        assertThat(Swaps.floating(rate.withLimits(Optional.of(0.1), Optional.empty(), LimitLevel.PERIOD_RATE))
                .isLinearInRate()).isFalse();
    }

    @Test
    @DisplayName("A coupon of the caller's own has no rate, and is not said to be linear, until it says so")
    void callersCoupon() {
        final CouponTerms own = period -> Swaps.fixed(0.05).coupon(period);

        assertThat(own.withRate(0.03)).isEmpty();
        assertThat(own.isLinearInRate()).isFalse();
    }

    @Test
    @DisplayName("Only level payments, and a caller's own pattern, depend on the coupons")
    void repaymentsOnCoupons() {
        final PrincipalTerms own = periods -> List.of();
        final List<Repayment> half = List.of(new Repayment(MATURITY, 50.0, 100.0));

        assertThat(List.of(new LevelPayments(), own)).allMatch(PrincipalTerms::dependsOnCoupons);
        assertThat(List.of(BulletPrincipal.AT_PAR, new NotionalOnly(), new EqualInstalments(MATURITY),
                new ScheduledPrincipal(half), new SinkingFund(half))).noneMatch(PrincipalTerms::dependsOnCoupons);
    }

    @Test
    @DisplayName("A bond that pays interest alone has no life")
    void interestOnlyBond() {
        final Bond bond = Bond.builder().setLeg(Swaps.leg(Side.RECEIVE, START, START.plusYears(2), Swaps.fixed(0.05),
                Swaps.every(Period.ofYears(1)))).build();
        final List<Measure<?>> lives = List.of(Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE);
        final Analysis analysis = bond.analyze(Quote.ofPrice(9.0, START, bond.getMarket()), Set.copyOf(
                lives), Swaps.scenario(bond.getMarket(), Swaps.curveThrough(START, 0.95, 0.90), Swaps.constant(0.0)));

        for (final Measure<?> life : lives) {
            assertThat(analysis.result(life)).isInstanceOfSatisfying(MeasureResult.Failure.class,
                    failure -> assertThat(failure.kind()).isEqualTo(MeasureErrorKind.NOT_APPLICABLE));
        }
        assertThat(bond.getPricingTerms().isNotionalRepaid()).isFalse();
        assertThat(bond.getPricingTerms().isSpreadMeasured()).isTrue();
    }
}
