/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// A bond that pays a fixed rate twice a year on 30/360 and then floats four times a year on Actual/360 (F-002
/// requirements R-10): its cash flows and its value are worked by hand on a flat curve.
@DisplayName("A fixed-to-float bond")
class FixedToFloatTest {

    /// The curve's continuous rate, on Actual/365.
    private static final double RATE = 0.04;
    private static final double SPREAD = 0.01;
    private static final LocalDate START = LocalDate.of(2026, 1, 15);
    private static final LocalDate CHANGE = LocalDate.of(2028, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2030, 1, 15);
    private static final BondMarket MARKET = Markets.US_CORPORATE_BOND_MARKET;
    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);

    private static ScheduleTerms every(final int months) {
        return TestLegs.months(months).setCouponAdjustment(DateAdjustments.NONE).build();
    }

    private static Leg.Builder leg(final double spread) {
        return TestLegs.leg(START, MATURITY)
                .addCoupons(new CouponSegment(START, TestLegs.fixed(0.05).build(), every(6)))
                .addCoupons(new CouponSegment(CHANGE, new FloatingCouponTerms(IndexedRate.of(Floaters.INDEX, spread),
                        Floaters.ACT_360, new TermRateObservation(0, Calendars.NONE, FixingTime.IN_ADVANCE)),
                        every(3)));
    }

    private static Bond.Builder bond(final Leg leg) {
        return Bond.builder().setMarket(MARKET).setLeg(leg);
    }

    /// The index projected on the curve that discounts too.
    private static Scenario scenario() {
        return Floaters.scenario(new ForwardRatePath(Floaters.INDEX, Floaters.curve(START, RATE, RATE),
                Period.ofMonths(3), Floaters.ACT_360, Floaters.percents("2026-01-15 4")))
                .overrideFactor(MARKET.getDiscountCurveSymbol(), Floaters.curve(START, RATE, RATE));
    }

    private static double years(final LocalDate date) {
        return ChronoUnit.DAYS.between(START, date) / 365.0;
    }

    /// A floating coupon by hand: the curve's growth over its days, and the spread for them on Actual/360.
    private static double floating(final LocalDate from, final LocalDate to, final double spread) {
        final double days = ChronoUnit.DAYS.between(from, to);
        return 100.0 * (Math.expm1(RATE * days / 365.0) + spread * days / 360.0);
    }

    private static Analysis analyze(final Bond bond, final Quote quote) {
        return PricingEngine.of(PricingContext.builder(scenario()).build()).analyze(bond, quote,
                Set.of(Measures.PRESENT_VALUE, Measures.YIELD));
    }

    @Test
    @DisplayName("pays 2.5 twice a year, then the index and its spread four times a year on the days")
    void cashflows() {
        final List<Cashflow> interest = TestLegs.interest(CashflowGenerator.generate(leg(SPREAD).build()));

        assertThat(interest).hasSize(4 + 8);
        for (int i = 0; i < 4; i++) {
            assertThat(interest.get(i).getDate()).isEqualTo(START.plusMonths(6L * (i + 1)));
            assertThat(interest.get(i).getCashAmount(scenario(), 100.0)).isCloseTo(2.5, within(1e-12));
        }
        for (int i = 0; i < 8; i++) {
            final LocalDate from = CHANGE.plusMonths(3L * i);
            final LocalDate to = CHANGE.plusMonths(3L * (i + 1));
            assertThat(interest.get(4 + i).getDate()).isEqualTo(to);
            assertThat(interest.get(4 + i).getCashAmount(scenario(), 100.0)).isCloseTo(floating(from, to, SPREAD),
                    within(1e-12));
        }
    }

    @Test
    @DisplayName("has the yield of its projected cash flows, on the basis it is given")
    void yieldOnTheBasisGiven() {
        final Bond bond = bond(leg(SPREAD).build()).setYieldBasis(ANNUAL).build();
        double value = 100.0 * Math.pow(1.06, -years(MATURITY));
        for (int i = 1; i <= 4; i++) {
            value += 2.5 * Math.pow(1.06, -years(START.plusMonths(6L * i)));
        }
        for (int i = 1; i <= 8; i++) {
            final LocalDate to = CHANGE.plusMonths(3L * i);
            value += floating(CHANGE.plusMonths(3L * (i - 1)), to, SPREAD) * Math.pow(1.06, -years(to));
        }

        assertThat(analyze(bond, new YieldQuote(0.06, START, START, MARKET)).get(Measures.PRESENT_VALUE))
                .isCloseTo(value, within(1e-10));
        assertThat(analyze(bond, new PriceQuote(value, START, START, MARKET)).get(Measures.YIELD))
                .isCloseTo(0.06, within(1e-7));
    }

    /// Without a spread the floating part is worth par on the day it starts, whether it ends or not: each coupon is
    /// what the curve grows by.
    @Test
    @DisplayName("is worth its fixed coupons and par at the change on the index's own curve, with a maturity or none")
    void onTheIndexCurve() {
        double value = 100.0 * Math.exp(-RATE * years(CHANGE));
        for (int i = 1; i <= 4; i++) {
            value += 2.5 * Math.exp(-RATE * years(START.plusMonths(6L * i)));
        }
        for (final Maturity maturity : List.of(Maturity.on(MATURITY), Maturity.perpetual())) {
            final Bond bond = bond(leg(0.0).setMaturity(maturity).build()).setYieldBasis(ANNUAL).build();

            assertThat(analyze(bond, Quote.ofZSpread(0.0, START, START, MARKET)).get(Measures.PRESENT_VALUE))
                    .as(maturity.toString()).isCloseTo(value, within(1e-10));
        }
    }

    @Test
    @DisplayName("is refused with no yield basis given, naming the segments, unless it is quoted on a margin")
    void needsAYieldBasis() {
        for (final Maturity maturity : List.of(Maturity.on(MATURITY), Maturity.perpetual())) {
            final Leg leg = leg(SPREAD).setMaturity(maturity).build();

            assertThatThrownBy(() -> bond(leg).build()).isInstanceOf(IncompleteBuilderException.class)
                    .hasMessageContaining("yieldBasis").hasMessageContaining(START.toString())
                    .hasMessageContaining(CHANGE.toString());
            final Bond onMargin = bond(leg).setQuotation(Quotations.discountMargin()).build();
            assertThat(onMargin.getTerms().yieldBasis()).isEmpty();
            final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario()).build());
            final double price = engine.prepare(onMargin, START, START).priceFromDiscountMargin(0.02);
            assertThat(engine.prepare(onMargin, START, START).discountMarginFromPrice(price))
                    .isCloseTo(0.02, within(1e-7));
        }
    }

    @Test
    @DisplayName("of two fixed rates with no maturity takes its default basis where the segments are on one grid")
    void oneGrid() {
        final CouponSegment first = new CouponSegment(START, TestLegs.fixed(0.05).build(), every(6));
        final CouponTerms second = TestLegs.fixed(0.07).build();
        final Leg.Builder perpetual = TestLegs.leg(START, MATURITY).setMaturity(Maturity.perpetual());

        assertThat(bond(perpetual.copy().addCoupons(first).addCoupons(new CouponSegment(CHANGE, second, every(6)))
                .build()).build().getYieldBasis().getFrequency()).isEqualTo(Frequency.SEMIANNUAL);
        final ScheduleTerms offGrid = every(6).toBuilder().setFirstRegularDate(CHANGE.plusMonths(2)).build();
        final Leg apart = perpetual.copy().addCoupons(first).addCoupons(new CouponSegment(CHANGE, second, offGrid))
                .build();
        assertThatThrownBy(() -> bond(apart).build()).isInstanceOf(IncompleteBuilderException.class)
                .hasMessageContaining("yieldBasis");
    }
}
