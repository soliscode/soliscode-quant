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
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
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
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Yield to worst on an amortizing bond (#47): each cash flow is paid on the notional outstanding before it, from the
/// notional at settlement, and a redemption pays its price for the notional left at it, as the cash-flow present
/// value values them.
///
/// The bond: 5% semiannual coupons on 100, paid 15 January and 15 July from 15 January 2025 to maturity on 15 January
/// 2027, on the 30/360 day count of ISDA 2006 section 4.16(f). Half the principal (50) is repaid at par on 15 January
/// 2026 and the rest at maturity, so the coupon to 15 January 2026 is 100 × 0.05 × 180/360 = 2.5 and the two after it
/// are 50 × 0.05 × 180/360 = 1.25. It is callable in whole on 15 July 2026 at 101 per 100 of original notional, so a
/// call pays 101/100 × 50 = 50.5 for the 50 left. The yield basis is periodic, semiannual, on the same day count: a
/// cash flow d days (30/360) after settlement is discounted by (1 + y/2)^(−2d/360), the periodic present value of
/// Standard Securities Calculation Methods, Volume 1 (Securities Industry Association, 1993). Yield to worst is the
/// lower of the yields to call and to maturity, SSCM's yield to worst and MSRB Rule G-15(c)'s "lower of" rule (F-006
/// sources).
///
/// Settled on 15 July 2025, before the principal payment, the buyer receives 2.5 + 50 at 180 days, then to maturity
/// 1.25 at 360 and 1.25 + 50 at 540 days, or to the call 1.25 + 50.5 at 360 days. Settled on 15 March 2026, after it,
/// the notional at settlement is 50, and the buyer receives to maturity 1.25 at 120 days and 51.25 at 300, or to the
/// call 51.75 at 120 days. Each expected figure is worked outside the code in Python's `decimal` to 40 digits from
/// these formulas (the working is in each figure's comment). Prices are dirty, so no accrued interest enters them.
/// The tolerance, 1e-10 per 100, covers the rounding of a few powers and sums of doubles; a yield solved from a price
/// is checked to the solver's tolerance.
@DisplayName("Yield to worst on an amortizing bond")
class YieldToWorstNotionalTest {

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
    /// A settlement after the principal payment, 120 days (30/360) before the call date.
    private static final LocalDate AFTER = LocalDate.of(2026, 3, 15);

    /// 52.5 × 1.03^-1 + 1.25 × 1.03^-2 + 51.25 × 1.03^-3: to maturity at 6%, settled before the principal payment.
    private static final double MATURITY_BEFORE_AT_6 = 99.05012871467438802189384905836498960857;
    /// 52.5 × 1.01^-1 + 51.75 × 1.01^-2: to the call at 2%, settled before the principal payment.
    private static final double CALL_BEFORE_AT_2 = 102.7105185766101362611508675620037251250;
    /// 1.25 × 1.03^(-2/3) + 51.25 × 1.03^(-5/3): to maturity at 6%, settled after the principal payment.
    private static final double MATURITY_AFTER_AT_6 = 50.01197765943993311225065426907619840737;
    /// 51.75 × 1.01^(-2/3): to the call at 2%, settled after the principal payment.
    private static final double CALL_AFTER_AT_2 = 51.40784967653773867511675244522281626019;

    /// Half the principal is repaid on 15 January 2026, the rest at maturity by a full principal payment.
    private static CashflowSchedule amortizing() {
        return CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(C2, 50.0, 50.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    /// The same bond with its last principal paid by a partial principal payment of the 50 left.
    private static CashflowSchedule amortizingToTheEnd() {
        return CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(C2, 50.0, 50.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new PartialPrincipalPayment(C4, 50.0, 50.0)), 100.0);
    }

    private static List<EmbeddedOption> callAt101() {
        return List.of(new EmbeddedFullCallOption(101.0, new EuropeanOptionStyle(C3, 0), false));
    }

    private static double presentValue(final CashflowSchedule cashflows, final LocalDate settleDate,
            final double yield, final List<EmbeddedOption> options) {
        return CashflowYieldCalculations.presentValueFromYield(cashflows, settleDate, settleDate, yield, BASIS,
                options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty());
    }

    private static double priceFromYieldToWorst(final CashflowSchedule cashflows, final LocalDate settleDate,
            final double yield, final List<EmbeddedOption> options) {
        return CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows, yield, BASIS, settleDate, settleDate,
                PriceConvention.DIRTY_PRICE, options);
    }

    @Test
    @DisplayName("without options, settled before the principal payment, the coupons after it are on the notional left")
    void priceWithoutOptionsBeforeThePrincipalPayment() {
        final double price = priceFromYieldToWorst(amortizing(), C1, 0.06, List.of());

        assertEquals(MATURITY_BEFORE_AT_6, price, TOLERANCE);
        assertEquals(presentValue(amortizing(), C1, 0.06, List.of()), price, TOLERANCE);
    }

    @Test
    @DisplayName("without options, settled after the principal payment, the notional at settlement is what is left")
    void priceWithoutOptionsAfterThePrincipalPayment() {
        final double price = priceFromYieldToWorst(amortizing(), AFTER, 0.06, List.of());

        assertEquals(MATURITY_AFTER_AT_6, price, TOLERANCE);
        assertEquals(presentValue(amortizing(), AFTER, 0.06, List.of()), price, TOLERANCE);
    }

    @Test
    @DisplayName("a last principal paid by a partial payment redeems the notional left at par")
    void priceWhenTheLastPrincipalIsAPartialPayment() {
        assertEquals(MATURITY_BEFORE_AT_6, priceFromYieldToWorst(amortizingToTheEnd(), C1, 0.06, List.of()),
                TOLERANCE);
        assertEquals(MATURITY_AFTER_AT_6, priceFromYieldToWorst(amortizingToTheEnd(), AFTER, 0.06, List.of()),
                TOLERANCE);
    }

    @Test
    @DisplayName("callable, settled before the principal payment, the worst agrees with the present value")
    void priceWithACallBeforeThePrincipalPayment() {
        // At 6% maturity is the worst (99.050 against 99.750 to the call); at 2% the call (102.711 against 102.948).
        assertEquals(MATURITY_BEFORE_AT_6, priceFromYieldToWorst(amortizing(), C1, 0.06, callAt101()), TOLERANCE);
        assertEquals(CALL_BEFORE_AT_2, priceFromYieldToWorst(amortizing(), C1, 0.02, callAt101()), TOLERANCE);
        assertEquals(presentValue(amortizing(), C1, 0.06, callAt101()),
                priceFromYieldToWorst(amortizing(), C1, 0.06, callAt101()), TOLERANCE);
        assertEquals(presentValue(amortizing(), C1, 0.02, callAt101()),
                priceFromYieldToWorst(amortizing(), C1, 0.02, callAt101()), TOLERANCE);
    }

    /// The amortizing bond as the pricing engine prices it (F-001 requirements R-04): what `calc`'s analysis methods
    /// of the yield to worst gave until #74, on the same walks (design sections 11 and 22.4).
    private static CashflowInstrument instrument(final List<EmbeddedOption> options) {
        return CashflowInstrument.builder(amortizing(), Markets.DEFAULT_BOND_MARKET, BASIS,
                PriceConvention.DIRTY_PRICE).setOptions(options).setDiscountTo(Cashflow::getDate).build();
    }

    /// The price to worst at a yield, settled on a date, and the redemption it prices to: `PRICE` from the yield
    /// under `ONLY_OPTIMAL_CALLS` (design section 11).
    private static Analysis priceToWorst(final double yield, final LocalDate settle) {
        return PricingEngine.of(PricingContext.builder(Scenario.empty())
                        .setOptionConvention(OptionConventions.ONLY_OPTIMAL_CALLS).build())
                .analyze(instrument(callAt101()), new YieldQuote(yield, settle, settle, Markets.DEFAULT_BOND_MARKET),
                        Measures.PRICE, Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE);
    }

    @Test
    @DisplayName("callable, settled after the principal payment, the worst agrees with the present value")
    void priceWithACallAfterThePrincipalPayment() {
        // At 6% maturity is the worst (50.012 against 50.740 to the call); at 2% the call (51.408 against 51.649).
        assertEquals(MATURITY_AFTER_AT_6, priceFromYieldToWorst(amortizing(), AFTER, 0.06, callAt101()), TOLERANCE);
        assertEquals(CALL_AFTER_AT_2, priceFromYieldToWorst(amortizing(), AFTER, 0.02, callAt101()), TOLERANCE);
        assertEquals(presentValue(amortizing(), AFTER, 0.06, callAt101()),
                priceFromYieldToWorst(amortizing(), AFTER, 0.06, callAt101()), TOLERANCE);
        assertEquals(presentValue(amortizing(), AFTER, 0.02, callAt101()),
                priceFromYieldToWorst(amortizing(), AFTER, 0.02, callAt101()), TOLERANCE);
    }

    @Test
    @DisplayName("the price analysis reports the worst redemption and its price for the original notional")
    void priceAnalysisReportsTheWorstRedemption() {
        final Analysis toCall = priceToWorst(0.02, AFTER);
        final Analysis toMaturity = priceToWorst(0.06, AFTER);

        assertEquals(CALL_AFTER_AT_2, toCall.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(C3, toCall.get(Measures.REDEMPTION_DATE));
        assertEquals(101.0, toCall.getDouble(Measures.REDEMPTION_PRICE), TOLERANCE);
        assertEquals(MATURITY_AFTER_AT_6, toMaturity.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(C4, toMaturity.get(Measures.REDEMPTION_DATE));
        assertEquals(100.0, toMaturity.getDouble(Measures.REDEMPTION_PRICE), TOLERANCE);
    }

    @Test
    @DisplayName("the yield to worst from a price is the yield that gives it, before and after the principal payment")
    void yieldToWorstFromPrice() {
        // At the price to the call at 2%, the yield to maturity is above 2% (102.948 at 2% is above it), so the
        // worst is the yield to the call, 2%; at the price to maturity at 6% the yield to the call is above 6%.
        assertEquals(0.02, CashflowYieldToWorstCalculations.yieldToWorstFromPrice(amortizing(), CALL_BEFORE_AT_2,
                BASIS, C1, C1, PriceConvention.DIRTY_PRICE, callAt101()), YIELD_TOLERANCE);
        assertEquals(0.06, CashflowYieldToWorstCalculations.yieldToWorstFromPrice(amortizing(), MATURITY_BEFORE_AT_6,
                BASIS, C1, C1, PriceConvention.DIRTY_PRICE, callAt101()), YIELD_TOLERANCE);
        assertEquals(0.02, CashflowYieldToWorstCalculations.yieldToWorstFromPrice(amortizing(), CALL_AFTER_AT_2,
                BASIS, AFTER, AFTER, PriceConvention.DIRTY_PRICE, callAt101()), YIELD_TOLERANCE);

        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(
                instrument(callAt101()), new PriceQuote(MATURITY_AFTER_AT_6, AFTER, AFTER, Markets.DEFAULT_BOND_MARKET),
                Measures.YIELD_TO_WORST, Measures.WORST_DATE);
        assertEquals(0.06, analysis.getDouble(Measures.YIELD_TO_WORST), YIELD_TOLERANCE);
        assertEquals(C4, analysis.get(Measures.WORST_DATE));
    }

    @Test
    @DisplayName("a call on a principal payment's date redeems the notional before it, as the present value does")
    void callOnThePrincipalPaymentDate() {
        // Callable on 15 January 2026, the date of the partial principal payment, at 101: the call redeems the 100
        // outstanding before that payment, with the coupon of 2.5 on its date, so the buyer receives 2.5 + 101 at 180
        // days. At 2%: 103.5 × 1.01^-1 = 102.4752475247524752475247524752475247525, below the 102.948 to maturity.
        // At 6% maturity is the worst, 99.050 (above), against 103.5 × 1.03^-1 = 100.485 to the call.
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(101.0, new EuropeanOptionStyle(C2, 0),
                false));

        assertEquals(102.4752475247524752475247524752475247525, priceFromYieldToWorst(amortizing(), C1, 0.02, call),
                TOLERANCE);
        assertEquals(presentValue(amortizing(), C1, 0.02, call), priceFromYieldToWorst(amortizing(), C1, 0.02, call),
                TOLERANCE);
        assertEquals(MATURITY_BEFORE_AT_6, priceFromYieldToWorst(amortizing(), C1, 0.06, call), TOLERANCE);
        assertEquals(presentValue(amortizing(), C1, 0.06, call), priceFromYieldToWorst(amortizing(), C1, 0.06, call),
                TOLERANCE);
    }

    /// The bond paid the other way: its price to worst is the lowest in size, and its yield to worst is the same.
    @Test
    @DisplayName("a negative notional has the positive one's worst redemption")
    void negativeNotional() {
        final CashflowSchedule negative = CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1),
                new FixedCoupon(COUPON, C1, C2), new PartialPrincipalPayment(C2, -50.0, -50.0),
                new FixedCoupon(COUPON, C2, C3), new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)),
                -100.0);

        assertEquals(-MATURITY_BEFORE_AT_6, priceFromYieldToWorst(negative, C1, 0.06, callAt101()), TOLERANCE);
        assertEquals(-CALL_BEFORE_AT_2, priceFromYieldToWorst(negative, C1, 0.02, callAt101()), TOLERANCE);
        assertEquals(0.02, CashflowYieldToWorstCalculations.yieldToWorstFromPrice(negative, -CALL_BEFORE_AT_2, BASIS,
                C1, C1, PriceConvention.DIRTY_PRICE, callAt101()), YIELD_TOLERANCE);
    }
}
