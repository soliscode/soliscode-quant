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
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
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
import com.soliscode.quant.pricing.DiscountingModel;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The bugs of the option walk (F-006 design section 6, B1 to B6, and the zero-coupon walk's), each reproduced through
/// the calculations' signatures as they were before F-006, so that each test failed on the code before the fix.
///
/// The bond: 5% semiannual coupons on 100, paid 15 January and 15 July from 15 January 2025 to maturity on 15 January
/// 2027, each 100 × 0.05 × 180/360 = 2.5 on the 30/360 day count of ISDA 2006 section 4.16(f), settled on 1 March
/// 2025. The yield basis is periodic, semiannual, on the same day count: a cashflow d days (30/360) after settlement is
/// discounted by (1 + y/2)^(−2d/360). From settlement the coupon dates are 134, 314, 494 and 674 days; 15 March 2025 is
/// 14 and 15 May 2026 is 434. Each expected figure is worked outside the code in Python's `decimal` to 40 digits from
/// these formulas (the working is in each test's comment); the tolerance, 1e-10 per 100, covers the rounding of a few
/// powers and sums of doubles.
@DisplayName("The option walk's bugs, through the signatures before F-006")
class CashflowPresentValueBugsTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);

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

    /// Half the principal is repaid on 15 January 2026, the rest at maturity; the coupons after it are 1.25.
    private static CashflowSchedule amortizing() {
        return CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(C2, 50.0, 50.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static EmbeddedOption call(final double price, final LocalDate date) {
        return new EmbeddedFullCallOption(price, new EuropeanOptionStyle(date, 0), false);
    }

    private static double presentValue(final CashflowSchedule cashflows, final double yield,
            final List<EmbeddedOption> options, final OptionConvention convention) {
        return CashflowYieldCalculations.presentValueFromYield(cashflows, SETTLE, SETTLE, yield, BASIS, options,
                convention, Scenario.empty());
    }

    @Test
    @DisplayName("B1: a call that is not exercised counts each cashflow once")
    void uncalledCallCountsEachCashflowOnce() {
        // 2.5 (1.03^(-2*134/360) + 1.03^(-2*314/360) + 1.03^(-2*494/360)) + 102.5 * 1.03^(-2*674/360)
        final double expected = 98.88561020694792750649908350083315199855;
        assertEquals(expected, presentValue(bullet(), 0.06, List.of(call(110.0, C2)), OptionConventions.ALL_OPTIMAL),
                TOLERANCE);
    }

    @Test
    @DisplayName("B1: a call before every remaining cashflow does not walk off the start of the schedule")
    void callBeforeEveryCashflowStaysInTheSchedule() {
        // The call on 15 March 2025 at 110 is not exercised: the price to maturity, as above.
        final double expected = 98.88561020694792750649908350083315199855;
        assertEquals(expected, presentValue(bullet(), 0.06, List.of(call(110.0, LocalDate.of(2025, 3, 15))),
                OptionConventions.ALL_OPTIMAL), TOLERANCE);
    }

    @Test
    @DisplayName("B2: a Bermudan call is exercised on the date evaluated, not on its initial date")
    void bermudanCallIsExercisedOnTheDateEvaluated() {
        // Its dates are 15 July 2024, before the trade, and 15 January 2026, where it is exercised at 2%:
        // 2.5 * 1.01^(-2*134/360) + (2.5 + 100) * 1.01^(-2*314/360).
        final EmbeddedOption bermudan = new EmbeddedFullCallOption(100.0,
                new BermudanOptionStyle(List.of(LocalDate.of(2024, 7, 15), C2), 0), false);
        // The price and the date it prices to by the pricing engine on the cash flows, as `calc`'s yield analysis
        // gave them until #74 (F-001 design section 22.4), each cash flow discounted to its payment date.
        final Analysis analysis = engine(Scenario.empty()).analyze(instrument(bullet(), List.of(bermudan),
                PriceConvention.DIRTY_PRICE), new YieldQuote(0.02, SETTLE, SETTLE, Markets.DEFAULT_BOND_MARKET),
                Measures.PRICE, Measures.REDEMPTION_DATE);
        assertEquals(C2, analysis.get(Measures.REDEMPTION_DATE));
        assertEquals(103.2177276323440745898060422071575102798, analysis.getDouble(Measures.PRICE), TOLERANCE);
    }

    @Test
    @DisplayName("B3: an exercised call's value is discounted to settlement")
    void exercisedCallIsDiscountedToSettlement() {
        // The call on 15 May 2026 at 100, exercised at 2%, pays the coupon accrued to it (2.5 * 120/180):
        // 2.5 * 1.01^(-2*134/360) + 2.5 * 1.01^(-2*314/360) + (100 + 2.5*120/180) * 1.01^(-2*434/360).
        final double expected = 104.1951017618196017838724595933143519069;
        assertEquals(expected, presentValue(bullet(), 0.02, List.of(call(100.0, LocalDate.of(2026, 5, 15))),
                OptionConventions.ALL_OPTIMAL), TOLERANCE);
    }

    @Test
    @DisplayName("B4: the average life is the principal-weighted time to the principal payments")
    void averageLifeIsWeightedTimeToPrincipal() {
        // On a flat curve on the 30/360 day count: the bullet's principal is 674/360 years away; the amortizing
        // bond's (50 * 314 + 50 * 674) / (100 * 360); a call exercised on 15 January 2026, 314/360.
        final ZeroRateCurve curve = new ZeroRateCurve.Builder()
                .setBaseDate(SETTLE)
                .setBasis(BASIS)
                .addPoint(0.5, 0.02)
                .addPoint(10.0, 0.02)
                .build();
        assertEquals(674.0 / 360.0, averageLife(bullet(), curve, List.of()), TOLERANCE);
        assertEquals((50.0 * 314.0 + 50.0 * 674.0) / 36000.0, averageLife(amortizing(), curve, List.of()), TOLERANCE);
        assertEquals(314.0 / 360.0, averageLife(bullet(), curve, List.of(call(100.0, C2))), TOLERANCE);
    }

    /// The average life at a zero z-spread on the curve, by the pricing engine: the z-spread analysis's, which
    /// `calc` gave until #74 (F-001 requirements R-24, design section 22.4).
    private static double averageLife(final CashflowSchedule cashflows, final ZeroRateCurve curve,
            final List<EmbeddedOption> options) {
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        return engine(Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), curve))
                .analyze(instrument(cashflows, options, PriceConvention.CLEAN_PRICE), new ZSpreadQuote(0.0,
                        market.getDiscountCurveSymbol(), SETTLE, SETTLE, market), Measures.AVERAGE_LIFE)
                .getDouble(Measures.AVERAGE_LIFE);
    }

    /// The cash flows as the pricing engine prices them (F-001 requirements R-04), on [#BASIS], each discounted to
    /// its payment date, as `calc`'s methods without a discount-to function discount it.
    private static CashflowInstrument instrument(final CashflowSchedule cashflows, final List<EmbeddedOption> options,
            final PriceConvention priceConvention) {
        return CashflowInstrument.builder(cashflows, Markets.DEFAULT_BOND_MARKET, BASIS, priceConvention)
                .setOptions(options).setDiscountTo(Cashflow::getDate).build();
    }

    /// The engine under `ALL_OPTIMAL` and the discounting model, whose lives are the z-spread's.
    private static PricingEngine engine(final Scenario scenario) {
        return PricingEngine.of(PricingContext.builder(scenario).setModel(DiscountingModel.INSTANCE)
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).build());
    }

    @Test
    @DisplayName("B5: a call on a coupon date pays that coupon with the call price")
    void callOnCouponDatePaysTheCoupon() {
        // Exercised at 2%: 2.5 * 1.01^(-2*134/360) + (2.5 + 100) * 1.01^(-2*314/360).
        final double expected = 103.2177276323440745898060422071575102798;
        assertEquals(expected, presentValue(bullet(), 0.02, List.of(call(100.0, C2)), OptionConventions.ALL_OPTIMAL),
                TOLERANCE);
    }

    @Test
    @DisplayName("B6: calls not exercised leave an amortizing bond's price to maturity")
    void uncalledCallsLeaveAmortizingPrice() {
        // Calls at 110 on 15 July 2025 and 15 July 2026 are not exercised at 6%:
        // 2.5 * 1.03^(-2*134/360) + (2.5 + 50) * 1.03^(-2*314/360) + 1.25 * 1.03^(-2*494/360)
        //   + (1.25 + 50) * 1.03^(-2*674/360).
        final double expected = 99.33993639596836327298378865984305242741;
        assertEquals(expected, presentValue(amortizing(), 0.06, List.of(call(110.0, C1), call(110.0, C3)),
                OptionConventions.ALL_OPTIMAL), TOLERANCE);
    }

    @Test
    @DisplayName("a zero's partial call adds the portion redeemed to the rest, not multiplies")
    void zeroPartialCallIsASum() {
        // A zero of 100 at 15 January 2027 with a call of 40 at 93 on 15 January 2026, exercised at 6% (the
        // continuation is worth 100 * 1.03^(-2*360/360) = 94.26 there, above 93): 0.4 * 93 * 1.03^(-2*314/360)
        //   + 0.6 * 100 * 1.03^(-2*674/360).
        final OptionConvention proportional = new OptionConvention.Builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setPartialCallStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL)
                .build();
        final EmbeddedOption partial = new EmbeddedPartialCallOption(93.0, 40.0, new EuropeanOptionStyle(C2, 0),
                false);
        final double expected = 89.04388663544507058634307645201196238099;
        assertEquals(expected, DiscountBondYieldCalculations.presentValueFromYield(C4, 100.0, 0.06, BASIS, SETTLE,
                List.of(partial), proportional), TOLERANCE);
    }
}
