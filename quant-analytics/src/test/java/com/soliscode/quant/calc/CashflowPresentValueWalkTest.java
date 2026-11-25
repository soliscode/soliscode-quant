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
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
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
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.daycount.IssueDateDayCount;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The option walk valued from settlement (F-006 design sections 2, 3.2 to 3.4 and 7; requirements D-1, D-11, R-06,
/// R-15).
///
/// The bond: 5% semiannual coupons on 100, paid 15 January and 15 July from 15 January 2025 to maturity on 15 January
/// 2027, each 100 × 0.05 × 180/360 = 2.5 on the 30/360 day count of ISDA 2006 section 4.16(f); a coupon accrues
/// 2.5 × days/180 (2.5 × 120/180 to 15 May). The periodic basis discounts a cashflow d days (30/360) after settlement
/// by (1 + y/2)^(−2d/360); the street convention's basis (*Standard Securities Calculation Methods*, as MSRB Rule
/// G-33(b)(i)(B)(1) states it) adds a final period discounted with simple interest, 1/(1 + y·d/360), which is
/// (1 + ((E − A)/E)·(Y/M)) with E = 180 and M = 2. Each expected figure is worked outside the code in Python's
/// `decimal` to 40 digits from these formulas, the working in its comment; the tolerance, 1e-10 per 100, covers the
/// rounding of a few powers and sums of doubles.
@DisplayName("The option walk valued from settlement")
class CashflowPresentValueWalkTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis PERIODIC = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final InterestRateBasis STREET = PERIODIC.withFinalPeriodBasis(
            new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));
    private static final FixedRate COUPON = new FixedRate(0.05, PERIODIC);

    private static final LocalDate C0 = LocalDate.of(2025, 1, 15);
    private static final LocalDate C1 = LocalDate.of(2025, 7, 15);
    private static final LocalDate C2 = LocalDate.of(2026, 1, 15);
    private static final LocalDate C3 = LocalDate.of(2026, 7, 15);
    private static final LocalDate C4 = LocalDate.of(2027, 1, 15);
    private static final LocalDate MAY_2026 = LocalDate.of(2026, 5, 15);

    /// Settlement in the first period: the coupon dates are 134, 314, 494 and 674 days away, 15 May 2026 434.
    private static final LocalDate SETTLE = LocalDate.of(2025, 3, 1);
    /// Settlement in the period from 15 January to 15 July 2026: 15 May is 74 days away, 15 July 134, maturity 314.
    private static final LocalDate SETTLE_2026 = LocalDate.of(2026, 3, 1);
    /// Settlement in the final period: maturity is 134 days away.
    private static final LocalDate SETTLE_FINAL = LocalDate.of(2026, 9, 1);

    private static CashflowSchedule bullet() {
        return CashflowSchedule.of(List.of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new FixedCoupon(COUPON, C2, C3), new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static EmbeddedOption call(final double price, final LocalDate date) {
        return new EmbeddedFullCallOption(price, new EuropeanOptionStyle(date, 0), false);
    }

    private static PVAnalysis<Double> walk(final CashflowSchedule cashflows, final LocalDate settle,
            final double yield, final InterestRateBasis basis, final List<EmbeddedOption> options,
            final OptionConvention convention) {
        final InterestRateBasis last = basis.getFinalPeriodBasis().orElse(basis);
        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, settle, settle, options,
                convention, Scenario.empty(), (from, to) -> basis.discountFactor(yield, from, to),
                (from, to) -> last.discountFactor(yield, from, to), Cashflow::getDate, basis.getDayCount());
    }

    private static double price(final CashflowSchedule cashflows, final LocalDate settle, final double yield,
            final InterestRateBasis basis, final List<EmbeddedOption> options, final OptionConvention convention) {
        return CashflowYieldCalculations.priceFromYield(cashflows, settle, settle, yield, basis, options, convention,
                PriceConvention.DIRTY_PRICE, Scenario.empty(), Cashflow::getDate);
    }

    @Test
    @DisplayName("a call not exercised leaves the price to maturity, on a periodic basis")
    void uncalledCallLeavesPeriodicPrice() {
        // At 6% the call at 110 is not exercised: 2.5 (1.03^(-2*134/360) + 1.03^(-2*314/360)
        //   + 1.03^(-2*494/360)) + 102.5 * 1.03^(-2*674/360).
        final double expected = 98.88561020694792750649908350083315199855;
        assertEquals(expected, price(bullet(), SETTLE, 0.06, PERIODIC, List.of(), OptionConventions.ALL_OPTIMAL),
                TOLERANCE);
        assertEquals(expected, price(bullet(), SETTLE, 0.06, PERIODIC, List.of(call(110.0, C2)),
                OptionConventions.ALL_OPTIMAL), TOLERANCE);
    }

    @Test
    @DisplayName("a call not exercised leaves the price to maturity, on a basis with a simple final period")
    void uncalledCallLeavesStreetPrice() {
        // Settled in the final period, with a call at 110 on 15 November 2026 not exercised at 6%:
        // 102.5 / (1 + 0.06 * 134/360).
        final double expected = 100.2608412129116400391261819367460058690;
        final List<EmbeddedOption> call = List.of(call(110.0, LocalDate.of(2026, 11, 15)));
        assertEquals(expected, price(bullet(), SETTLE_FINAL, 0.06, STREET, List.of(), OptionConventions.ALL_OPTIMAL),
                TOLERANCE);
        assertEquals(expected, price(bullet(), SETTLE_FINAL, 0.06, STREET, call, OptionConventions.ALL_OPTIMAL),
                TOLERANCE);
    }

    @Test
    @DisplayName("a call inside the settlement's period is discounted with the final-period basis")
    void callInSettlementPeriodIsSimple() {
        // The call at 100 on 15 May 2026 pays 2.5 * 120/180 accrued: (100 + 2.5*120/180) / (1 + 0.02 * 74/360)
        //   = 101.2504. It is exercised: the continuation, 2.5 * 1.01^(-2*134/360) + 102.5 * 1.01^(-2*314/360) =
        //   103.2177 at settlement, is worth 103.2177 * (1 + 0.02*74/360) - 1.6667 = 101.98 > 100 on the call date.
        final PVAnalysis<Double> pva = walk(bullet(), SETTLE_2026, 0.02, STREET, List.of(call(100.0, MAY_2026)),
                OptionConventions.ALL_OPTIMAL);
        assertEquals(101.2504149607170521190660617461546973554, pva.getPresentValue(), TOLERANCE);
        assertEquals(MAY_2026, pva.getRedemptionDate());
    }

    @Test
    @DisplayName("a call on a coupon date pays no accrued, its final period ending on it")
    void callOnCouponDateEndsItsFinalPeriod() {
        // The call at 100 on 15 July 2026 with that day's coupon: 102.5 / (1 + 0.02 * 134/360).
        final PVAnalysis<Double> pva = walk(bullet(), SETTLE_2026, 0.02, STREET, List.of(call(100.0, C3)),
                OptionConventions.ALL_OPTIMAL);
        assertEquals(101.7425829932723061652145141722730781957, pva.getPresentValue(), TOLERANCE);
        assertEquals(C3, pva.getRedemptionDate());
    }

    @Test
    @DisplayName("a call between coupon dates pays the coupon accrued to it")
    void callBetweenCouponDatesPaysAccrued() {
        // 2.5 * 1.01^(-2*134/360) + 2.5 * 1.01^(-2*314/360) + (100 + 2.5*120/180) * 1.01^(-2*434/360); the
        // settlement is not in the call's final period, so the street basis discounts it periodically.
        final double expected = 104.1951017618196017838724595933143519069;
        final PVAnalysis<Double> pva = walk(bullet(), SETTLE, 0.02, STREET, List.of(call(100.0, MAY_2026)),
                OptionConventions.ALL_OPTIMAL);
        assertEquals(expected, pva.getPresentValue(), TOLERANCE);
        assertEquals(MAY_2026, pva.getRedemptionDate());
    }

    @Test
    @DisplayName("a partial call is a stream of its own for the portion it redeems")
    void partialCallIsItsOwnStream() {
        // 40 of 100 called at 100 on 15 January 2026, at 2%: 0.4 * (2.5 * 1.01^(-2*134/360) + 102.5 *
        //   1.01^(-2*314/360)) + 0.6 * (2.5 * (1.01^(-2*134/360) + 1.01^(-2*314/360) + 1.01^(-2*494/360))
        //   + 102.5 * 1.01^(-2*674/360)) = 0.4 * 103.2177 + 0.6 * 106.1225.
        final OptionConvention proportional = new OptionConvention.Builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setPartialCallStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL)
                .build();
        final EmbeddedOption partial = new EmbeddedPartialCallOption(100.0, 40.0, new EuropeanOptionStyle(C2, 0),
                false);
        final PVAnalysis<Double> pva = walk(bullet(), SETTLE, 0.02, PERIODIC, List.of(partial), proportional);
        assertEquals(104.9605672467576367435083807870643715246, pva.getPresentValue(), TOLERANCE);
        assertEquals(C4, pva.getRedemptionDate());
        // The average life: 40 redeemed at 314/360 years, 60 at 674/360.
        assertEquals((40.0 * 314.0 + 60.0 * 674.0) / 36000.0, pva.getAverageLife(), TOLERANCE);
    }

    @Test
    @DisplayName("an amortizing bond's call redeems the notional left")
    void amortizingCallRedeemsNotionalLeft() {
        // Half the principal is repaid on 15 January 2026; the call at 100 on 15 July 2026 redeems the 50 left with
        // its coupon of 1.25: 2.5 * 1.01^(-2*134/360) + (2.5 + 50) * 1.01^(-2*314/360) + (1.25 + 50) *
        // 1.01^(-2*494/360). Exercised: the continuation is worth 1.25 + 51.25/1.01 - 1.25 = 50.74 > 50 there.
        final CashflowSchedule amortizing = CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1),
                new FixedCoupon(COUPON, C1, C2), new PartialPrincipalPayment(C2, 50.0, 50.0),
                new FixedCoupon(COUPON, C2, C3), new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
        final PVAnalysis<Double> pva = walk(amortizing, SETTLE, 0.02, PERIODIC, List.of(call(100.0, C3)),
                OptionConventions.ALL_OPTIMAL);
        assertEquals(103.9475236566217270671026267700538327745, pva.getPresentValue(), TOLERANCE);
        assertEquals(C3, pva.getRedemptionDate());
        assertEquals((50.0 * 314.0 + 50.0 * 494.0) / 36000.0, pva.getAverageLife(), TOLERANCE);
    }

    @Test
    @DisplayName("the issuer's optimal calls give the lowest of the prices to each redemption")
    void optimalCallsGiveTheLowestPrice() {
        // At 3.5% on the street basis, each redemption's price at settlement, worked alone:
        // 15 May 2025 at 102, in the settlement's period: (102 + 2.5*120/180) / (1 + 0.035 * 74/360) = 102.9262;
        // 15 Jan 2026 at 101: 2.5 * 1.0175^(-2*134/360) + 103.5 * 1.0175^(-2*314/360) = 102.8825;
        // 15 Jul 2026 at 100.5: 2.5 (1.0175^(-2*134/360) + 1.0175^(-2*314/360)) + 103 * 1.0175^(-2*494/360)
        //   = 103.1042;
        // maturity: 2.5 (1.0175^(-2*134/360) + 1.0175^(-2*314/360) + 1.0175^(-2*494/360)) + 102.5 *
        //   1.0175^(-2*674/360) = 103.3303.
        // The lowest is the call on 15 January 2026 (G-15(c)'s lower of call and maturity).
        final List<EmbeddedOption> calls = List.of(call(102.0, LocalDate.of(2025, 5, 15)), call(101.0, C2),
                call(100.5, C3));
        final PVAnalysis<Double> pva = walk(bullet(), SETTLE, 0.035, STREET, calls,
                OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(102.8825461631859178327043113255626892071, pva.getPresentValue(), TOLERANCE);
        assertEquals(C2, pva.getRedemptionDate());
    }

    @Test
    @DisplayName("each cashflow is discounted to the date the discount-to function gives")
    void discountToIsAParameter() {
        // The principal is paid on Monday 18 January 2027 and scheduled for 15 January: 100 * 1.03^(-2*674/360) to
        // the scheduled date, 100 * 1.03^(-2*677/360) to the payment date.
        final CashflowSchedule principal = CashflowSchedule.of(List.of(
                new FullPrincipalPayment(LocalDate.of(2027, 1, 18), C4)), 100.0);
        final double toScheduled = CashflowPresentValueCalculations.presentValueToMaturity(principal, SETTLE, SETTLE,
                Scenario.empty(), (from, to) -> PERIODIC.discountFactor(0.06, from, to),
                (from, to) -> PERIODIC.discountFactor(0.06, from, to), Cashflow::getScheduledDate,
                DayCounts.THIRTY_360_ISDA).getPresentValue();
        final double toPayment = CashflowPresentValueCalculations.presentValueToMaturity(principal, SETTLE, SETTLE,
                Scenario.empty(), (from, to) -> PERIODIC.discountFactor(0.06, from, to),
                (from, to) -> PERIODIC.discountFactor(0.06, from, to), Cashflow::getDate,
                DayCounts.THIRTY_360_ISDA).getPresentValue();
        assertEquals(89.52240177742576679501579487879811406026, toScheduled, TOLERANCE);
        assertEquals(89.47830972304804603636560751331086475322, toPayment, TOLERANCE);
    }

    @Test
    @DisplayName("the average life to maturity is the time to the principal, in the given day count's years")
    void averageLifeToMaturity() {
        final PVAnalysis<Double> pva = CashflowPresentValueCalculations.presentValueToMaturity(bullet(), SETTLE,
                SETTLE, Scenario.empty(), (from, to) -> PERIODIC.discountFactor(0.06, from, to),
                (from, to) -> PERIODIC.discountFactor(0.06, from, to), Cashflow::getDate,
                DayCounts.THIRTY_360_ISDA);
        assertEquals(674.0 / 360.0, pva.getAverageLife(), TOLERANCE);
    }

    @Test
    @DisplayName("a zero's call is exercised on the date evaluated, valued from settlement")
    void zeroCallUnderTheWalk() {
        // A zero of 100 at 15 January 2027, its Bermudan call at 93 on 15 July 2024 (before the trade) and 15 January
        // 2026; at 6% the continuation, 100 * 1.03^(-2*360/360) = 94.26, exceeds 93 there: 93 * 1.03^(-2*314/360).
        final EmbeddedOption bermudan = new EmbeddedFullCallOption(93.0,
                new BermudanOptionStyle(List.of(LocalDate.of(2024, 7, 15), C2), 0), false);
        // The price by `calc`'s discount-bond walk, and the date it prices to by the engine on the same cash flows,
        // a zero of 100 at C4 under the discount-bond time measure (F-001 design section 22.4).
        assertEquals(88.32611392247402627333399881183273486207, DiscountBondYieldCalculations.priceFromYield(C4,
                100.0, 0.06, PERIODIC, SETTLE, SETTLE, List.of(), List.of(bermudan), OptionConventions.ALL_OPTIMAL),
                TOLERANCE);
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final CashflowInstrument zero = CashflowInstrument.builder(CashflowSchedule.of(List.of(
                new FullPrincipalPayment(C4)), 100.0), market, PERIODIC, PriceConvention.DIRTY_PRICE)
                .setOptions(List.of(bermudan)).setDiscountTo(Cashflow::getDate)
                .setTimeMeasure(TimeMeasure.discountBond(List.of(),
                        market.getMarketConvention().getZeroCouponConvention()))
                .build();
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty())
                        .setOptionConvention(OptionConventions.ALL_OPTIMAL).build())
                .analyze(zero, new YieldQuote(0.06, SETTLE, SETTLE, market), Measures.PRICE, Measures.REDEMPTION_DATE);
        assertEquals(88.32611392247402627333399881183273486207, analysis.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(C2, analysis.get(Measures.REDEMPTION_DATE));
    }

    @Test
    @DisplayName("a zero settled in its final period is discounted with the final-period basis")
    void zeroInFinalPeriodIsSimple() {
        // Its half-year periods end on the coupon dates; settled 134 days before maturity: 100 / (1 + 0.06*134/360).
        final List<LocalDate> periods = List.of(C0, C1, C2, C3, C4);
        final double price = DiscountBondYieldCalculations.priceFromYield(C4, 100.0, 0.06, STREET, SETTLE_FINAL,
                SETTLE_FINAL, periods, List.of(), OptionConventions.ALL_OPTIMAL);
        assertEquals(97.81545484186501467231822627975220084777, price, TOLERANCE);
        // The yield of that price is the simple rate back: within the closed form's rounding.
        assertEquals(0.06, DiscountBondYieldCalculations.yieldFromPrice(C4, 100.0, price, STREET, SETTLE_FINAL,
                SETTLE_FINAL, periods, List.of(), OptionConventions.ALL_OPTIMAL,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG), 1e-12);
    }

    @Test
    @DisplayName("an interest-at-maturity bond prices by MSRB Rule G-33(b)(i)(A)")
    void interestAtMaturityBondPricesByG33() {
        // Issued 15 January 2025, 4% paid with the principal on 15 January 2026, settled 10 June 2025, yield 5%, on
        // 30/360 (B = 360): DIR = 360 days and A = 5 * 30 + (10 - 15) = 145, so P = (100 + 360/360 * 0.04 * 100) /
        // (1 + (360 - 145)/360 * 0.05) - 145/360 * 0.04 * 100 = 99.3734, the accrued interest 1.6111.
        final LocalDate issue = LocalDate.of(2025, 1, 15);
        final LocalDate settle = LocalDate.of(2025, 6, 10);
        final InterestAtMaturityBond bond = InterestAtMaturityBond.newBuilder()
                .setFirstSettleDate(issue)
                .setMaturityDate(LocalDate.of(2026, 1, 15))
                .setAnnualRate(0.04)
                .setDayCount(DayCounts.THIRTY_360_ISDA)
                .setCompounding(CompoundingMethod.SIMPLE)
                .setAccrualFrequency(Frequency.ANNUAL)
                .setYieldDayCount(new IssueDateDayCount(issue, DayCounts.THIRTY_360_ISDA))
                .setYieldCompounding(CompoundingMethod.SIMPLE)
                .setYieldFrequency(Frequency.ANNUAL)
                .setPriceConvention(PriceConvention.CLEAN_PRICE)
                .setOfferingYield(0.05)
                .build();
        final YieldQuote quote = new YieldQuote(0.05, settle, settle, bond.getMarket());
        assertEquals(99.37337978571963737169401363602307634679, bond.priceFromQuote(quote, Scenario.empty()),
                TOLERANCE);
        assertEquals(1.611111111111111111111111111111111111111, bond.accruedInterest(settle, Scenario.empty()),
                TOLERANCE);
        // The yield of that price is 5% back, within the default solver configuration's accuracy of 1e-5.
        final PriceQuote priceQuote = new PriceQuote(99.37337978571963737169401363602307634679, settle, settle,
                bond.getMarket());
        assertEquals(0.05, bond.yieldFromQuote(priceQuote, Scenario.empty()), 1e-5);
    }
}
