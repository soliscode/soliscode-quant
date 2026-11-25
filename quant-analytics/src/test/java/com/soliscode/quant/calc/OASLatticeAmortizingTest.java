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
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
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

/// The OAS of #47's amortizing callable bond through the rate lattice (F-007 requirements R-12, R-16, R-18).
///
/// The bond, as in `YieldToWorstNotionalTest`: 5% semiannual coupons on 100, paid 15 January and 15 July from 15
/// January 2025 to maturity on 15 January 2027, on the 30/360 day count of ISDA 2006 section 4.16(f). Half the
/// principal (50) is repaid at par on 15 January 2026 and the rest at maturity, so the coupon to 15 January 2026 is
/// 2.5 and the two after it 1.25. It is callable in whole on 15 July 2026 at 101 per 100 of original notional, a
/// call paying 50.5 for the 50 left. A curve flat at y, compounded semiannually on that day count and based at
/// settlement, discounts a cash flow d days (30/360) away by (1 + y/2)^(−2d/360), as that test's yield does, and at
/// zero volatility every node's rate is y. So the OAS prices at zero OAS are that test's figures, each worked outside
/// the code in Python's `decimal` to 40 digits.
///
/// Settled on 15 July 2025, the coupon on that date is the seller's, and the buyer receives 2.5 + 50 at 180 days,
/// then 1.25 at 360 and 51.25 at 540 days, or to the call 51.75 at 360 days. Settled on 15 March 2026, after the
/// repayment, the notional at settlement is 50 (#51's case): 1.25 at 120 days and 51.25 at 300, or to the call 51.75
/// at 120 days. Prices are dirty unless a test says clean. The accrued interest settled on 15 March 2026 is on the 50
/// outstanding since the repayment: 50 × 5% / 2 × 60/180 = 0.41666..., by the same day count (ISDA 2006 section
/// 4.16(f)); settled on 15 July 2025, a coupon date, it is zero. The tolerance, 1e-10 per 100, covers the rounding of
/// a few powers and sums.
@DisplayName("The OAS of an amortizing callable bond through the rate lattice")
class OASLatticeAmortizingTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, BASIS);

    private static final LocalDate C0 = LocalDate.of(2025, 1, 15);
    private static final LocalDate C1 = LocalDate.of(2025, 7, 15);
    private static final LocalDate C2 = LocalDate.of(2026, 1, 15);
    private static final LocalDate C3 = LocalDate.of(2026, 7, 15);
    private static final LocalDate C4 = LocalDate.of(2027, 1, 15);
    private static final LocalDate AFTER = LocalDate.of(2026, 3, 15);

    /// 52.5 × 1.03^-1 + 1.25 × 1.03^-2 + 51.25 × 1.03^-3: to maturity at 6%, settled before the repayment.
    private static final double MATURITY_BEFORE_AT_6 = 99.05012871467438802189384905836498960857;
    /// 52.5 × 1.01^-1 + 51.75 × 1.01^-2: to the call at 2%, settled before the repayment.
    private static final double CALL_BEFORE_AT_2 = 102.7105185766101362611508675620037251250;
    /// 1.25 × 1.03^(-2/3) + 51.25 × 1.03^(-5/3): to maturity at 6%, settled after the repayment.
    private static final double MATURITY_AFTER_AT_6 = 50.01197765943993311225065426907619840737;
    /// 51.75 × 1.01^(-2/3): to the call at 2%, settled after the repayment.
    private static final double CALL_AFTER_AT_2 = 51.40784967653773867511675244522281626019;

    /// 50 × 0.05 / 2 × 60/180: the accrued interest settled after the repayment, on the 50 outstanding.
    private static final double ACCRUED_AFTER = 0.4166666666666666666666666666666666666667;
    /// MATURITY_AFTER_AT_6 − ACCRUED_AFTER: the clean price to maturity at 6%, settled after the repayment.
    private static final double CLEAN_MATURITY_AFTER_AT_6 = 49.59531099277326644558398760240953174069;
    /// CALL_AFTER_AT_2 − ACCRUED_AFTER: the clean price to the call at 2%, settled after the repayment.
    private static final double CLEAN_CALL_AFTER_AT_2 = 50.99118300987107200845008577855614959352;

    private static final SolverConfig SOLVER = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG;

    private static CashflowSchedule amortizing() {
        return CashflowSchedule.of(List.<Cashflow>of(new FixedCoupon(COUPON, C0, C1), new FixedCoupon(COUPON, C1, C2),
                new PartialPrincipalPayment(C2, 50.0, 50.0), new FixedCoupon(COUPON, C2, C3),
                new FixedCoupon(COUPON, C3, C4), new FullPrincipalPayment(C4)), 100.0);
    }

    private static List<EmbeddedOption> callAt101(final LocalDate date) {
        return List.of(new EmbeddedFullCallOption(101.0, new EuropeanOptionStyle(date, 0), false));
    }

    private static ZeroRateCurve flat(final LocalDate base, final double rate) {
        return new ZeroRateCurve.Builder().setBaseDate(base).setBasis(BASIS).addPoint(0.25, rate)
                .addPoint(30.0, rate).build();
    }

    /// The bond on the lattice at a zero OAS and zero volatility, by the pricing engine (F-001 requirements R-04,
    /// R-24): the price, accrued interest and lives that `calc`'s OAS analysis gave until #74, on the same lattice
    /// and walk (design section 22.4).
    private static Analysis analysis(final LocalDate settle, final double rate, final List<EmbeddedOption> options,
            final PriceConvention priceConvention, final Quote quote) {
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final CashflowInstrument instrument = CashflowInstrument.builder(amortizing(), market, BASIS,
                priceConvention).setOptions(options).build();
        final Scenario scenario = Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(),
                flat(settle, rate)).overrideFactor(market.getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
        return PricingEngine.of(PricingContext.builder(scenario).setModel(LatticeModel.bdt(LatticeModel.Scope.ALL))
                        .setOptionConvention(OptionConventions.ONLY_OPTIMAL_CALLS).setModelSpreadSolverConfig(SOLVER)
                        .build())
                .analyze(instrument, quote, Measures.PRICE, Measures.ACCRUED, Measures.OAS, Measures.AVERAGE_LIFE,
                        Measures.MAXIMUM_LIFE);
    }

    /// [#analysis] at a zero OAS, dirty.
    private static Analysis analysis(final LocalDate settle, final double rate, final List<EmbeddedOption> options) {
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        return analysis(settle, rate, options, PriceConvention.DIRTY_PRICE, new OASQuote(0.0,
                market.getDiscountCurveSymbol(), market.getVolatilitySymbol(), settle, settle, market));
    }

    /// The analysis's price, checked against `calc`'s OAS price and the curve's present value with the same options
    /// (R-16), and returned.
    private static double price(final LocalDate settle, final double rate, final List<EmbeddedOption> options) {
        final double price = analysis(settle, rate, options).getDouble(Measures.PRICE);
        assertEquals(CashflowOASCalculations.priceFromOAS(amortizing(), settle, settle, 0.0, flat(settle, rate),
                new ConstantFactorPath<>(0.0), options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.DIRTY_PRICE), price, TOLERANCE, "calc's OAS price");
        assertEquals(CashflowZSpreadCalculations.presentValueFromZSpread(amortizing(), settle, settle, 0.0,
                flat(settle, rate), options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty()), price,
                TOLERANCE, "the z-spread present value");
        return price;
    }

    @Test
    @DisplayName("settled before the repayment, the price is to the worst of maturity and the call")
    void beforeTheRepayment() {
        // At 6% maturity is the worst (99.050 against 99.750 to the call); at 2% the call (102.711 against 102.948).
        assertEquals(MATURITY_BEFORE_AT_6, price(C1, 0.06, callAt101(C3)), TOLERANCE);
        assertEquals(CALL_BEFORE_AT_2, price(C1, 0.02, callAt101(C3)), TOLERANCE);
        assertEquals(MATURITY_BEFORE_AT_6, price(C1, 0.06, List.of()), TOLERANCE);
    }

    @Test
    @DisplayName("settled after the repayment, the coupons and the call are on the 50 outstanding")
    void afterTheRepayment() {
        // At 6% maturity is the worst (50.012 against 50.740 to the call); at 2% the call (51.408 against 51.649).
        assertEquals(MATURITY_AFTER_AT_6, price(AFTER, 0.06, callAt101(C3)), TOLERANCE);
        assertEquals(CALL_AFTER_AT_2, price(AFTER, 0.02, callAt101(C3)), TOLERANCE);
        assertEquals(MATURITY_AFTER_AT_6, price(AFTER, 0.06, List.of()), TOLERANCE);
    }

    @Test
    @DisplayName("a call on the repayment's date redeems the notional before it, as the present value does")
    void callOnTheRepaymentDate() {
        // Callable on 15 January 2026 at 101, the repayment's date: the call redeems the 100 outstanding, with the
        // coupon of 2.5, 103.5 at 180 days. At 2%: 103.5 × 1.01^-1 = 102.4752475247524752475247524752475247525.
        assertEquals(102.4752475247524752475247524752475247525, price(C1, 0.02, callAt101(C2)), TOLERANCE);
    }

    @Test
    @DisplayName("the average and maximum life are the principal-weighted and latest times to the principal")
    void averageAndMaximumLife() {
        // Settled on 15 July 2025, on the curve's day count (30/360): at 6% 50 at 0.5 years and 50 at 1.5, an
        // average life of 1.0 and a maximum of 1.5; at 2% called on 15 July 2026, 50 at 0.5 and 50 at 1.0, 0.75 and
        // 1.0. The figures are exact in doubles.
        final Analysis toMaturity = analysis(C1, 0.06, callAt101(C3));
        assertEquals(1.0, toMaturity.getDouble(Measures.AVERAGE_LIFE), 1e-12);
        assertEquals(1.5, toMaturity.getDouble(Measures.MAXIMUM_LIFE), 1e-12);
        final Analysis toCall = analysis(C1, 0.02, callAt101(C3));
        assertEquals(0.75, toCall.getDouble(Measures.AVERAGE_LIFE), 1e-12);
        assertEquals(1.0, toCall.getDouble(Measures.MAXIMUM_LIFE), 1e-12);
    }

    private static double cleanPrice(final LocalDate settle, final double rate,
            final List<EmbeddedOption> options) {
        return CashflowOASCalculations.priceFromOAS(amortizing(), settle, settle, 0.0, flat(settle, rate),
                new ConstantFactorPath<>(0.0), options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.CLEAN_PRICE);
    }

    private static double oasFromCleanPrice(final LocalDate settle, final double rate, final double price,
            final List<EmbeddedOption> options) {
        return CashflowOASCalculations.oasFromPrice(amortizing(), settle, settle, price, flat(settle, rate),
                new ConstantFactorPath<>(0.0), options, OptionConventions.ONLY_OPTIMAL_CALLS, Scenario.empty(),
                PriceConvention.CLEAN_PRICE, SOLVER);
    }

    @Test
    @DisplayName("the clean price and the OAS from it take off the accrued interest on the notional outstanding")
    void cleanPriceAndOASFromCleanPrice() {
        // Settled after the repayment, the accrued interest is on the 50 outstanding, as the coupons are (#51).
        assertEquals(ACCRUED_AFTER, CashflowCalculations.accruedInterest(amortizing(), AFTER, Scenario.empty()),
                TOLERANCE);
        assertEquals(ACCRUED_AFTER, analysis(AFTER, 0.06, callAt101(C3)).getDouble(Measures.ACCRUED), TOLERANCE);
        assertEquals(CLEAN_MATURITY_AFTER_AT_6, cleanPrice(AFTER, 0.06, callAt101(C3)), TOLERANCE);
        assertEquals(CLEAN_CALL_AFTER_AT_2, cleanPrice(AFTER, 0.02, callAt101(C3)), TOLERANCE);
        assertEquals(CLEAN_MATURITY_AFTER_AT_6, cleanPrice(AFTER, 0.06, List.of()), TOLERANCE);
        // The OAS of each hand clean price is the zero OAS it was worked at, to the solver's accuracy.
        assertEquals(0.0, oasFromCleanPrice(AFTER, 0.06, CLEAN_MATURITY_AFTER_AT_6, callAt101(C3)),
                SOLVER.getAccuracy());
        assertEquals(0.0, oasFromCleanPrice(AFTER, 0.02, CLEAN_CALL_AFTER_AT_2, callAt101(C3)),
                SOLVER.getAccuracy());
        assertEquals(0.0, oasFromCleanPrice(AFTER, 0.06, CLEAN_MATURITY_AFTER_AT_6, List.of()), SOLVER.getAccuracy());
        // The analysis from a clean price takes off the same accrued interest.
        final Analysis fromClean = analysis(AFTER, 0.06, callAt101(C3), PriceConvention.CLEAN_PRICE,
                new PriceQuote(CLEAN_MATURITY_AFTER_AT_6, AFTER, AFTER, Markets.DEFAULT_BOND_MARKET));
        assertEquals(0.0, fromClean.getDouble(Measures.OAS), SOLVER.getAccuracy());
        assertEquals(ACCRUED_AFTER, fromClean.getDouble(Measures.ACCRUED), TOLERANCE);
        // Settled before the repayment, on a coupon date, nothing has accrued: the clean price is the dirty price.
        assertEquals(0.0, analysis(C1, 0.06, callAt101(C3)).getDouble(Measures.ACCRUED), TOLERANCE);
        assertEquals(MATURITY_BEFORE_AT_6, cleanPrice(C1, 0.06, callAt101(C3)), TOLERANCE);
        assertEquals(CALL_BEFORE_AT_2, cleanPrice(C1, 0.02, callAt101(C3)), TOLERANCE);
        assertEquals(0.0, oasFromCleanPrice(C1, 0.06, MATURITY_BEFORE_AT_6, callAt101(C3)), SOLVER.getAccuracy());
        assertEquals(0.0, oasFromCleanPrice(C1, 0.02, CALL_BEFORE_AT_2, callAt101(C3)), SOLVER.getAccuracy());
    }
}
