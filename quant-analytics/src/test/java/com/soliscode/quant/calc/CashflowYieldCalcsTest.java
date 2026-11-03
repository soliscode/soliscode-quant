package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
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

    private static LocalDate date(final int year, final int month, final int day) {
        return LocalDate.of(year, month, day);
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
                Arguments.of(date(2019, 11, 1), date(2022, 11, 1), 0.05,   100.0,    date(2022, 11, 1),
                             102.50, 102.50,  0.00,      0.0,      0.00,            0.00),
                Arguments.of(date(2019, 11, 1), date(2022, 11, 1), 0.05,   100.0,    date(2022, 11, 2),
                               0.00,   0.00,  0.00,      0.0,      0.00,            0.00)
            );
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

            DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
            DerivativeStructure pvD = CashflowYieldCalculations.presentValueFromYield(cashflows, tradeDate, settleDate,
                    yieldD, bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, Scenario.empty());
            assertEquals(pv, pvD.getValue(), TOLERANCE);
            assertEquals(duration, pvD.getPartialDerivative(1), TOLERANCE);
            assertEquals(convexity, pvD.getPartialDerivative(2), TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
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
            YieldAnalysis analysis = CashflowYieldCalculations.priceAnalysisFromYield(cashflows, tradeDate, settleDate,
                    yield, bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, CLEAN_PRICE, Scenario.empty());

            assertEquals(pv, analysis.getPresentValue(), TOLERANCE);
            assertEquals(price, analysis.getPrice(), TOLERANCE);
            assertEquals(yield, analysis.getYield(), TOLERANCE);
            assertEquals(duration, analysis.getDuration(), TOLERANCE);
            assertEquals(convexity, analysis.getConvexity(), TOLERANCE);
            assertEquals(settleDate, analysis.getSettleDate());
            assertEquals(accrued, analysis.getAccruedInterest(), TOLERANCE);
        }

        @ParameterizedTest
        @MethodSource("fixedCouponBondProvider")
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
        @MethodSource("fixedCouponBondProvider")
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
            YieldAnalysis analysis = CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, tradeDate, settleDate,
                    price, bond.getYieldBasis(), NO_OPTIONS, NO_STRATEGY, CLEAN_PRICE, Scenario.empty(),
                    BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);

            assertEquals(pv, analysis.getPresentValue(), TOLERANCE);
            assertEquals(price, analysis.getPrice(), TOLERANCE);
            assertEquals(yield, analysis.getYield(), TOLERANCE);
            assertEquals(duration, analysis.getDuration(), TOLERANCE);
            assertEquals(convexity, analysis.getConvexity(), TOLERANCE);
            assertEquals(settleDate, analysis.getSettleDate());
            assertEquals(accrued, analysis.getAccruedInterest(), TOLERANCE);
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
}
