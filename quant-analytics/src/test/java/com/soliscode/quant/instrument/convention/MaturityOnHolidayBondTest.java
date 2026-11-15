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
package com.soliscode.quant.instrument.convention;

import java.time.LocalDate;
import java.util.List;

import org.apache.commons.math3.exception.NoBracketingException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.DiscountBondYieldCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.CustomBondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// An interest-at-maturity bond and a zero maturing on a holiday pay on the next business day, and the market
/// convention chooses whether they are discounted to that date or to the maturity date (F-006 design section 11, #45).
///
/// The holiday is Independence Day, Wednesday 4 July 2029, a legal public holiday (5 U.S.C. 6103(a)) and one of
/// SIFMA's recommended US bond-market holidays, so on the SIFMA and Federal Reserve calendars. Under `FOLLOWING` a
/// payment due on it is paid on Thursday 5 July 2029 (for Treasury payments, 31 CFR 356.30(a)). Every figure is
/// worked by hand outside the code, from the formula cited at it.
class MaturityOnHolidayBondTest {

    /// A price, to the precision of the hand-worked figures.
    private static final double PRICE_TOLERANCE = 1e-10;

    /// A yield back from a price.
    private static final double YIELD_TOLERANCE = 1e-10;

    private static final BondMarket MUNICIPAL = Markets.US_MUNICIPAL_BOND_MARKET;

    /// The default market (`PAYMENT_DATE`, `InterestRateBases.DEFAULT`: Actual/Actual (ISDA), periodic,
    /// semiannual) on SIFMA's calendar, paying on the following business day.
    private static final BondMarket PAYMENT_DATED = CustomBondMarket.builder(Markets.DEFAULT_BOND_MARKET)
        .setName("Default, SIFMA, following")
        .setDefaultCalendar(Calendars.SIFMA_US)
        .setDateAdjustment(DateAdjustments.FOLLOWING)
        .build();

    private static final LocalDate HOLIDAY = LocalDate.of(2029, 7, 4);
    private static final LocalDate NEXT_BUSINESS_DAY = LocalDate.of(2029, 7, 5);

    private static YieldQuote yieldQuote(final double yield, final LocalDate settle, final BondMarket market) {
        return new YieldQuote(yield, settle.minusDays(1), settle, market);
    }

    private static PriceQuote priceQuote(final double price, final LocalDate settle, final BondMarket market) {
        return new PriceQuote(price, settle.minusDays(1), settle, market);
    }

    private static ZeroCouponBond.BuilderBase zero(final BondMarket market) {
        return ZeroCouponBond.newBuilder()
            .setMarket(market)
            .setFirstSettleDate(LocalDate.of(2019, 7, 5))
            .setMaturityDate(HOLIDAY)
            .setOfferingYield(0.04);
    }

    private static InterestAtMaturityBond.BuilderBase interestAtMaturity(final BondMarket market) {
        return InterestAtMaturityBond.newBuilder()
            .setMarket(market)
            .setFirstSettleDate(LocalDate.of(2028, 7, 5))
            .setMaturityDate(HOLIDAY)
            .setAnnualRate(0.04)
            .setOfferingYield(0.04);
    }

    private static List<LocalDate> paymentDates(final Bond bond) {
        return bond.getCashflows().stream().map(Cashflow::getDate).distinct().toList();
    }

    private static double interest(final Bond bond) {
        return bond.getCashflows().stream()
            .filter(cf -> !cf.isPrincipal())
            .mapToDouble(cf -> cf.getCashAmount(Scenario.empty(), bond.getOriginalNotional()))
            .sum();
    }

    private static List<LocalDate> scheduledDates(final Bond bond) {
        return bond.getCashflows().stream().map(Cashflow::getScheduledDate).distinct().toList();
    }

    @Test
    @DisplayName("a municipal zero due on a holiday is paid the next business day and priced to its maturity date")
    void municipalZero() {
        final ZeroCouponBond bond = zero(MUNICIPAL).build();
        assertEquals(DateAdjustments.FOLLOWING, bond.getDateAdjustment());
        assertEquals(List.of(NEXT_BUSINESS_DAY), paymentDates(bond));
        assertEquals(List.of(HOLIDAY), scheduledDates(bond));

        // The municipal market discounts to the scheduled date (MSRB Rule G-33). R-18: semiannual compounding over
        // half-years of 30/360 counted back from 4 July 2029. Settled 5 January 2026, 1 day into the half-year from 4
        // January, so 179/180 of it and 6 more half-years to go: P = 100 v^(6 + 179/180), v = 1/1.02, at 4% =
        // 87.0655958208816.
        final LocalDate settle = LocalDate.of(2026, 1, 5);
        assertEquals(87.0655958208816, bond.priceFromYield(yieldQuote(0.04, settle, MUNICIPAL), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.04, bond.yieldFromPrice(priceQuote(87.0655958208816, settle, MUNICIPAL), Scenario.empty()),
            YIELD_TOLERANCE);
        assertEquals(NEXT_BUSINESS_DAY, bond.priceAnalysisFromYield(yieldQuote(0.04, settle, MUNICIPAL),
            Scenario.empty()).getPriceToDate());
    }

    @Test
    @DisplayName("a municipal interest-at-maturity security due on a holiday is paid the next business day")
    void municipalInterestAtMaturity() {
        final InterestAtMaturityBond bond = interestAtMaturity(MUNICIPAL).build();
        assertEquals(DateAdjustments.FOLLOWING, bond.getDateAdjustment());
        assertEquals(List.of(NEXT_BUSINESS_DAY), paymentDates(bond));
        assertEquals(List.of(HOLIDAY), scheduledDates(bond));

        // MSRB Rule G-33(b)(i)(A), to the scheduled date: issued 5 July 2028, settled 5 October 2028, 30/360,
        // DIR = 359, A = 90, B = 360, R = 4%, at 4.5%: P = [(100 + (359/360) 4) / (1 + (269/360) 0.045)] - (90/360) 4
        // = 99.60601174399699. The interest accrues to 4 July: (359/360) 4.
        final LocalDate settle = LocalDate.of(2028, 10, 5);
        assertEquals(99.60601174399699, bond.priceFromYield(yieldQuote(0.045, settle, MUNICIPAL), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.045, bond.yieldFromPrice(priceQuote(99.60601174399699, settle, MUNICIPAL), Scenario.empty()),
            YIELD_TOLERANCE);
        assertEquals(359.0 / 360.0 * 4.0, interest(bond),
            PRICE_TOLERANCE);
        assertEquals(NEXT_BUSINESS_DAY, bond.priceAnalysisFromYield(yieldQuote(0.045, settle, MUNICIPAL),
            Scenario.empty()).getPriceToDate());
    }

    @Test
    @DisplayName("a zero due on a holiday, in a market discounting to payment dates, is priced to the day it is paid")
    void paymentDatedZero() {
        final ZeroCouponBond bond = zero(PAYMENT_DATED).build();
        assertEquals(List.of(NEXT_BUSINESS_DAY), paymentDates(bond));

        // P = 100 v^(2t), v = 1/(1 + 0.04/2), t by Actual/Actual (ISDA) from 5 January 2026 to 5 July 2029:
        // 361/365 + 1 + 1 + 185/365, P = 87.07018836696736 (to 4 July, 184/365, it would be 87.0796366521048).
        final LocalDate settle = LocalDate.of(2026, 1, 5);
        assertEquals(87.07018836696736, bond.priceFromYield(yieldQuote(0.04, settle, PAYMENT_DATED),
            Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(0.04, bond.yieldFromPrice(priceQuote(87.07018836696736, settle, PAYMENT_DATED),
            Scenario.empty()), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("an interest-at-maturity bond due on a holiday, in a market discounting to payment dates")
    void paymentDatedInterestAtMaturity() {
        final InterestAtMaturityBond bond = interestAtMaturity(PAYMENT_DATED).build();
        assertEquals(List.of(NEXT_BUSINESS_DAY), paymentDates(bond));
        assertEquals(List.of(HOLIDAY), scheduledDates(bond));

        // The interest compounds on the coupon basis (Actual/Actual (ISDA), periodic, semiannual) from 5 July 2028 to
        // 4 July 2029, unchanged by the adjustment: t_I = 180/366 + 184/365, I = 100 ((1.02)^(2 t_I) - 1) =
        // 4.023160209036214. Accrued to 5 October 2028, t_A = 92/366: AI = 100 ((1.02)^(2 t_A) - 1) =
        // 1.0005139230397253. At 4.5%, v = 1/1.0225, t from 5 October 2028 to 5 July 2029 = 88/366 + 185/365:
        // P = (100 + I) v^(2t) - AI = 99.62022718957704 (to 4 July it would be 99.63249573341122).
        final LocalDate settle = LocalDate.of(2028, 10, 5);
        assertEquals(4.023160209036214, interest(bond),
            PRICE_TOLERANCE);
        assertEquals(1.0005139230397253, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(99.62022718957704, bond.priceFromYield(yieldQuote(0.045, settle, PAYMENT_DATED),
            Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(0.045, bond.yieldFromPrice(priceQuote(99.62022718957704, settle, PAYMENT_DATED),
            Scenario.empty()), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a date adjustment set is the bond's, copied with it, and replaced by setting the market")
    void dateAdjustmentSettings() {
        final ZeroCouponBond onHoliday = zero(MUNICIPAL).setDateAdjustment(DateAdjustments.NONE).build();
        assertEquals(List.of(HOLIDAY), paymentDates(onHoliday));
        final InterestAtMaturityBond noteOnHoliday = interestAtMaturity(MUNICIPAL)
            .setDateAdjustment(DateAdjustments.NONE)
            .build();
        assertEquals(List.of(HOLIDAY), paymentDates(noteOnHoliday));

        // A builder made from a bond keeps its date adjustment.
        assertEquals(List.of(HOLIDAY), paymentDates(new ZeroCouponBond.BuilderBase(onHoliday).build()));
        assertEquals(List.of(HOLIDAY), paymentDates(InterestAtMaturityBond.newBuilder(noteOnHoliday).build()));

        // A default-market bond (NONE) on SIFMA's calendar pays on the holiday; moved to the municipal market it takes
        // that market's FOLLOWING.
        final ZeroCouponBond defaultZero = zero(Markets.DEFAULT_BOND_MARKET)
            .setHolidayCalendar(Calendars.SIFMA_US)
            .build();
        assertEquals(List.of(HOLIDAY), paymentDates(defaultZero));
        final ZeroCouponBond moved = new ZeroCouponBond.BuilderBase(defaultZero).setMarket(MUNICIPAL).build();
        assertEquals(DateAdjustments.FOLLOWING, moved.getDateAdjustment());
        assertEquals(List.of(NEXT_BUSINESS_DAY), paymentDates(moved));
        final InterestAtMaturityBond defaultNote = interestAtMaturity(Markets.DEFAULT_BOND_MARKET).build();
        final InterestAtMaturityBond movedNote = InterestAtMaturityBond.newBuilder(defaultNote)
            .setMarket(MUNICIPAL)
            .build();
        assertEquals(List.of(NEXT_BUSINESS_DAY), paymentDates(movedNote));
    }

    @Test
    @DisplayName("a zero paid before its maturity is worth its redemption at settlement on the payment date")
    void paymentBeforeMaturity() {
        // Due Saturday 30 June 2029 and paid Friday 29 June under PRECEDING, on the Federal Reserve calendar, in the
        // default market (PAYMENT_DATE). Settled 29 June, the principal is still owed (it is owed by its scheduled
        // date) and discounted over no time: 100. A price of 99 has no yield, and the solver refuses it.
        final BondMarket preceding = CustomBondMarket.builder(Markets.DEFAULT_BOND_MARKET)
            .setName("Default, Federal Reserve, preceding")
            .setDefaultCalendar(Calendars.US_FEDERAL_RESERVE)
            .setDateAdjustment(DateAdjustments.PRECEDING)
            .build();
        final ZeroCouponBond bond = ZeroCouponBond.newBuilder()
            .setMarket(preceding)
            .setFirstSettleDate(LocalDate.of(2019, 7, 1))
            .setMaturityDate(LocalDate.of(2029, 6, 30))
            .setOfferingYield(0.04)
            .build();
        final LocalDate settle = LocalDate.of(2029, 6, 29);
        assertEquals(List.of(settle), paymentDates(bond));
        assertEquals(100.0, bond.priceFromYield(yieldQuote(0.04, settle, preceding), Scenario.empty()),
            PRICE_TOLERANCE);
        assertThatThrownBy(() -> bond.yieldFromPrice(priceQuote(99.0, settle, preceding), Scenario.empty()))
            .isInstanceOf(NoBracketingException.class);
    }

    @Test
    @DisplayName("the discount calculation refuses a null redemption or discount-to function, naming it")
    void nullRedemptionRefused() {
        final LocalDate settle = LocalDate.of(2026, 1, 5);
        assertThatNullPointerException().isThrownBy(() -> DiscountBondYieldCalculations.priceFromYield(null,
                Cashflow::getDate, 100.0, 0.04, InterestRateBases.DEFAULT, settle, settle, List.of(), List.of(),
                OptionConventions.ALL_NEVER))
            .withMessage("redemption");
        assertThatNullPointerException().isThrownBy(() -> DiscountBondYieldCalculations.priceFromYield(
                new FullPrincipalPayment(NEXT_BUSINESS_DAY, HOLIDAY), null, 100.0, 0.04, InterestRateBases.DEFAULT,
                settle, settle, List.of(), List.of(), OptionConventions.ALL_NEVER))
            .withMessage("discountTo");
    }

    @Test
    @DisplayName("a zero with no time to maturity on its yield basis has its yield solved, not taken in closed form")
    void noTimeToMaturitySolved() {
        // 30 January to 31 January 2026 is no time under 30/360 (ISDA): D1 = 30, so D2 = 31 counts as 30 (ISDA 2006
        // Section 4.16(f)). The present value is 100 at every yield, so a present value of 99 has no yield, and the
        // solver refuses it rather than the closed form returning an infinite yield. This overload returns a
        // closed-form yield whatever the solver's bounds, so only the solve can refuse.
        final InterestRateBasis thirty360 = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
        final LocalDate settle = LocalDate.of(2026, 1, 30);
        assertThatThrownBy(() -> DiscountBondYieldCalculations.yieldFromPresentValue(LocalDate.of(2026, 1, 31), 100.0,
                99.0, thirty360, settle, List.of(), OptionConventions.ALL_NEVER,
                new SolverConfig(1e-12, 200, -0.5, 1.0)))
            .isInstanceOf(NoBracketingException.class);
    }

    @Test
    @DisplayName("a coupon of a date range refuses a null payment date, naming it")
    void nullPaymentDateRefused() {
        final FixedRate rate = new FixedRate(0.04, InterestRateBases.DEFAULT);
        assertThatNullPointerException().isThrownBy(() -> new FixedCoupon(rate, LocalDate.of(2028, 7, 5), HOLIDAY,
                null, FixedCoupon.AmountRule.COMPOUNDED))
            .withMessage("paymentDate");
    }
}
