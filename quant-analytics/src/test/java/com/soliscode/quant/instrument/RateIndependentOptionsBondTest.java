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
package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.OASAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedMandatoryTender;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.style.BermudanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond whose options never depend on rates takes the option-free path through `Bond`'s generic analytics
/// (F-007 requirements R-20 to R-25, #59): on the discount curve, as a z-spread, with its options applied by the
/// convention, and with no volatility in the scenario. Since #52 every bond holding an option went to the rate lattice
/// there, and needed a volatility.
///
/// The bond is #52's [OptionPathBondTest] bond, F. J. Fabozzi's: 6.5% annual coupons on 100 from 15 January 2026 to
/// 15 January 2030 on the 30/360 day count of ISDA 2006 section 4.16(f), each 6.5, callable at 100 at the end of
/// years 1, 2 and 3. The curve is the zeros z_n bootstrapped from par yields of 3.5%, 4.2%, 4.7% and 5.2%, compounded
/// annually on 30/360. Its yield basis is Actual/360, so that it differs from the curve's day count: the 1,461 days to
/// maturity are 4.0583… years on it, and 4 on the curve. Traded on Wednesday 14 January 2026, it settles on its issue
/// date with no accrued interest, so its present value and its price on 100 agree.
///
/// The figures on the curve are worked in Python's `decimal` to 60 digits, at a z-spread s added to each zero rate
/// in the curve's compounding (`ZeroRateCurve.discountFactor`):
/// - never called (`ALL_NEVER`): Σ 6.5 (1 + z_n + s)^(−n) for n = 1 to 3, plus 106.5 (1 + z_4 + s)^(−4):
///   104.6430977313102204750173021899835804268 at s = 0, and 103.3818143216127239863301796568470256297 at 35 bp;
/// - called at year 1 (`FIRST_CALL`, `ALWAYS` for the first full call): 106.5 / (1 + z_1 + s), with z_1 = 3.5%:
///   102.8985507246376811594202898550724637681 at s = 0, and 102.5517573423206547905633124699085219066 at 35 bp.
///
/// On the lattice at 10% volatility, never called, the bond is worth 103.3816368247004049983630787375529483599 at an
/// OAS of 35 bp, #24's figure in `OASLatticeCallableTest`: an OAS on the lattice and a z-spread on the curve differ
/// even for fixed cash flows (R-25).
///
/// Tolerances: 1e-10 per 100 against the figures on the curve, where no lattice enters; 1e-8 against #24's lattice
/// figure, the calibration's accuracy (F-007 design section 7); 0 for a spread the analysis carries from its quote;
/// and a yield or spread solved from a price, its solver's accuracy, 1e-5.
@DisplayName("A bond whose options never depend on rates takes the option-free path through the generic analytics")
class RateIndependentOptionsBondTest {

    private static final double CURVE_TOLERANCE = 1e-10;
    private static final double LATTICE_TOLERANCE = 1e-8;
    private static final double SPREAD_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();
    private static final double YIELD_TOLERANCE = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getAccuracy();

    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final InterestRateBasis YIELD_BASIS = new InterestRateBasis(DayCounts.ACTUAL_360,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET.withBasis(ANNUAL);

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 14);
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    /// The zeros bootstrapped from the par yields ([com.soliscode.quant.calc.OASLatticeCallableTest]).
    private static final double[] ZEROS = {0.035, 0.04214802573956358794, 0.04735244719241049100,
        0.05270595397335355336};

    private static final double SPREAD = 0.0035;
    private static final double VOLATILITY = 0.10;

    private static final double NEVER_CALLED = 104.6430977313102204750173021899835804268;
    private static final double NEVER_CALLED_AT_35 = 103.3818143216127239863301796568470256297;
    private static final double CALLED_AT_YEAR_ONE = 102.8985507246376811594202898550724637681;
    private static final double CALLED_AT_YEAR_ONE_AT_35 = 102.5517573423206547905633124699085219066;
    /// Never called, on the lattice at 10% volatility and an OAS of 35 bp (#24).
    private static final double LATTICE_AT_35 = 103.3816368247004049983630787375529483599;

    private static LocalDate year(final int n) {
        return SETTLE.plusYears(n);
    }

    private static OptionStyle callDates() {
        return new BermudanOptionStyle(List.of(year(1), year(2), year(3)), 0);
    }

    private static EmbeddedFullCallOption callAtPar() {
        return new EmbeddedFullCallOption(100.0, callDates(), false);
    }

    private static FixedCouponBond.Builder builder() {
        return FixedCouponBond.builder()
                .setMarket(MARKET)
                .setBasis(ANNUAL)
                .setYieldBasis(YIELD_BASIS)
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(year(4))
                .setAnnualRate(0.065);
    }

    private static FixedCouponBond bond(final OptionConvention convention, final EmbeddedOption... options) {
        final FixedCouponBond.Builder builder = builder().setOptionConvention(convention);
        for (final EmbeddedOption option : options) {
            builder.addOption(option);
        }
        return builder.build();
    }

    private static FixedCouponBond callable(final OptionConvention convention) {
        return bond(convention, callAtPar());
    }

    private static ZeroRateCurve curve() {
        final ZeroRateCurve.Builder builder = new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(ANNUAL);
        for (int n = 1; n <= 4; n++) {
            builder.addPoint(n, ZEROS[n - 1]);
        }
        return builder.build();
    }

    /// The curve and no volatility.
    private static Scenario curveOnly() {
        return Scenario.empty().overrideFactor(MARKET.getDiscountCurveSymbol(), curve());
    }

    private static Scenario withVolatility() {
        return curveOnly().overrideFactor(MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(VOLATILITY));
    }

    private static OASQuote oasQuote() {
        final OASQuote quote = Quote.ofOAS(SPREAD, TRADE, MARKET);
        assertEquals(SETTLE, quote.getSettleDate());
        return quote;
    }

    private static ZSpreadQuote zSpreadQuote() {
        return Quote.ofZSpread(SPREAD, TRADE, MARKET);
    }

    /// An option type of a caller's own: never exercised by its value, certain or defeased as asked.
    private static final class OwnOption extends EmbeddedOption {

        private final boolean certain;

        OwnOption(final boolean certainArg, final boolean defeased) {
            super(callDates(), defeased);
            this.certain = certainArg;
        }

        @Override
        public boolean isFullRedemption() {
            return true;
        }

        @Override
        public boolean isIssuerOption() {
            return true;
        }

        @Override
        public boolean isHolderOption() {
            return false;
        }

        @Override
        public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
                final double originalNotional, final double currentNotional, final Scenario scenario) {
            return false;
        }

        @Override
        public Cashflow getCashflowOnExercise(final LocalDate exerciseDate, final ExerciseStrategy strategy,
                final double originalNotional, final double currentNotional, final Scenario scenario) {
            return new FullPrincipalPayment(exerciseDate);
        }

        @Override
        protected EmbeddedOption withExerciseStyle(final OptionStyle exerciseStyleArg) {
            return this;
        }

        @Override
        public boolean isCertain() {
            return certain;
        }
    }

    /// A caller's subclass of the library's full call, certain or defeased as asked.
    private static final class OwnCall extends EmbeddedFullCallOption {

        private final boolean certain;

        OwnCall(final boolean certainArg, final boolean defeased) {
            super(100.0, callDates(), defeased);
            this.certain = certainArg;
        }

        @Override
        public boolean isCertain() {
            return certain;
        }
    }

    /// A convention that includes every option, exercised optimally, but whose `includedOptions` lists none: the
    /// walks read `includeOption`, so the bond still has a rate-dependent option.
    private static final class ListsNone implements OptionConvention {

        @Override
        public boolean includeOption(final EmbeddedOption option, final List<EmbeddedOption> allOptions) {
            return true;
        }

        @Override
        public ExerciseStrategy getStrategyForOption(final EmbeddedOption option) {
            return ExerciseStrategy.OPTIMAL;
        }

        @Override
        public List<EmbeddedOption> includedOptions(final List<EmbeddedOption> options) {
            return List.of();
        }
    }

    @ParameterizedTest
    @EnumSource(ExerciseStrategy.class)
    @DisplayName("a call, a partial call and a put depend on rates under an OPTIMAL policy only")
    void libraryOptionsDependOnRatesWhenOptimal(final ExerciseStrategy strategy) {
        final boolean optimal = strategy.isOptimal();
        assertEquals(optimal, callAtPar().isExerciseRateDependent(strategy));
        assertEquals(optimal, new EmbeddedPartialCallOption(100.0, 25.0, callDates(), false)
                .isExerciseRateDependent(strategy));
        assertEquals(optimal, new EmbeddedPutOption(100.0, callDates(), false).isExerciseRateDependent(strategy));
    }

    @ParameterizedTest
    @EnumSource(ExerciseStrategy.class)
    @DisplayName("certain redemptions and defeased options never depend on rates, and a caller's own options do")
    void otherOptionsUnderEveryStrategy(final ExerciseStrategy strategy) {
        assertFalse(new EmbeddedPrerefunding(year(2), 100.0).isExerciseRateDependent(strategy));
        assertFalse(new EmbeddedMandatoryTender(year(2), 100.0).isExerciseRateDependent(strategy));
        assertFalse(new EmbeddedFullCallOption(100.0, callDates(), true).isExerciseRateDependent(strategy));

        assertTrue(new OwnOption(false, false).isExerciseRateDependent(strategy));
        assertFalse(new OwnOption(true, false).isExerciseRateDependent(strategy));
        assertFalse(new OwnOption(false, true).isExerciseRateDependent(strategy));

        assertTrue(new OwnCall(false, false).isExerciseRateDependent(strategy));
        assertFalse(new OwnCall(true, false).isExerciseRateDependent(strategy));
        assertFalse(new OwnCall(false, true).isExerciseRateDependent(strategy));
    }

    @Test
    @DisplayName("a null strategy is refused, naming it")
    void nullStrategyRefused() {
        final NullPointerException e = assertThrows(NullPointerException.class,
                () -> callAtPar().isExerciseRateDependent(null));
        assertEquals("strategy", e.getMessage());
    }

    @Test
    @DisplayName("a bond has rate-dependent options when the walks consider one that depends on rates")
    void hasRateDependentOptions() {
        assertTrue(callable(OptionConventions.ALL_OPTIMAL).hasRateDependentOptions());
        assertTrue(callable(OptionConventions.ONLY_OPTIMAL_CALLS).hasRateDependentOptions());
        assertFalse(callable(OptionConventions.ALL_NEVER).hasRateDependentOptions());
        assertFalse(callable(OptionConventions.ALL_ALWAYS).hasRateDependentOptions());
        assertFalse(callable(OptionConventions.FIRST_CALL).hasRateDependentOptions());

        final FixedCouponBond put = bond(OptionConventions.ONLY_OPTIMAL_CALLS,
                new EmbeddedPutOption(100.0, callDates(), false));
        assertFalse(put.hasRateDependentOptions());
        final FixedCouponBond prerefunded = bond(OptionConventions.ALL_OPTIMAL,
                new EmbeddedPrerefunding(year(2), 100.0));
        assertFalse(prerefunded.hasRateDependentOptions());
        assertTrue(bond(OptionConventions.ALL_OPTIMAL, new EmbeddedPrerefunding(year(2), 100.0), callAtPar())
                .hasRateDependentOptions());
        final FixedCouponBond defeased = bond(OptionConventions.ALL_OPTIMAL,
                new EmbeddedFullCallOption(100.0, callDates(), true));
        assertFalse(defeased.hasRateDependentOptions());
        assertTrue(callable(new ListsNone()).hasRateDependentOptions());
        assertFalse(builder().build().hasRateDependentOptions());

        assertAll(Stream.of(put, prerefunded, defeased, callable(OptionConventions.ALL_NEVER))
                .map(b -> (Executable) () -> assertTrue(b.hasOptions())));
    }

    /// The conventions under which the callable bond's options do not depend on rates, with its present value at a
    /// zero spread and at 35 bp, and its maximum life on the curve.
    static Stream<Arguments> rateIndependent() {
        return Stream.of(
                Arguments.of("never called", OptionConventions.ALL_NEVER, NEVER_CALLED, NEVER_CALLED_AT_35, 4.0),
                Arguments.of("called at year 1", OptionConventions.FIRST_CALL, CALLED_AT_YEAR_ONE,
                        CALLED_AT_YEAR_ONE_AT_35, 1.0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rateIndependent")
    @DisplayName("each generic analytic values the bond on the curve, with no volatility in the scenario")
    void genericAnalyticsOnTheCurve(final String name, final OptionConvention convention, final double atZero,
            final double atSpread, final double maxLife) {
        final FixedCouponBond bond = callable(convention);
        final Scenario scenario = curveOnly();
        final PriceQuote price = new PriceQuote(atSpread, TRADE, SETTLE, MARKET);

        assertEquals(atZero, bond.presentValue(TRADE, scenario), CURVE_TOLERANCE);
        assertEquals(atSpread, bond.presentValueFromQuote(oasQuote(), scenario), CURVE_TOLERANCE);
        assertEquals(atSpread, bond.priceFromQuote(oasQuote(), scenario), CURVE_TOLERANCE);
        assertEquals(atSpread, bond.priceAnalysisFromQuote(oasQuote(), scenario).getPrice(), CURVE_TOLERANCE);

        final double yield = bond.yieldFromPrice(price, scenario);
        assertEquals(yield, bond.yieldFromQuote(oasQuote(), scenario), YIELD_TOLERANCE);
        assertEquals(yield, bond.yieldAnalysisFromQuote(oasQuote(), scenario).getYield(), YIELD_TOLERANCE);

        assertEquals(SPREAD, bond.zSpreadFromPrice(price, scenario), SPREAD_TOLERANCE);
        assertEquals(SPREAD, bond.zSpreadFromQuote(oasQuote(), scenario), SPREAD_TOLERANCE);
        assertEquals(SPREAD, bond.zSpreadAnalysisFromQuote(oasQuote(), scenario).getSpread(), SPREAD_TOLERANCE);

        assertEquals(SPREAD, bond.oasFromQuote(zSpreadQuote(), scenario), 0.0);
        for (final Quote quote : List.of(oasQuote(), zSpreadQuote())) {
            final OASAnalysis analysis = bond.oasAnalysisFromQuote(quote, scenario);
            assertEquals(SPREAD, analysis.getOas(), 0.0);
            assertEquals(atSpread, analysis.getPrice(), CURVE_TOLERANCE);
            assertEquals(maxLife, analysis.getMaxLife(), 1e-12);
        }
    }

    /// Settled on the maturity date, or two months after it, the bond has no cash flow left: its OAS analysis on the
    /// curve is zero, with no life left, where the solve refused (T-0054). After maturity the maximum life is 0, not
    /// the −60/360 years back to the redemption date.
    @ParameterizedTest
    @ValueSource(strings = {"2030-01-15", "2030-03-15"})
    @DisplayName("settled on or after the maturity date, the OAS analysis on the curve is zero where the solve refused")
    void noCashflowLeft(final LocalDate settle) {
        final FixedCouponBond bond = callable(OptionConventions.ALL_NEVER);
        final Scenario scenario = curveOnly();
        final List<Quote> quotes = List.of(
                new OASQuote(SPREAD, MARKET.getDiscountCurveSymbol(), MARKET.getVolatilitySymbol(), settle, settle,
                        MARKET),
                new ZSpreadQuote(SPREAD, MARKET.getDiscountCurveSymbol(), settle, settle, MARKET));
        for (final Quote quote : quotes) {
            final OASAnalysis analysis = bond.oasAnalysisFromQuote(quote, scenario);
            assertEquals(0.0, analysis.getPresentValue(), 0.0);
            assertEquals(0.0, analysis.getPrice(), 0.0);
            assertEquals(0.0, analysis.getMaxLife(), 0.0);
        }
    }

    @Test
    @DisplayName("a bond whose call is exercised optimally still takes the lattice, and needs the volatility")
    void rateDependentKeepsTheLattice() {
        final FixedCouponBond bond = callable(OptionConventions.ALL_OPTIMAL);
        final Scenario scenario = curveOnly();
        final List<Executable> analytics = List.of(
                () -> bond.presentValue(TRADE, scenario),
                () -> bond.presentValueFromQuote(oasQuote(), scenario),
                () -> bond.priceFromQuote(oasQuote(), scenario),
                () -> bond.priceAnalysisFromQuote(oasQuote(), scenario),
                () -> bond.yieldFromQuote(oasQuote(), scenario),
                () -> bond.yieldAnalysisFromQuote(oasQuote(), scenario),
                () -> bond.zSpreadFromQuote(oasQuote(), scenario),
                () -> bond.zSpreadAnalysisFromQuote(oasQuote(), scenario),
                () -> bond.oasFromQuote(zSpreadQuote(), scenario),
                () -> bond.oasAnalysisFromQuote(zSpreadQuote(), scenario),
                () -> bond.oasAnalysisFromQuote(oasQuote(), scenario));
        assertAll(analytics.stream().map(analytic -> (Executable) () -> {
            final NoSuchElementException e = assertThrows(NoSuchElementException.class, analytic);
            assertTrue(e.getMessage().contains(MARKET.getVolatilitySymbol().toString()), e.getMessage());
        }));
    }

    @Test
    @DisplayName("the methods named for OAS value a bond never called on the lattice, as before")
    void methodsNamedForOASKeepTheLattice() {
        final FixedCouponBond bond = callable(OptionConventions.ALL_NEVER);
        final Scenario scenario = withVolatility();
        assertEquals(LATTICE_AT_35, bond.presentValueFromOAS(oasQuote(), scenario), LATTICE_TOLERANCE);
        assertEquals(LATTICE_AT_35, bond.priceAnalysisFromOAS(oasQuote(), scenario).getPrice(), LATTICE_TOLERANCE);
        assertEquals(SPREAD, bond.oasFromPrice(new PriceQuote(LATTICE_AT_35, TRADE, SETTLE, MARKET), scenario),
                SPREAD_TOLERANCE);

        final Scenario noVolatility = curveOnly();
        assertThrows(NoSuchElementException.class, () -> bond.presentValueFromOAS(oasQuote(), noVolatility));
        assertThrows(NoSuchElementException.class, () -> bond.priceAnalysisFromOAS(oasQuote(), noVolatility));
        assertThrows(NoSuchElementException.class,
                () -> bond.oasFromPrice(new PriceQuote(LATTICE_AT_35, TRADE, SETTLE, MARKET), noVolatility));
    }

    @Test
    @DisplayName("a bond with no options gives a z-spread quote's spread as its OAS analysis, with no volatility")
    void optionFreeZSpreadQuoteAnalysis() {
        final OASAnalysis analysis = builder().build().oasAnalysisFromQuote(zSpreadQuote(), curveOnly());
        assertEquals(SPREAD, analysis.getOas(), 0.0);
        assertEquals(NEVER_CALLED_AT_35, analysis.getPrice(), CURVE_TOLERANCE);
    }
}
