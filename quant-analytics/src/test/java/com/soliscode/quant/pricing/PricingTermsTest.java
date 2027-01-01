/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.ZeroCouponConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The terms an instrument is priced by (F-001 requirements R-03, design section 14.1): their defaults, their
/// setters, and the builder's refusals of a time measure.
@DisplayName("The pricing terms")
class PricingTermsTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 1);
    private static final MarketConvention CONVENTION = Markets.US_TREASURY_BOND_MARKET.getMarketConvention();

    private static Bond bond() {
        return Bond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2030, 1, 15))
                .setAnnualRate(0.05)
                .build();
    }

    private static CashflowSchedule zeroSchedule() {
        return CashflowSchedule.of(List.of(new FullPrincipalPayment(LocalDate.of(2030, 1, 15))), 100.0);
    }

    @Test
    @DisplayName("the defaults: no options, ALL_NEVER, no yield basis, the market's discount-to, coupon periods")
    void defaults() {
        final CashflowSchedule cashflows = bond().getCashflows();
        final PricingTerms terms = PricingTerms.builder(cashflows, CONVENTION, PriceConvention.CLEAN_PRICE).build();
        assertSame(cashflows, terms.getCashflows());
        assertSame(CONVENTION, terms.getMarketConvention());
        assertEquals(PriceConvention.CLEAN_PRICE, terms.getPriceConvention());
        assertThat(terms.getOptions()).isEmpty();
        assertEquals(OptionConventions.ALL_NEVER, terms.getDefaultOptionConvention());
        assertThat(terms.getYieldBasis()).isEmpty();
        assertEquals(TimeMeasure.couponPeriods(List.of()), terms.getTimeMeasure());
        assertFalse(terms.isScenarioDependent());
        assertTrue(terms.isSpreadMeasured());
        assertTrue(terms.isNotionalRepaid());
        assertThat(terms.getParRateCashflows()).isEmpty();
        assertFalse(terms.isParRateLinear());
        assertEquals(CashflowCalculations.accruedInterest(cashflows, SETTLE, Scenario.empty()),
                terms.accruedInterest(SETTLE, Scenario.empty()));
        assertEquals(CashflowCalculations.remainingNotional(cashflows, SETTLE, Scenario.empty()),
                terms.notional(SETTLE, Scenario.empty()));
        final Cashflow first = cashflows.get(0);
        final LocalDate expected = CONVENTION.getDiscountTo() == MarketConvention.DiscountTo.SCHEDULED_DATE
                ? first.getScheduledDate() : first.getDate();
        assertEquals(expected, terms.getDiscountTo().apply(first));
        final MarketConvention byPayment = MarketConvention.DEFAULT;
        assertEquals(first.getDate(), PricingTerms.builder(cashflows, byPayment, PriceConvention.CLEAN_PRICE)
                .build().getDiscountTo().apply(first));
    }

    @Test
    @DisplayName("each setter sets its item")
    void setters() {
        final Bond bond = bond();
        final PricingTerms terms = PricingTerms.builder(bond.getCashflows(), CONVENTION, PriceConvention.DIRTY_PRICE)
                .setOptions(bond.getOptions())
                .setDefaultOptionConvention(OptionConventions.ALL_OPTIMAL)
                .setYieldBasis(InterestRateBases.DEFAULT)
                .setDiscountTo(Cashflow::getScheduledDate)
                .setTimeMeasure(TimeMeasure.couponPeriods(List.of(SETTLE, SETTLE.plusMonths(6))))
                .setAccruedInterest((date, scenario) -> 1.25)
                .setNotional((date, scenario) -> 50.0)
                .setScenarioDependent(true)
                .setSpreadMeasured(false)
                .setNotionalRepaid(false)
                .setParRate(rate -> zeroSchedule(), true)
                .build();
        assertFalse(terms.isSpreadMeasured());
        assertFalse(terms.isNotionalRepaid());
        assertThat(terms.getParRateCashflows()).isPresent();
        assertTrue(terms.isParRateLinear());
        assertEquals(OptionConventions.ALL_OPTIMAL, terms.getDefaultOptionConvention());
        assertEquals(InterestRateBases.DEFAULT, terms.getYieldBasis().orElseThrow());
        assertEquals(1.25, terms.accruedInterest(SETTLE, Scenario.empty()));
        assertEquals(50.0, terms.notional(SETTLE, Scenario.empty()));
        assertTrue(terms.isScenarioDependent());
        assertEquals(List.of(SETTLE, SETTLE.plusMonths(6)), terms.getTimeMeasure().getPeriodDates());
        assertThrows(NullPointerException.class, () -> PricingTerms.builder(null, CONVENTION,
                PriceConvention.CLEAN_PRICE));
        assertThrows(NullPointerException.class, () -> PricingTerms.builder(bond.getCashflows(), CONVENTION,
                PriceConvention.CLEAN_PRICE).setTimeMeasure(null));
        assertThrows(NullPointerException.class, () -> PricingTerms.builder(bond.getCashflows(), CONVENTION,
                PriceConvention.CLEAN_PRICE).setParRate(null, true));
    }

    @Test
    @DisplayName("period dates that are not strictly increasing are refused, naming timeMeasure")
    void periodDatesIncreasing() {
        final PricingTerms.Builder builder = PricingTerms.builder(bond().getCashflows(), CONVENTION,
                PriceConvention.CLEAN_PRICE).setTimeMeasure(TimeMeasure.couponPeriods(List.of(SETTLE, SETTLE)));
        assertThat(assertThrows(IllegalArgumentException.class, builder::build)).hasMessageStartingWith(
                "timeMeasure");
    }

    @Test
    @DisplayName("a discount-bond measure needs the market's zero-coupon convention and one principal payment")
    void discountBondRefusals() {
        final TimeMeasure measure = TimeMeasure.discountBond(List.of(), CONVENTION.getZeroCouponConvention());
        assertThat(PricingTerms.builder(zeroSchedule(), CONVENTION, PriceConvention.CLEAN_PRICE)
                .setTimeMeasure(measure).build().getTimeMeasure()).isEqualTo(measure);
        final ZeroCouponConvention other = ZeroCouponConvention.builder()
                .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS).build();
        assertNotEquals(other, CONVENTION.getZeroCouponConvention());
        assertThat(assertThrows(IllegalArgumentException.class, () -> PricingTerms.builder(zeroSchedule(),
                CONVENTION, PriceConvention.CLEAN_PRICE).setTimeMeasure(TimeMeasure.discountBond(List.of(), other))
                .build())).hasMessageStartingWith("timeMeasure");
        assertThat(assertThrows(IllegalArgumentException.class, () -> PricingTerms.builder(bond().getCashflows(),
                CONVENTION, PriceConvention.CLEAN_PRICE).setTimeMeasure(measure).build()))
                .hasMessageStartingWith("timeMeasure");
        final CashflowSchedule couponOnly = CashflowSchedule.of(List.of(bond().getCashflows().get(0)), 100.0);
        assertThrows(IllegalArgumentException.class, () -> PricingTerms.builder(couponOnly, CONVENTION,
                PriceConvention.CLEAN_PRICE).setTimeMeasure(measure).build());
    }

    @Test
    @DisplayName("time measures are equal by kind and parameters")
    void timeMeasureEquality() {
        final ZeroCouponConvention convention = CONVENTION.getZeroCouponConvention();
        final TimeMeasure coupons = TimeMeasure.couponPeriods(List.of(SETTLE));
        final TimeMeasure discount = TimeMeasure.discountBond(List.of(SETTLE), convention);
        assertEquals(coupons, TimeMeasure.couponPeriods(List.of(SETTLE)));
        assertEquals(coupons.hashCode(), TimeMeasure.couponPeriods(List.of(SETTLE)).hashCode());
        assertEquals(discount, TimeMeasure.discountBond(List.of(SETTLE), convention));
        assertEquals(discount.hashCode(), TimeMeasure.discountBond(List.of(SETTLE), convention).hashCode());
        assertNotEquals(coupons, discount);
        assertNotEquals(discount, coupons);
        assertNotEquals(coupons, TimeMeasure.couponPeriods(List.of()));
        assertNotEquals(discount, TimeMeasure.discountBond(List.of(), convention));
        assertNotEquals(discount, TimeMeasure.discountBond(List.of(SETTLE), ZeroCouponConvention.builder()
                .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS).build()));
        assertSame(convention, ((TimeMeasure.DiscountBond) discount).getZeroCouponConvention());
        assertThat(coupons.toString()).contains("CouponPeriods").contains(SETTLE.toString());
        assertThat(discount.toString()).contains("DiscountBond");
        assertThrows(NullPointerException.class, () -> TimeMeasure.couponPeriods(null));
        assertThrows(NullPointerException.class, () -> TimeMeasure.discountBond(List.of(), null));
    }

    @Test
    @DisplayName("an identity key is equal only for the same object")
    void identityKey() {
        final Object one = new Object();
        assertEquals(new IdentityKey(one), new IdentityKey(one));
        assertEquals(new IdentityKey(one).hashCode(), new IdentityKey(one).hashCode());
        assertNotEquals(new IdentityKey(one), new IdentityKey(new Object()));
        assertNotEquals(new IdentityKey(one), one);
        assertThat(new IdentityKey(one).toString()).startsWith("IdentityKey[Object@");
        assertThrows(NullPointerException.class, () -> new IdentityKey(null));
    }
}
