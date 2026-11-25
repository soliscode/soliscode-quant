/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedMandatoryTender;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.CashflowInstrument;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.pricing.TimeMeasure;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The options in the walk (F-006 design section 3.5; requirements D-5, D-6, R-19): which cashflows a redemption
/// cuts off, certain redemptions, the days of notice after trade, a call and a put on one date, ties, and the
/// redemption price.
///
/// The bond, as in `CashflowPresentValueWalkTest`: 5% semiannual coupons on 100, paid 15 January and 15 July from
/// 15 January 2025 to maturity on 15 January 2027, each 100 × 0.05 × 180/360 = 2.5 on the 30/360 day count of ISDA
/// 2006 section 4.16(f), accruing 2.5 × days/180. Settled 1 March 2025, the coupon dates are 134, 314, 494 and 674
/// days (30/360) away. The periodic basis discounts a cashflow d days away by (1 + y/2)^(−2d/360). Each expected
/// figure is worked outside the code in Python's `decimal` to 40 digits from these formulas, the working in its
/// comment; the tolerance, 1e-10 per 100, covers the rounding of a few powers and sums of doubles.
@DisplayName("The options in the walk")
class CashflowPresentValueOptionsTest {

    private static final double TOLERANCE = 1e-10;
    /// The redemption price is rebuilt from the redemption cashflow, its cash per unit of notional times the original
    /// notional (price / 100 × 100), which may round by an ulp or two.
    private static final double PRICE_TOLERANCE = 1e-12;

    private static final InterestRateBasis PERIODIC = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    /// The coupons accrue on a `SIMPLE` basis, so each regular one pays exactly 100 × 0.05 × 180/360 = 2.5, the
    /// figure the expected values are worked with: a fixed coupon follows its basis's compounding (F-006 design
    /// section 10.1), and on the `PERIODIC` basis (1.025)^1 − 1 is 0.025 only to within rounding, which would break
    /// the exact tie of [#tieReportsTheLaterDate()].
    private static final FixedRate COUPON = new FixedRate(0.05, PERIODIC.withCompounding(CompoundingMethod.SIMPLE));

    private static final LocalDate C0 = LocalDate.of(2025, 1, 15);
    private static final LocalDate C1 = LocalDate.of(2025, 7, 15);
    private static final LocalDate C2 = LocalDate.of(2026, 1, 15);
    private static final LocalDate C3 = LocalDate.of(2026, 7, 15);
    private static final LocalDate C4 = LocalDate.of(2027, 1, 15);
    private static final LocalDate SETTLE = LocalDate.of(2025, 3, 1);

    private static CashflowSchedule bullet() {
        return CashflowSchedule.of(List.of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new FixedCoupon(COUPON, C2, C3), new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static EmbeddedOption call(final double price, final LocalDate date) {
        return new EmbeddedFullCallOption(price, new EuropeanOptionStyle(date, 0), false);
    }

    private static PVAnalysis<Double> walk(final CashflowSchedule cashflows, final LocalDate trade,
            final LocalDate settle, final double yield, final List<EmbeddedOption> options,
            final OptionConvention convention) {
        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, trade, settle, options,
                convention, Scenario.empty(), (from, to) -> PERIODIC.discountFactor(yield, from, to),
                (from, to) -> PERIODIC.discountFactor(yield, from, to), Cashflow::getDate, PERIODIC.getDayCount());
    }

    private static PVAnalysis<Double> walk(final double yield, final List<EmbeddedOption> options,
            final OptionConvention convention) {
        return walk(bullet(), SETTLE, SETTLE, yield, options, convention);
    }

    /// The price, redemption date and redemption price at a yield on [#PERIODIC], dirty, settled on [#SETTLE], by the
    /// pricing engine on the cash flows (F-001 requirements R-04): what `calc`'s analysis methods gave until #74, on
    /// the same compiled walk (design section 22.4). A zero's cash flows take the discount-bond time measure, with no
    /// period dates, as `DiscountBondYieldCalculations`' maturity form measures them.
    private static Analysis priced(final CashflowSchedule cashflows, final boolean zero, final double yield,
            final List<EmbeddedOption> options, final OptionConvention convention) {
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final CashflowInstrument.Builder builder = CashflowInstrument.builder(cashflows, market, PERIODIC,
                PriceConvention.DIRTY_PRICE).setOptions(options).setDiscountTo(Cashflow::getDate);
        if (zero) {
            builder.setTimeMeasure(TimeMeasure.discountBond(List.of(),
                    market.getMarketConvention().getZeroCouponConvention()));
        }
        return PricingEngine.of(PricingContext.builder(Scenario.empty()).setOptionConvention(convention).build())
                .analyze(builder.build(), new YieldQuote(yield, SETTLE, SETTLE, market), Measures.PRICE,
                        Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE);
    }

    /// A zero of 100 at [#C4], as `DiscountBondYieldCalculations`' maturity form prices it.
    private static CashflowSchedule zeroAtC4() {
        return CashflowSchedule.of(List.of(new FullPrincipalPayment(C4)), 100.0);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The cut-off at a redemption is the scheduled date (RELEASES.md, "Coupons are owed by their scheduled date")
    // ---------------------------------------------------------------------------------------------------------------

    /// A bond whose coupon for the period ending Saturday 15 August 2026 is paid on Monday 17 August: coupons on 100
    /// at 5% from 15 August 2025, 15 February and 15 August, maturity 15 February 2027. Settled 1 March 2026, 15
    /// August is 164 days (30/360) away, 17 August 166 and maturity 344.
    private static CashflowSchedule saturdayCoupon() {
        final LocalDate feb2026 = LocalDate.of(2026, 2, 15);
        final LocalDate aug2026 = LocalDate.of(2026, 8, 15);
        final LocalDate feb2027 = LocalDate.of(2027, 2, 15);
        final SchedulePeriod adjusted = new SchedulePeriod(feb2026, aug2026, feb2026, LocalDate.of(2026, 8, 17),
                feb2026, aug2026, PeriodLength.REGULAR);
        return CashflowSchedule.of(List.of(new FixedCoupon(COUPON, LocalDate.of(2025, 8, 15), feb2026),
                new FixedCoupon(COUPON, adjusted), new FixedCoupon(COUPON, aug2026, feb2027),
                new FullPrincipalPayment(feb2027)), 100.0);
    }

    @Test
    @DisplayName("a coupon paid after a call date but scheduled before it is common to both branches")
    void couponPaidAfterCallIsKept() {
        // The call at 100 on Monday 17 August 2026, at 2%: the coupon scheduled on 15 August is owed before the call
        // and paid with it on 17 August, and the call pays 2.5 * 2/180 accrued from 15 August:
        //   2.5 * 1.01^(-2*166/360) + (100 + 2.5*2/180) * 1.01^(-2*166/360) = 101.5912.
        // (By payment date the coupon would be dropped on exercise: (100 + 2.5*2/180) * 1.01^(-2*166/360) = 99.1141.)
        // Exercised: the continuation from the call, 102.5 * 1.01^(-2*344/360) at settlement, is worth
        // 102.5 * 1.01^(-2*178/360) - 2.5*2/180 = 101.4686 > 100 on the call date.
        final LocalDate monday = LocalDate.of(2026, 8, 17);
        final PVAnalysis<Double> pva = walk(saturdayCoupon(), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 1),
                0.02, List.of(call(100.0, monday)), OptionConventions.ALL_OPTIMAL);
        assertEquals(101.5912437982823384788770523922271530117, pva.getPresentValue(), TOLERANCE);
        assertEquals(monday, pva.getRedemptionDate());
    }

    @Test
    @DisplayName("a coupon for a period ending on a Saturday stays with a call on that Saturday")
    void couponScheduledOnCallDateStaysWithIt() {
        // The call at 100 on Saturday 15 August 2026 pays that day's coupon with its price:
        // 102.5 * 1.01^(-2*164/360). Exercised: (2.5 * 1.01^(-2*166/360) + 102.5 * 1.01^(-2*344/360)) /
        // 1.01^(-2*164/360) - 2.5 = 101.48 > 100.
        final LocalDate saturday = LocalDate.of(2026, 8, 15);
        final PVAnalysis<Double> pva = walk(saturdayCoupon(), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 1),
                0.02, List.of(call(100.0, saturday)), OptionConventions.ALL_OPTIMAL);
        assertEquals(101.5749491825602029774955770753749395411, pva.getPresentValue(), TOLERANCE);
        assertEquals(saturday, pva.getRedemptionDate());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Certain redemptions (G-15(c)(iv)(C) and (E); requirements D-5)
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("an earlier call that is not defeased is chosen before a pre-refunding when it is cheaper")
    void earlierCallBeforePrerefunding() {
        // Pre-refunded at 100 on 15 July 2026, callable at 101 on 15 January 2026. At 2%:
        //   the call: 2.5 * 1.01^(-2*134/360) + 103.5 * 1.01^(-2*314/360) = 104.2005;
        //   the pre-refunding: 2.5 (1.01^(-2*134/360) + 1.01^(-2*314/360)) + 102.5 * 1.01^(-2*494/360) = 104.6773.
        final List<EmbeddedOption> options = List.of(new EmbeddedPrerefunding(C3, 100.0), call(101.0, C2));
        final PVAnalysis<Double> pva = walk(0.02, options, OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(104.2005196117046465925654427518578912393, pva.getPresentValue(), TOLERANCE);
        assertEquals(C2, pva.getRedemptionDate());
        assertEquals(101.0, pva.getRedemptionPrice(), PRICE_TOLERANCE);
        // At 6% the pre-refunding is the cheaper, 99.3332 against the call's 100.7440, and the call is not chosen.
        final PVAnalysis<Double> at6 = walk(0.06, options, OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(99.33322221583505634047416247522714256885, at6.getPresentValue(), TOLERANCE);
        assertEquals(C3, at6.getRedemptionDate());
        assertEquals(100.0, at6.getRedemptionPrice(), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a pre-refunded bond under ALL_NEVER is priced to its pre-refunding")
    void prerefundingUnderAllNever() {
        // The same bond at 2% with no option exercised but the certain one: 104.6773 (above), not the maturity's
        // 106.1225.
        final List<EmbeddedOption> options = List.of(new EmbeddedPrerefunding(C3, 100.0), call(101.0, C2));
        final PVAnalysis<Double> pva = walk(0.02, options, OptionConventions.ALL_NEVER);
        assertEquals(104.6773196808993795443992113329501552693, pva.getPresentValue(), TOLERANCE);
        assertEquals(C3, pva.getRedemptionDate());
        assertEquals(100.0, pva.getRedemptionPrice(), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a mandatory tender is priced to its date and price under every convention")
    void mandatoryTender() {
        // G-15(c)(iv)(C): the tender date and dollar price of redemption in lieu of maturity. Tendered at 100 on
        // 15 July 2026, at 2%: 104.6773 (above), under ALL_NEVER, ALL_OPTIMAL and ONLY_OPTIMAL_CALLS.
        final List<EmbeddedOption> tender = List.of(new EmbeddedMandatoryTender(C3, 100.0));
        for (final OptionConvention convention : List.of(OptionConventions.ALL_NEVER, OptionConventions.ALL_OPTIMAL,
                OptionConventions.ONLY_OPTIMAL_CALLS)) {
            final PVAnalysis<Double> pva = walk(0.02, tender, convention);
            assertEquals(104.6773196808993795443992113329501552693, pva.getPresentValue(), TOLERANCE);
            assertEquals(C3, pva.getRedemptionDate());
            assertEquals(100.0, pva.getRedemptionPrice(), PRICE_TOLERANCE);
        }
    }

    @Test
    @DisplayName("a zero's pre-refunding is exercised under ALL_NEVER")
    void zeroPrerefundingUnderAllNever() {
        // A zero of 100 at 15 January 2027 pre-refunded at 100 on 15 January 2026, at 6%: 100 * 1.03^(-2*314/360).
        final Analysis analysis = priced(zeroAtC4(), true, 0.06, List.of(new EmbeddedPrerefunding(C2, 100.0)),
                OptionConventions.ALL_NEVER);
        assertEquals(94.97431604567099599283225678691691920653, analysis.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(C2, analysis.get(Measures.REDEMPTION_DATE));
        assertEquals(100.0, analysis.getDouble(Measures.REDEMPTION_PRICE), PRICE_TOLERANCE);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Notice (requirements D-6)
    // ---------------------------------------------------------------------------------------------------------------

    /// MSRB Rule G-15(a)(i)(A)(5)(c)(iv)(B):
    ///
    /// > (B) Continuously callable securities. For those securities that, at the time of trade, are subject to a
    /// > notice of a pricing call at any time, the yield to call or dollar price to call shall be computed based upon
    /// > the assumption that a notice of call may be issued on the day after trade date or on any subsequent date.
    @Test
    @DisplayName("a continuously callable bond's call is after the day of notice after trade and the notice days")
    void continuouslyCallableWithNoticeAfterTrade() {
        // Callable at 100 at any time from 1 January 2025, 20 days' notice, notice issued the day after the trade on
        // 1 March 2025: the call is on 22 March 2025, 21 days (30/360) away, paying 2.5 * 67/180 accrued from
        // 15 January. At 2%: (100 + 2.5*67/180) * 1.01^(-2*21/360) = 100.8135.
        final EmbeddedOption afterTrade = new EmbeddedFullCallOption(100.0,
                new AmericanOptionStyle(LocalDate.of(2025, 1, 1), C4, 20, 1), false);
        final PVAnalysis<Double> pva = walk(0.02, List.of(afterTrade), OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(100.8134560883350999672578365169169894438, pva.getPresentValue(), TOLERANCE);
        assertEquals(LocalDate.of(2025, 3, 22), pva.getRedemptionDate());
        // With no day after trade the call is on 21 March, 20 days away with 66 days accrued: (100 + 2.5*66/180) *
        // 1.01^(-2*20/360).
        final PVAnalysis<Double> onTradeDate = walk(0.02, List.of(afterTrade.withNoticeAfterTradeDays(0)),
                OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(100.8051556295724499235130945472551158444, onTradeDate.getPresentValue(), TOLERANCE);
        assertEquals(LocalDate.of(2025, 3, 21), onTradeDate.getRedemptionDate());
    }

    // ---------------------------------------------------------------------------------------------------------------
    // A call and a put on one date, ties, and the redemption price (design section 3.5, requirements D-5, R-19)
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("a call and a put on the same date: the call is decided first")
    void callDecidedBeforePut() {
        // Callable at 100.5 and puttable at 101 on 15 January 2026, at 6%. The continuation there, (2.5 *
        // 1.03^(-2*494/360) + 102.5 * 1.03^(-2*674/360)) / 1.03^(-2*314/360) = 99.0433, is below the put, so the
        // holder would put at 101; the issuer, deciding first, calls at 100.5 instead:
        //   2.5 * 1.03^(-2*134/360) + 103 * 1.03^(-2*314/360) = 100.2691.
        // (Deciding the put first would give the put's 100.7440.) The list's order does not matter.
        final EmbeddedOption put = new EmbeddedPutOption(101.0, new EuropeanOptionStyle(C2, 0), false);
        final EmbeddedOption call = call(100.5, C2);
        for (final List<EmbeddedOption> options : List.of(List.of(put, call), List.of(call, put))) {
            final PVAnalysis<Double> pva = walk(0.06, options, OptionConventions.ALL_OPTIMAL);
            assertEquals(100.2691341652171540194326551027875374523, pva.getPresentValue(), TOLERANCE);
            assertEquals(C2, pva.getRedemptionDate());
            assertEquals(100.5, pva.getRedemptionPrice(), PRICE_TOLERANCE);
        }
    }

    @Test
    @DisplayName("a put alone is exercised to its date and price")
    void putReportsItsPrice() {
        // Puttable at 101 on 15 January 2026, at 6%: 2.5 * 1.03^(-2*134/360) + 103.5 * 1.03^(-2*314/360).
        final EmbeddedOption put = new EmbeddedPutOption(101.0, new EuropeanOptionStyle(C2, 0), false);
        final PVAnalysis<Double> pva = walk(0.06, List.of(put), OptionConventions.ALL_OPTIMAL);
        assertEquals(100.7440057454455089993968163867221220483, pva.getPresentValue(), TOLERANCE);
        assertEquals(C2, pva.getRedemptionDate());
        assertEquals(101.0, pva.getRedemptionPrice(), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("two redemptions at the same price report the later date")
    void tieReportsTheLaterDate() {
        // At a yield of zero every discount factor is 1, so the sums are exact: the call at 102.5 on 15 January 2026
        // gives 2.5 + 2.5 + 102.5 = 107.5 and the call at 100 on 15 July 2026 gives 2.5 * 3 + 100 = 107.5; the
        // maturity gives 110. The earlier call ties with the later and is not exercised, which a strict comparison
        // decides; the tolerance is zero since every figure is a sum of halves.
        final PVAnalysis<Double> pva = walk(0.0, List.of(call(102.5, C2), call(100.0, C3)),
                OptionConventions.ALL_OPTIMAL);
        assertEquals(107.5, pva.getPresentValue(), 0.0);
        assertEquals(C3, pva.getRedemptionDate());
        assertEquals(100.0, pva.getRedemptionPrice(), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a zero's call at the continuation's value is a tie, and the maturity is reported")
    void zeroTieReportsMaturity() {
        // At a yield of zero the zero of 100 is worth 100 on any date; a call at 100 ties and is not exercised, a
        // call at 99.5 is. The figures are exact.
        final Analysis tie = priced(zeroAtC4(), true, 0.0, List.of(call(100.0, C2)), OptionConventions.ALL_OPTIMAL);
        assertEquals(100.0, tie.getDouble(Measures.PRICE), 0.0);
        assertEquals(C4, tie.get(Measures.REDEMPTION_DATE));
        assertEquals(100.0, tie.getDouble(Measures.REDEMPTION_PRICE), PRICE_TOLERANCE);
        final Analysis called = priced(zeroAtC4(), true, 0.0, List.of(call(99.5, C2)), OptionConventions.ALL_OPTIMAL);
        assertEquals(99.5, called.getDouble(Measures.PRICE), 0.0);
        assertEquals(C2, called.get(Measures.REDEMPTION_DATE));
        assertEquals(99.5, called.getDouble(Measures.REDEMPTION_PRICE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("the yield analysis shows the redemption's date and price")
    void yieldAnalysisShowsRedemptionPrice() {
        // To maturity the price of redemption is par; to the call at 101 on 15 January 2026, chosen at 2% (above),
        // the call price.
        final Analysis toMaturity = priced(bullet(), false, 0.02, List.of(), OptionConventions.ALL_NEVER);
        assertEquals(C4, toMaturity.get(Measures.REDEMPTION_DATE));
        assertEquals(100.0, toMaturity.getDouble(Measures.REDEMPTION_PRICE), PRICE_TOLERANCE);
        final Analysis toCall = priced(bullet(), false, 0.02, List.of(call(101.0, C2)),
                OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(104.2005196117046465925654427518578912393, toCall.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(C2, toCall.get(Measures.REDEMPTION_DATE));
        assertEquals(101.0, toCall.getDouble(Measures.REDEMPTION_PRICE), PRICE_TOLERANCE);
    }
}
