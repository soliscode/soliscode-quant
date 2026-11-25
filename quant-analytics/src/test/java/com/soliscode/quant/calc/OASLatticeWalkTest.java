/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedMandatoryTender;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.CashflowInstrument;
import com.soliscode.quant.pricing.LatticeModel;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// The OAS walk's exercise rules (F-007 requirements R-14 to R-16): at zero volatility and zero OAS on a flat curve,
/// the lattice discounts as the curve does, so the OAS present value of a bond with European, Bermudan or certain
/// options is its present value with those options, which `CashflowPresentValueOptionsTest` works by hand.
///
/// The bond, as there: 5% semiannual coupons on 100, paid 15 January and 15 July from 15 January 2025 to maturity on
/// 15 January 2027, each 100 × 0.05 × 180/360 = 2.5 on the 30/360 day count of ISDA 2006 section 4.16(f), accruing
/// 2.5 × days/180. Settled 1 March 2025, the coupon dates are 134, 314, 494 and 674 days (30/360) away. A curve flat
/// at y, compounded semiannually on that day count and based at settlement, discounts a cash flow d days away by
/// (1 + y/2)^(−2d/360), as that test's yield does. Each expected figure is worked outside the code in Python's
/// `decimal` to 40 digits, the working in its comment; those taken from `CashflowPresentValueOptionsTest` are its
/// figures. The tolerance, 1e-10 per 100, covers the rounding of a few powers and sums of doubles: at zero volatility
/// on a flat curve every node's rate is the forward rate y, and no calibration error enters (F-007 design section 7).
@DisplayName("The OAS walk's exercise rules")
class OASLatticeWalkTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis PERIODIC = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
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

    private static ZeroRateCurve flat(final double rate) {
        return new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(PERIODIC).addPoint(0.25, rate)
                .addPoint(30.0, rate).build();
    }

    /// The OAS present value at zero OAS and zero volatility on a flat curve.
    private static double oasValue(final double rate, final List<EmbeddedOption> options,
            final OptionConvention convention) {
        return CashflowOASCalculations.priceFromOAS(bullet(), SETTLE, SETTLE, 0.0, flat(rate),
                new ConstantFactorPath<>(0.0), options, convention, Scenario.empty(), PriceConvention.DIRTY_PRICE);
    }

    /// The OAS value, checked against the curve's present value with the same options (R-16), and returned.
    private static double agreed(final double rate, final List<EmbeddedOption> options,
            final OptionConvention convention) {
        final double value = oasValue(rate, options, convention);
        assertEquals(CashflowZSpreadCalculations.presentValueFromZSpread(bullet(), SETTLE, SETTLE, 0.0, flat(rate),
                options, convention, Scenario.empty()), value, TOLERANCE, "the z-spread present value");
        return value;
    }

    @Test
    @DisplayName("an earlier call is chosen before a pre-refunding when it is cheaper, as in the present value")
    void earlierCallBeforePrerefunding() {
        // Pre-refunded at 100 on 15 July 2026, callable at 101 on 15 January 2026. At 2% the call: 104.2005; at 6%
        // the pre-refunding: 99.3332 (CashflowPresentValueOptionsTest).
        final List<EmbeddedOption> options = List.of(new EmbeddedPrerefunding(C3, 100.0), call(101.0, C2));
        assertEquals(104.2005196117046465925654427518578912393,
                agreed(0.02, options, OptionConventions.ONLY_OPTIMAL_CALLS), TOLERANCE);
        assertEquals(99.33322221583505634047416247522714256885,
                agreed(0.06, options, OptionConventions.ONLY_OPTIMAL_CALLS), TOLERANCE);
    }

    @Test
    @DisplayName("a certain redemption is in the walk under ALL_NEVER, and a mandatory tender under every convention")
    void certainRedemptions() {
        // At 2% the pre-refunding's 104.6773, not the maturity's 106.1225 (CashflowPresentValueOptionsTest).
        final List<EmbeddedOption> prerefunded = List.of(new EmbeddedPrerefunding(C3, 100.0), call(101.0, C2));
        assertEquals(104.6773196808993795443992113329501552693,
                agreed(0.02, prerefunded, OptionConventions.ALL_NEVER), TOLERANCE);
        final List<EmbeddedOption> tender = List.of(new EmbeddedMandatoryTender(C3, 100.0));
        for (final OptionConvention convention : List.of(OptionConventions.ALL_NEVER, OptionConventions.ALL_OPTIMAL,
                OptionConventions.ONLY_OPTIMAL_CALLS)) {
            assertEquals(104.6773196808993795443992113329501552693, agreed(0.02, tender, convention), TOLERANCE);
        }
    }

    @Test
    @DisplayName("a call and a put on the same date: the call is decided first, whatever the list's order")
    void callDecidedBeforePut() {
        // Callable at 100.5 and puttable at 101 on 15 January 2026, at 6%: the issuer calls at 100.5, 100.2691,
        // where deciding the put first would give 100.7440 (CashflowPresentValueOptionsTest).
        final EmbeddedOption put = new EmbeddedPutOption(101.0, new EuropeanOptionStyle(C2, 0), false);
        final EmbeddedOption call = call(100.5, C2);
        for (final List<EmbeddedOption> options : List.of(List.of(put, call), List.of(call, put))) {
            assertEquals(100.2691341652171540194326551027875374523,
                    agreed(0.06, options, OptionConventions.ALL_OPTIMAL), TOLERANCE);
        }
        // A put alone: 2.5 × 1.03^(−2×134/360) + 103.5 × 1.03^(−2×314/360) = 100.7440.
        assertEquals(100.7440057454455089993968163867221220483,
                agreed(0.06, List.of(put), OptionConventions.ALL_OPTIMAL), TOLERANCE);
    }

    @Test
    @DisplayName("a call between coupon dates pays its price and the accrued interest, and its date is a level")
    void callBetweenCouponDates() {
        // Callable at 100 on 15 April 2026, 404 days (30/360) away and 90 days into the coupon from 15 January: the
        // call pays 100 + 2.5 × 90/180 = 101.25. At 2%, below the maturity's 106.1225, it is called:
        //   2.5 × 1.01^(−2×134/360) + 2.5 × 1.01^(−2×314/360) + 101.25 × 1.01^(−2×404/360) = 103.9524.
        final LocalDate april = LocalDate.of(2026, 4, 15);
        final List<EmbeddedOption> options = List.of(call(100.0, april));
        assertEquals(103.9523798788024158850524571688628172014,
                agreed(0.02, options, OptionConventions.ONLY_OPTIMAL_CALLS), TOLERANCE);
        assertTrue(CashflowOASCalculations.latticeDates(bullet(), SETTLE, SETTLE, options,
                OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty()).contains(april));
    }

    @Test
    @DisplayName("a partial call redeems its share and scales the continuation")
    void partialCall() {
        // 50 of the 100 callable at par on 15 January 2026. At 2% it is called: 2.5 on 100 and 50 redeemed on 15
        // January, then coupons of 1.25 on the 50 left and 50 at maturity:
        //   2.5 × 1.01^(−2×134/360) + 52.5 × 1.01^(−2×314/360) + 1.25 × 1.01^(−2×494/360)
        //   + 51.25 × 1.01^(−2×674/360) = 104.6701.
        final List<EmbeddedOption> options = List.of(new EmbeddedPartialCallOption(100.0, 50.0,
                new EuropeanOptionStyle(C2, 0), false));
        // The convention exercises a partial call optimally for its own amount (OPTIMAL_PROPORTIONAL); the standard
        // conventions' strategies redeem none of a partial call (PartialExercisePortion.NONE).
        final OptionConvention partialCalls = new OptionConvention.Builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setPartialCallStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL)
                .build();
        assertEquals(104.6700939776887097178913243570798946505, agreed(0.02, options, partialCalls), TOLERANCE);
    }

    @Test
    @DisplayName("an American call exercisable only on its expiration date is in the walk, as in the present value")
    void americanCallOnItsExpirationDate() {
        // Callable at 101 on 15 January 2026 only (American, initial = expiration): at 2% it is called, as a European
        // call on that date is, and as the present value has it.
        final EmbeddedOption american = new EmbeddedFullCallOption(101.0, new AmericanOptionStyle(C2, C2, 0), false);
        final double value = agreed(0.02, List.of(american), OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(oasValue(0.02, List.of(call(101.0, C2)), OptionConventions.ONLY_OPTIMAL_CALLS), value, TOLERANCE);
        assertTrue(value < oasValue(0.02, List.of(), OptionConventions.ONLY_OPTIMAL_CALLS), "the call is exercised");
    }

    @Test
    @DisplayName("a partial call that redeems all that is left ends the bond's life on its date")
    void partialCallOfAllThatIsLeft() {
        // The partial call exercised for the whole notional left (OPTIMAL_FULL): at 2% everything is redeemed on 15
        // January 2026, 314 days (30/360) after settlement, so the average and maximum life are both 314/360 years.
        final List<EmbeddedOption> options = List.of(new EmbeddedPartialCallOption(100.0, 50.0,
                new EuropeanOptionStyle(C2, 0), false));
        final OptionConvention allOfIt = new OptionConvention.Builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setPartialCallStrategy(ExerciseStrategy.OPTIMAL_FULL)
                .build();
        // The lives on the lattice are the engine's measures (F-001 requirements R-24, design section 22.4), on the
        // same cash flows, lattice and walk as `calc`'s OAS analysis gave them until #74.
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final CashflowInstrument instrument = CashflowInstrument.builder(bullet(), market, PERIODIC,
                PriceConvention.DIRTY_PRICE).setOptions(options).build();
        final Scenario scenario = Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), flat(0.02))
                .overrideFactor(market.getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario)
                        .setModel(LatticeModel.bdt(LatticeModel.Scope.ALL)).setOptionConvention(allOfIt).build())
                .analyze(instrument, new OASQuote(0.0, market.getDiscountCurveSymbol(), market.getVolatilitySymbol(),
                        SETTLE, SETTLE, market), Measures.MAXIMUM_LIFE, Measures.AVERAGE_LIFE);
        assertEquals(314.0 / 360.0, analysis.getDouble(Measures.MAXIMUM_LIFE), 1e-12);
        assertEquals(314.0 / 360.0, analysis.getDouble(Measures.AVERAGE_LIFE), 1e-12);
    }
}
