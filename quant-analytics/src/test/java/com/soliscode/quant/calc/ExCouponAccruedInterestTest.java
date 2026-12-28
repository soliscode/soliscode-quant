/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.CashflowInstrument;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Accrued interest on both sides of an ex-coupon date (#91; F-002 requirement R-16, design section 2.3).
///
/// The rule is the UK Debt Management Office's (*Formulae for Calculating Gilt Prices from Yields*, 4th edition, 18
/// December 2024, section 3): the accrued interest is (t/s) × d1 "if the settlement date occurs on or before the
/// ex-dividend date" and ((t/s) − 1) × d1 "if the settlement date occurs after the ex-dividend date", with t the days
/// from the last dividend date to settlement, s the days in the full period and d1 the next dividend. The dates are
/// the DMO's too (*About Gilts*): "for a payment due on 31 January 2025 the ex-dividend date is 22 January 2025", so
/// 22 January still carries the dividend and 23 January, the first settlement without it, does not. That is the date
/// the coupon is given.
///
/// The gilt pays 4% in halves of 2 on 31 January and 31 July, to 31 January 2026. The period to 31 January 2025 has
/// s = 184 days; t is 175 on 22 January and 176 on 23 January, counted by hand. The tolerance, 1e-12 per 100, covers
/// the rounding of a few products and sums of doubles.
@DisplayName("Accrued interest on both sides of an ex-coupon date")
class ExCouponAccruedInterestTest {

    private static final double TOLERANCE = 1e-12;

    private static final InterestRateBasis GILT = new InterestRateBasis(DayCounts.ACTUAL_ACTUAL_ICMA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    private static final LocalDate D0 = LocalDate.of(2024, 7, 31);
    private static final LocalDate D1 = LocalDate.of(2025, 1, 31);
    private static final LocalDate D2 = LocalDate.of(2025, 7, 31);
    private static final LocalDate D3 = LocalDate.of(2026, 1, 31);

    private static final LocalDate EX_DIVIDEND = LocalDate.of(2025, 1, 22);
    private static final LocalDate FIRST_WITHOUT = LocalDate.of(2025, 1, 23);

    private static final double DIVIDEND = 2.0;
    private static final double ACCRUED_ON_22 = DIVIDEND * 175 / 184;
    /// ((176/184) − 1) × 2: eight days' interest, negative.
    private static final double ACCRUED_ON_23 = -DIVIDEND * 8 / 184;

    /// The gilt's yield basis: compounded semiannually, with times counted in the coupon periods from D0 to D3, as the
    /// library's own bonds count them.
    private static final InterestRateBasis YIELD = new InterestRateBasis(PeriodicSchedule.builder()
            .setEffectiveDate(D0).setTerminationDate(D3).setPeriod(Period.ofMonths(6)).build()
            .couponPeriodDayCount(DayCounts.ACTUAL_ACTUAL_ICMA, CouponPeriodDayCount.PeriodLength.COUNTED),
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    private static final Symbol<RatePath> INDEX = Symbol.of("SONIA", RatePath.class);

    private static SchedulePeriod period(final LocalDate start, final LocalDate end) {
        return new SchedulePeriod(start, end, start, end, PeriodLength.REGULAR);
    }

    private static FixedCoupon coupon(final LocalDate start, final LocalDate end, final Optional<LocalDate> ex) {
        return new FixedCoupon(new FixedRate(0.04, GILT), period(start, end), ex);
    }

    private static CashflowSchedule gilt(final Optional<LocalDate> ex) {
        return CashflowSchedule.of(List.<Cashflow>of(coupon(D0, D1, ex), coupon(D1, D2, Optional.empty()),
                coupon(D2, D3, Optional.empty()), new FullPrincipalPayment(D3)), 100.0);
    }

    private static double accrued(final CashflowSchedule cashflows, final LocalDate settle) {
        return CashflowCalculations.accruedInterest(cashflows, settle, Scenario.empty());
    }

    /// The pricing engine's analysis of the cash flows from a yield, on [#YIELD].
    private static Analysis analysis(final CashflowSchedule cashflows, final LocalDate settle, final double yield) {
        final CashflowInstrument instrument = CashflowInstrument.builder(cashflows, Markets.DEFAULT_BOND_MARKET, YIELD,
                PriceConvention.CLEAN_PRICE).setDiscountTo(Cashflow::getScheduledDate).build();
        return PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(instrument,
                new YieldQuote(yield, settle.minusDays(1), settle, Markets.DEFAULT_BOND_MARKET), Measures.ACCRUED,
                Measures.PRICE, Measures.PRESENT_VALUE);
    }

    private static double cleanPrice(final CashflowSchedule cashflows, final LocalDate settle, final double yield) {
        return analysis(cashflows, settle, yield).getDouble(Measures.PRICE);
    }

    @Test
    @DisplayName("The DMO's example: seven business days before 31 January 2025 is 22 January, and the next is 23")
    void exDividendDateOfTheExample() {
        assertEquals(EX_DIVIDEND, Calendars.LONDON.minusBusinessDays(D1, 7));
        assertEquals(FIRST_WITHOUT, Calendars.LONDON.nextBusinessDate(EX_DIVIDEND));
    }

    @Test
    @DisplayName("On the ex-dividend date accrued interest is the accrual; from the next day, less the dividend")
    void accruedOnBothSidesOfTheExDividendDate() {
        final CashflowSchedule gilt = gilt(Optional.of(FIRST_WITHOUT));

        assertEquals(ACCRUED_ON_22, accrued(gilt, EX_DIVIDEND), TOLERANCE);
        assertEquals(ACCRUED_ON_23, accrued(gilt, FIRST_WITHOUT), TOLERANCE);
        assertEquals(ACCRUED_ON_22, CashflowCalculations.accruedFixedInterest(gilt, EX_DIVIDEND), TOLERANCE);
        assertEquals(ACCRUED_ON_23, CashflowCalculations.accruedFixedInterest(gilt, FIRST_WITHOUT), TOLERANCE);
    }

    @Test
    @DisplayName("It rises to minus one day's interest the day before the dividend date, and is zero on it")
    void accruedReachesZeroAtTheDividendDate() {
        final CashflowSchedule gilt = gilt(Optional.of(FIRST_WITHOUT));

        assertEquals(-DIVIDEND / 184, accrued(gilt, D1.minusDays(1)), TOLERANCE);
        assertEquals(0.0, accrued(gilt, D1), TOLERANCE);
    }

    @Test
    @DisplayName("Without an ex-coupon date accrued interest stays positive to the end of the period")
    void accruedWithoutAnExCouponDate() {
        assertEquals(DIVIDEND * 176 / 184, accrued(gilt(Optional.empty()), FIRST_WITHOUT), TOLERANCE);
    }

    @Test
    @DisplayName("At a yield of zero, dirty less accrued moves by one day's interest a day, across the ex-coupon date")
    void cleanPriceIsContinuousAtAYieldOfZero() {
        // Undiscounted, the dirty price is the cash flows left: 106 on 22 January, 104 on 23 January. Less accrued,
        // 106 − 2 × 175/184 and 104 + 2 × 8/184 = 106 − 2 × 176/184: one day's interest apart, as any two days are.
        final CashflowSchedule gilt = gilt(Optional.of(FIRST_WITHOUT));

        assertEquals(106.0 - DIVIDEND * 175 / 184, cleanPrice(gilt, EX_DIVIDEND, 0.0), TOLERANCE);
        assertEquals(106.0 - DIVIDEND * 176 / 184, cleanPrice(gilt, FIRST_WITHOUT, 0.0), TOLERANCE);
    }

    @Test
    @DisplayName("At a yield of 4%, going ex moves dirty less accrued by the dividend's discount over its last 8 days")
    void cleanPriceMovesByTheDividendsDiscount() {
        // On one settlement date, going ex takes 2 × v^(8/184) from the dirty price and 2 from the accrued interest,
        // v = 1/1.02 (the DMO's section 2 discounts by the same r/s), so dirty less accrued rises by
        // 2 × (1 − v^(8/184)) = 0.00172, where it fell by 2 × v^(8/184) = 1.99828 before #91.
        final double v = 1.0 / 1.02;
        final double afterDividend = Math.pow(v, 8.0 / 184) * (2.0 * v + 102.0 * v * v);
        final double cum = cleanPrice(gilt(Optional.empty()), FIRST_WITHOUT, 0.04);
        final double ex = cleanPrice(gilt(Optional.of(FIRST_WITHOUT)), FIRST_WITHOUT, 0.04);

        assertEquals(afterDividend + DIVIDEND * 8 / 184, ex, TOLERANCE);
        assertEquals(DIVIDEND * (1.0 - Math.pow(v, 8.0 / 184)), ex - cum, TOLERANCE);
    }

    @Test
    @DisplayName("The coupon taken off is on the notional it accrues on, after a repayment at the period's start")
    void couponTakenOffIsOnTheRemainingNotional() {
        final CashflowSchedule amortizing = CashflowSchedule.of(List.<Cashflow>of(
                new PartialPrincipalPayment(D0, 50.0, 50.0), coupon(D0, D1, Optional.of(FIRST_WITHOUT)),
                new FullPrincipalPayment(D1)), 100.0);

        assertEquals(ACCRUED_ON_23 / 2, accrued(amortizing, FIRST_WITHOUT), TOLERANCE);
    }

    @Test
    @DisplayName("A floating coupon's accrued interest from its ex-coupon date is less the coupon at its own rate")
    void floatingCouponAfterItsExCouponDate() {
        // Actual/360 simple at 4% + 1%: 100 × 0.05 × 176/360 accrued, less 100 × 0.05 × 184/360.
        final InterestRateBasis moneyMarket = new InterestRateBasis(DayCounts.ACTUAL_360, CompoundingMethod.SIMPLE,
                Frequency.SEMIANNUAL);
        final FloatingRate rate = new FloatingRate("SONIA", 1.0, 0.01, moneyMarket, Frequency.SEMIANNUAL,
                Optional.empty(), Optional.empty());
        final RatePath path = new ConstantRatePath(0.04, InterestRateBases.DEFAULT, 0.5);
        final CashflowSchedule floater = CashflowSchedule.of(List.<Cashflow>of(
                new FloatingCoupon(rate, period(D0, D1), Optional.of(FIRST_WITHOUT)), new FullPrincipalPayment(D1)),
                100.0);
        final Scenario scenario = Scenario.empty().overrideFactor(INDEX, path);

        assertEquals(5.0 * 175 / 360, CashflowCalculations.accruedInterest(floater, EX_DIVIDEND, scenario), TOLERANCE);
        assertEquals(-5.0 * 8 / 360, CashflowCalculations.accruedInterest(floater, FIRST_WITHOUT, scenario),
                TOLERANCE);
        assertEquals(-5.0 * 8 / 360, CashflowCalculations.accrueFloatingInterest(floater, FIRST_WITHOUT, path),
                TOLERANCE);
    }

    @Test
    @DisplayName("The pricing engine's accrued interest and clean price follow the ex-coupon date")
    void engineFollowsTheExCouponDate() {
        final Analysis analysis = analysis(gilt(Optional.of(FIRST_WITHOUT)), FIRST_WITHOUT, 0.0);

        assertEquals(ACCRUED_ON_23, analysis.getDouble(Measures.ACCRUED), TOLERANCE);
        assertEquals(104.0, analysis.getDouble(Measures.PRESENT_VALUE), TOLERANCE);
        assertEquals(104.0 + DIVIDEND * 8 / 184, analysis.getDouble(Measures.PRICE), TOLERANCE);
    }
}
