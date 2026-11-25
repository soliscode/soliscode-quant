/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.ListCashflowSchedule;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.CashflowInstrument;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The settlement cut-off (#46): a cash flow scheduled on the settlement date is the seller's (F-006 design section 2),
/// so the remaining cash flows and yield to worst leave it out, as the cash-flow present value does, and an exercise
/// date on or before the settlement date is not one the buyer can be redeemed on.
///
/// The bond: 5% semiannual coupons on 100, paid 15 January and 15 July from 15 January 2025 to maturity on 15 January
/// 2027, each 100 × 0.05 × 180/360 = 2.5 on the 30/360 day count of ISDA 2006 section 4.16(f), settled on the coupon
/// date 15 July 2025. The yield basis is periodic, semiannual, on the same day count: a cash flow d days (30/360) after
/// settlement is discounted by (1 + y/2)^(−2d/360), the periodic present value of Standard Securities Calculation
/// Methods, Volume 1 (Securities Industry Association, 1993). The buyer receives the coupons on 15 January 2026
/// (180 days), 15 July 2026 (360) and 15 January 2027 (540, with the principal), not the coupon on 15 July 2025.
/// Each expected figure is worked outside the code in Python's `decimal` to 40 digits from these formulas (the working
/// is in each test's comment); the tolerance, 1e-10 per 100, covers the rounding of a few powers and sums of doubles.
@DisplayName("The settlement cut-off of the remaining cash flows and yield to worst")
class SettlementCutoffTest {

    private static final double TOLERANCE = 1e-10;
    /// The yield solver's tolerance, `BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG`.
    private static final double YIELD_TOLERANCE = 1e-5;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);

    private static final LocalDate C0 = LocalDate.of(2025, 1, 15);
    private static final LocalDate C1 = LocalDate.of(2025, 7, 15);
    private static final LocalDate C2 = LocalDate.of(2026, 1, 15);
    private static final LocalDate C3 = LocalDate.of(2026, 7, 15);
    private static final LocalDate C4 = LocalDate.of(2027, 1, 15);

    /// 2.5 (1.03^-1 + 1.03^-2) + 102.5 × 1.03^-3: the price at 6% settled on 15 July 2025.
    private static final double PRICE_AT_6 = 98.58569432255265953893332918469114426568;
    /// 2.5 (1.01^-1 + 1.01^-2) + 102.5 × 1.01^-3: the price at 2% settled on 15 July 2025.
    private static final double PRICE_AT_2 = 104.4114778108533331521565057201730368116;

    private static CashflowSchedule bullet() {
        return CashflowSchedule.of(List.of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new FixedCoupon(COUPON, C2, C3), new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    /// Half the principal is repaid on 15 January 2026, the rest at maturity; the coupons after it are 1.25.
    private static CashflowSchedule amortizing() {
        return CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(C2, 50.0, 50.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static EmbeddedOption call(final double price, final LocalDate date) {
        return new EmbeddedFullCallOption(price, new EuropeanOptionStyle(date, 0), false);
    }

    private static double presentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double yield, final List<EmbeddedOption> options) {
        return CashflowYieldCalculations.presentValueFromYield(cashflows, tradeDate, settleDate, yield, BASIS,
                options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty());
    }

    @Test
    @DisplayName("the remaining cash flows leave out the coupon scheduled on the settlement date")
    void remainingLeavesOutTheCouponOnTheSettlementDate() {
        final CashflowSchedule remaining = bullet().remaining(C1, Scenario.empty());

        assertEquals(4, remaining.size());
        assertEquals(C2, remaining.getFirst().getScheduledDate());
        assertEquals(100.0, remaining.getOriginalNotional());
        assertEquals(presentValue(bullet(), C1, C1, 0.06, List.of()),
                presentValue(remaining, C1, C1, 0.06, List.of()), TOLERANCE);
    }

    @Test
    @DisplayName("the cash flows to a redemption leave out the coupon scheduled on the settlement date")
    void remainingToRedemptionLeavesOutTheCouponOnTheSettlementDate() {
        final List<Cashflow> remaining = ((ListCashflowSchedule) bullet()).remainingToRedemption(C1, C3, 100.0, 100.0);

        assertEquals(3, remaining.size());
        assertEquals(C2, remaining.get(0).getScheduledDate());
        assertEquals(C3, remaining.get(1).getScheduledDate());
        assertTrue(remaining.get(2).isFinalRedemption());
    }

    @Test
    @DisplayName("the price from yield to worst settled on a coupon date leaves out that coupon")
    void priceFromYieldToWorstLeavesOutTheCouponOnTheSettlementDate() {
        final double ytw = CashflowYieldToWorstCalculations.priceFromYieldToWorst(bullet(), 0.06, BASIS, C1, C1,
                PriceConvention.DIRTY_PRICE, List.of());

        assertEquals(PRICE_AT_6, ytw, TOLERANCE);
        assertEquals(presentValue(bullet(), C1, C1, 0.06, List.of()), ytw, TOLERANCE);
    }

    @Test
    @DisplayName("the yield to worst from a price settled on a coupon date leaves out that coupon")
    void yieldToWorstFromPriceLeavesOutTheCouponOnTheSettlementDate() {
        final double yield = CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bullet(), PRICE_AT_6, BASIS, C1,
                C1, PriceConvention.DIRTY_PRICE, List.of());

        assertEquals(0.06, yield, YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("yield to worst does not redeem on a call dated on the settlement date")
    void yieldToWorstIgnoresACallOnTheSettlementDate() {
        // Traded on 10 July 2025, so the call at 100 on 15 July 2025 is exercisable, but on the settlement date: it
        // redeems the seller, not the buyer, and the price is to maturity. It was 102.5, the call and that day's
        // coupon.
        final LocalDate trade = LocalDate.of(2025, 7, 10);
        final List<EmbeddedOption> options = List.of(call(100.0, C1));

        final double ytw = CashflowYieldToWorstCalculations.priceFromYieldToWorst(bullet(), 0.02, BASIS, trade, C1,
                PriceConvention.DIRTY_PRICE, options);
        // The date the price to worst redeems on, by the pricing engine on the cash flows: `PRICE` from the yield
        // under ONLY_OPTIMAL_CALLS (F-001 design section 11), which `calc`'s analysis gave until #74.
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty())
                        .setOptionConvention(OptionConventions.ONLY_OPTIMAL_CALLS).build())
                .analyze(CashflowInstrument.builder(bullet(), Markets.DEFAULT_BOND_MARKET, BASIS,
                        PriceConvention.DIRTY_PRICE).setOptions(options).setDiscountTo(Cashflow::getDate).build(),
                        new YieldQuote(0.02, trade, C1, Markets.DEFAULT_BOND_MARKET), Measures.PRICE,
                        Measures.REDEMPTION_DATE);
        final double yield = CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bullet(), PRICE_AT_2, BASIS, trade,
                C1, PriceConvention.DIRTY_PRICE, options);

        assertEquals(1, EmbeddedOption.remainingEvaluations(options, trade, OptionConventions.ONLY_OPTIMAL_CALLS)
                .size());
        assertEquals(PRICE_AT_2, ytw, TOLERANCE);
        assertEquals(presentValue(bullet(), trade, C1, 0.02, options), ytw, TOLERANCE);
        assertEquals(PRICE_AT_2, analysis.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(C4, analysis.get(Measures.REDEMPTION_DATE));
        assertEquals(0.02, yield, YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("yield to worst does not redeem on a call between the trade and settlement dates")
    void yieldToWorstIgnoresACallBeforeSettlement() {
        // Traded on 10 July 2025 with a call on 14 July: the call is before the buyer holds the bond.
        final LocalDate trade = LocalDate.of(2025, 7, 10);
        final List<EmbeddedOption> options = List.of(call(100.0, LocalDate.of(2025, 7, 14)));

        final double ytw = CashflowYieldToWorstCalculations.priceFromYieldToWorst(bullet(), 0.02, BASIS, trade, C1,
                PriceConvention.DIRTY_PRICE, options);

        assertEquals(PRICE_AT_2, ytw, TOLERANCE);
        assertEquals(presentValue(bullet(), trade, C1, 0.02, options), ytw, TOLERANCE);
    }

    @Test
    @DisplayName("a principal payment on the settlement date is the seller's, and the notional after it the buyer's")
    void principalOnTheSettlementDateIsTheSellers() {
        // Settled on 15 January 2026, the day half the principal is repaid: the buyer receives 1.25 on 15 July 2026
        // and 51.25 on 15 January 2027. 1.25 × 1.03^-1 + 51.25 × 1.03^-2 at 6%.
        final double expected = 49.52163257611461966255066453011593929682;

        final CashflowSchedule remaining = amortizing().remaining(C2, Scenario.empty());

        assertEquals(expected, presentValue(amortizing(), C2, C2, 0.06, List.of()), TOLERANCE);
        assertEquals(50.0, remaining.getOriginalNotional());
        assertEquals(C3, remaining.getFirst().getScheduledDate());
        assertEquals(expected, presentValue(remaining, C2, C2, 0.06, List.of()), TOLERANCE);
    }

    @Test
    @DisplayName("a maturity paid on the business day before its scheduled date is the buyer's on that day")
    void maturityPaidBeforeItsScheduledDateIsTheBuyers() {
        // Maturity is scheduled for Saturday 31 May 2025 and paid, with the last coupon, on Friday 30 May. Both are
        // judged by their scheduled date (F-006 design section 2, the user's decision on #46), so a trade settled on
        // 30 May receives the coupon of 100 × 0.05 × 180/360 = 2.5 and the principal of 100, paid that day: 102.5,
        // undiscounted. Yield to worst gave 100 (it dropped the coupon scheduled after the payment date).
        final LocalDate scheduled = LocalDate.of(2025, 5, 31);
        final LocalDate paid = LocalDate.of(2025, 5, 30);
        final LocalDate start = LocalDate.of(2024, 11, 30);
        final CashflowSchedule cashflows = CashflowSchedule.of(List.<Cashflow>of(
                new FixedCoupon(COUPON, new SchedulePeriod(start, scheduled, start, paid, start, scheduled,
                        PeriodLength.REGULAR)),
                new FullPrincipalPayment(paid, scheduled)), 100.0);

        final CashflowSchedule remaining = cashflows.remaining(paid, Scenario.empty());

        assertEquals(2, remaining.size());
        assertEquals(100.0, remaining.getOriginalNotional());
        assertEquals(102.5, presentValue(cashflows, paid, paid, 0.06, List.of()), TOLERANCE);
        assertEquals(102.5, CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows, 0.06, BASIS, paid, paid,
                PriceConvention.DIRTY_PRICE, List.of()), TOLERANCE);
    }
}
