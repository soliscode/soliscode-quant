/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.CashflowInstrument;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for BondYieldCalcs")
class CashflowYieldCalcsTest {
    private static final double TOLERANCE = 0.01;
    private static final InterestRateBasis TEST_RATE_BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    /// The measures a yield analysis held.
    private static final Measure<?>[] YIELD_ANALYSIS = {Measures.PRESENT_VALUE, Measures.PRICE, Measures.YIELD,
        Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY, Measures.ACCRUED};

    private static LocalDate date(final int year, final int month, final int day) {
        return LocalDate.of(year, month, day);
    }

    /// The measures that `calc`'s analysis methods gave until #74, by the pricing engine on the same cash flows
    /// (F-001 requirements R-04, design section 22.4): on the yield basis given, each cash flow discounted to its
    /// payment date as `calc`'s overloads without a discount-to function discount it, with no options, the yield
    /// solved with the default solver settings.
    private static Analysis analyze(final CashflowSchedule cashflows, final PriceConvention priceConvention,
            final Quote quote, final Measure<?>... measures) {
        final CashflowInstrument instrument = CashflowInstrument.builder(cashflows, Markets.DEFAULT_BOND_MARKET,
                TEST_RATE_BASIS, priceConvention).setDiscountTo(Cashflow::getDate).build();
        return PricingEngine.of(PricingContext.builder(Scenario.empty())
                        .setOptionConvention(OptionConventions.ALL_NEVER)
                        .setYieldSolverConfig(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG)
                        .setYieldToWorstSolverConfig(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG).build())
                .analyze(instrument, quote, measures);
    }

    /// The measures of a yield analysis: its present value, price, yield, raw duration and convexity (−PV × duration
    /// and PV × convexity, R-17's normalization undone) and accrued interest.
    private static void assertYieldAnalysis(final Analysis analysis, final double pv, final double price,
            final double yield, final double duration, final double convexity, final double accrued,
            final LocalDate settleDate) {
        assertEquals(pv, analysis.getDouble(Measures.PRESENT_VALUE), TOLERANCE);
        assertEquals(price, analysis.getDouble(Measures.PRICE), TOLERANCE);
        assertEquals(yield, analysis.getDouble(Measures.YIELD), TOLERANCE);
        if (pv == 0.0) {
            // Nothing is left to receive: the raw derivatives were 0, and the engine's normalized ones have no
            // meaning at a present value of zero (F-001 design section 19.6, step 9).
            assertEquals(0.0, duration);
            assertEquals(0.0, convexity);
            for (final Measure<Double> measure : List.of(Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY)) {
                assertEquals(MeasureErrorKind.NOT_APPLICABLE,
                        ((MeasureResult.Failure<?>) analysis.result(measure)).kind());
            }
        } else {
            assertEquals(duration, TestEngines.rawDuration(analysis, Measures.MODIFIED_DURATION), TOLERANCE);
            assertEquals(convexity, TestEngines.rawConvexity(analysis, Measures.MODIFIED_CONVEXITY), TOLERANCE);
        }
        assertEquals(settleDate, analysis.getSettleDate());
        assertEquals(accrued, analysis.getDouble(Measures.ACCRUED), TOLERANCE);
    }

    @Nested
    class FixedCouponBondTests {

        private static final List<EmbeddedOption> NO_OPTIONS = Collections.emptyList();
        private static final OptionConvention NO_STRATEGY = OptionConventions.ALL_NEVER;
        private static final PriceConvention CLEAN_PRICE = PriceConvention.CLEAN_PRICE;

        public static Stream<Arguments> fixedCouponBondProvider() {
            return Stream.of(
                //          (FirstSettleDate, Maturity,            Coupon, Notional, SettleDate,
                //           PV,     Price,  Yield, Duration, Convexity, AccruedInterest)
                Arguments.of(date(2019, 11, 1), date(2022, 11, 1), 0.05,   100.0,    date(2019, 11, 1),
                             100.00, 100.00,  0.05,  -275.40,    921.06,            0.00),
                // Settled on the maturity date: the final coupon and the principal, scheduled on that date, are the
                // seller's, so the buyer receives nothing (F-006: a cashflow scheduled on the settlement date is not
                // received; it was 102.50 before T-0043), and its yield from a price is refused (#54).
                Arguments.of(date(2019, 11, 1), date(2022, 11, 1), 0.05,   100.0,    date(2022, 11, 1),
                               0.00,   0.00,  0.00,      0.0,      0.00,            0.00),
                Arguments.of(date(2019, 11, 1), date(2022, 11, 1), 0.05,   100.0,    date(2022, 11, 2),
                               0.00,   0.00,  0.00,      0.0,      0.00,            0.00)
            );
        }

        /// The bonds settled before maturity: with none of its cash flows left, a bond's yield from a price or present
        /// value is refused (#54, `NoCashflowRemainingCalcsTest`), where it was 0.
        public static Stream<Arguments> solvableBondProvider() {
            return fixedCouponBondProvider()
                .filter(a -> ((LocalDate) a.get()[4]).isBefore((LocalDate) a.get()[1]));
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
        public void testPresentValueFromYield(final LocalDate firstSettleDate, final LocalDate maturity,
                final double coupon, final double notional, final LocalDate settleDate, final double expectedPv,
                final double price, final double yield, final double duration, final double convexity,
                final double accrued) {

            final LocalDate tradeDate = settleDate;

            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();

            double pv = CashflowYieldCalculations.presentValueFromYield(cashflows,  tradeDate, settleDate, yield,
                    bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, Scenario.empty());
            assertEquals(expectedPv, pv, TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
        public void testPresentValueFromYieldWithDerivatives(final LocalDate firstSettleDate, final LocalDate maturity,
                final double coupon, final double notional, final LocalDate settleDate, final double pv,
                final double price, final double yield, final double duration, final double convexity,
                final double accrued) {

            final LocalDate tradeDate = settleDate;

            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();

            DerivativeStructure yieldD = new DSFactory(1, 2).variable(0, yield);
            DerivativeStructure pvD = CashflowYieldCalculations.presentValueFromYield(cashflows, tradeDate, settleDate,
                    yieldD, bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, Scenario.empty());
            assertEquals(pv, pvD.getValue(), TOLERANCE);
            assertEquals(duration, pvD.getPartialDerivative(1), TOLERANCE);
            assertEquals(convexity, pvD.getPartialDerivative(2), TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("solvableBondProvider")
        public void testYieldFromPresentValue(final LocalDate firstSettleDate, final LocalDate maturity,
                final double coupon, final double notional, final LocalDate settleDate, final double pv,
                final double price, final double yield, final double duration, final double convexity,
                final double accrued) {

            final LocalDate tradeDate = settleDate;
            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();

            double actualYield = CashflowYieldCalculations.yieldFromPresentValue(cashflows, tradeDate, settleDate, pv,
                    bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, Scenario.empty(),
                    BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
            assertEquals(yield, actualYield, TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
        public void testPriceFromYield(final LocalDate firstSettleDate, final LocalDate maturity, final double coupon,
                final double notional, final LocalDate settleDate, final double pv, final double price,
                final double yield, final double duration, final double convexity, final double accrued) {

            final LocalDate tradeDate = settleDate;
            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();
            double actualPrice = CashflowYieldCalculations.priceFromYield(cashflows, tradeDate, settleDate, yield,
                    bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, CLEAN_PRICE, Scenario.empty());
            assertEquals(price, actualPrice, TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
        public void testPriceFromYieldAnalysis(final LocalDate firstSettleDate, final LocalDate maturity,
                final double coupon, final double notional, final LocalDate settleDate, final double pv,
                final double price, final double yield, final double duration, final double convexity,
                final double accrued) {

            final LocalDate tradeDate = settleDate;
            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();
            final Analysis analysis = analyze(cashflows, CLEAN_PRICE, new YieldQuote(yield, tradeDate, settleDate,
                    Markets.DEFAULT_BOND_MARKET), YIELD_ANALYSIS);
            assertYieldAnalysis(analysis, pv, price, yield, duration, convexity, accrued, settleDate);
        }

        @ParameterizedTest
        @MethodSource("solvableBondProvider")
        public void testYieldFromPrice(final LocalDate firstSettleDate, final LocalDate maturity, final double coupon,
                final double notional, final LocalDate settleDate, final double pv, final double price,
                final double yield, final double duration, final double convexity, final double accrued) {

            final LocalDate tradeDate = settleDate;
            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();
            double actualYield = CashflowYieldCalculations.yieldFromPrice(cashflows, tradeDate, settleDate, price,
                    bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, CLEAN_PRICE, Scenario.empty(),
                    BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
            assertEquals(yield, actualYield, TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("solvableBondProvider")
        public void testYieldFromPriceAnalysis(final LocalDate firstSettleDate, final LocalDate maturity,
                final double coupon, final double notional, final LocalDate settleDate, final double pv,
                final double price, final double yield, final double duration, final double convexity,
                final double accrued) {

            final LocalDate tradeDate = settleDate;
            FixedCouponBond bond = FixedCouponBond.builder()
                    .setFirstSettleDate(firstSettleDate)
                    .setMaturityDate(maturity)
                    .setAnnualRate(coupon)
                    .setCouponRateBasis(TEST_RATE_BASIS)
                    .setYieldBasis(TEST_RATE_BASIS)
                    .setOriginalNotional(notional)
                    .build();

            CashflowSchedule cashflows = bond.getCashflows();
            final Analysis analysis = analyze(cashflows, CLEAN_PRICE, new PriceQuote(price, tradeDate, settleDate,
                    Markets.DEFAULT_BOND_MARKET), YIELD_ANALYSIS);
            assertYieldAnalysis(analysis, pv, price, yield, duration, convexity, accrued, settleDate);
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
        public void testYieldToMaturityMatchesYieldToWorstForNoncallableBonds(final LocalDate firstSettleDate,
                final LocalDate maturity, final double coupon, final double notional, final LocalDate settleDate,
                final double pv, final double price, final double yield, final double duration, final double convexity,
                final double accrued) {

            final LocalDate tradeDate = settleDate;
            FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(firstSettleDate)
                .setMaturityDate(maturity)
                .setAnnualRate(coupon)
                .setCouponRateBasis(TEST_RATE_BASIS)
                .setYieldBasis(TEST_RATE_BASIS)
                .setOriginalNotional(notional)
                .build();

            CashflowSchedule cashflows = bond.getCashflows();
            double pvYTM = CashflowPresentValueCalculations.presentValueToMaturity(cashflows, tradeDate, settleDate,
                Scenario.empty(), (currentDate, futureDate) ->
                        bond.getYieldBasis().discountFactor(yield, currentDate, futureDate)
                    )
                    .getPresentValue();

            CashflowSchedule remainingCashflows = cashflows.remaining(settleDate, Scenario.empty());
            double remainingNotional = CashflowCalculations.remainingNotional(cashflows, settleDate, Scenario.empty());

            final List<EmbeddedOptionEval> noOptionEvals = Collections.emptyList();
            double pvYTW = CashflowPresentValueCalculations.presentValueToOptionExercise(Algebras.DOUBLE, 0.0,
                    remainingCashflows, remainingNotional, tradeDate, settleDate, noOptionEvals, NO_STRATEGY,
                    Scenario.empty(), (currentDate, futureDate) ->
                            bond.getYieldBasis().discountFactor(yield, currentDate, futureDate)
                        )
                        .getPresentValue();

            assertEquals(pvYTM, pvYTW, 0.000000001);
        }
    }

    /// Yield to worst from a price honours the price convention (#5: it treated every price as clean).
    /// The full (dirty) price is the clean price plus accrued interest: Standard Securities Calculation Methods,
    /// Volume 1 (Securities Industry Association, 1993), and the 30/360 day count of ISDA 2006 section 4.16(f).
    @Nested
    class YieldToWorstPriceConventionTests {

        /// 2019-11-01 to 2020-02-01 is 90 days in 30/360, a quarter of a year: accrued = 100 * 5% * 90/360.
        private static final double ACCRUED = 1.25;
        private static final double CLEAN = 99.0;
        private static final LocalDate SETTLE = date(2020, 2, 1);

        private final FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(date(2019, 11, 1))
                .setMaturityDate(date(2022, 11, 1))
                .setAnnualRate(0.05)
                .setCouponRateBasis(TEST_RATE_BASIS)
                .setYieldBasis(TEST_RATE_BASIS)
                .setOriginalNotional(100.0)
                .build();

        @Test
        @DisplayName("a dirty price gives the yield of the clean price it includes")
        void testYieldToWorstFromDirtyPrice() {
            CashflowSchedule cashflows = bond.getCashflows();
            List<EmbeddedOption> options = Collections.emptyList();

            double fromClean = CashflowYieldToWorstCalculations.yieldToWorstFromPrice(cashflows, CLEAN,
                    TEST_RATE_BASIS, SETTLE, SETTLE, PriceConvention.CLEAN_PRICE, options);
            double fromDirty = CashflowYieldToWorstCalculations.yieldToWorstFromPrice(cashflows, CLEAN + ACCRUED,
                    TEST_RATE_BASIS, SETTLE, SETTLE, PriceConvention.DIRTY_PRICE, options);

            // The same present value goes to the same solver, so the yields agree to rounding.
            assertEquals(fromClean, fromDirty, 1e-12);
        }

        @Test
        @DisplayName("the analysis from a dirty price has the yield of the clean price, and the dirty price")
        void testYieldToWorstAnalysisFromDirtyPrice() {
            CashflowSchedule cashflows = bond.getCashflows();
            final Analysis fromClean = analyze(cashflows, PriceConvention.CLEAN_PRICE, new PriceQuote(CLEAN, SETTLE,
                    SETTLE, Markets.DEFAULT_BOND_MARKET), Measures.ACCRUED, Measures.YIELD_TO_WORST);
            final Analysis fromDirty = analyze(cashflows, PriceConvention.DIRTY_PRICE, new PriceQuote(CLEAN + ACCRUED,
                    SETTLE, SETTLE, Markets.DEFAULT_BOND_MARKET), Measures.YIELD_TO_WORST, Measures.PRESENT_VALUE);

            assertEquals(ACCRUED, fromClean.getDouble(Measures.ACCRUED), 1e-9);
            // The same present value goes to the same solver, so the yields agree to rounding.
            assertEquals(fromClean.getDouble(Measures.YIELD_TO_WORST), fromDirty.getDouble(Measures.YIELD_TO_WORST),
                    1e-12);
            // The dirty price at the solved yield to worst is the dirty price quoted, to the solver's accuracy: calc's
            // price to worst under the dirty convention, as the analysis recomputed it until #74.
            assertEquals(CLEAN + ACCRUED, CashflowYieldToWorstCalculations.priceFromYieldToWorst(cashflows,
                    fromDirty.getDouble(Measures.YIELD_TO_WORST), TEST_RATE_BASIS, SETTLE, SETTLE,
                    PriceConvention.DIRTY_PRICE, Collections.emptyList()), TOLERANCE);
        }
    }
}
