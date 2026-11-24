/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/// The typed errors (F-001 requirements R-31, design sections 15 and 19.8): one measure's error does not stop the
/// others, each failure has its kind, its message names the measure and its cause is the exception thrown, and the
/// entry's refusals are thrown.
@DisplayName("analyze's errors")
class AnalyzeErrorsTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);

    private static <T> MeasureResult.Failure<T> failure(final Analysis analysis, final Measure<T> measure) {
        return assertInstanceOf(MeasureResult.Failure.class, analysis.result(measure));
    }

    @Test
    @DisplayName("a missing curve is MISSING_DATA for the measures that need it, and the others have values")
    void missingCurve() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond,
                Quote.ofPrice(98.0, TRADE, bond.getMarket()), Measures.PRICE, Measures.YIELD, Measures.Z_SPREAD,
                Measures.OAS, Measures.AVERAGE_LIFE);
        assertEquals(98.0, analysis.getDouble(Measures.PRICE));
        assertThat(analysis.result(Measures.YIELD).isValue()).isTrue();
        for (final Measure<Double> measure : List.of(Measures.Z_SPREAD, Measures.OAS, Measures.AVERAGE_LIFE)) {
            final MeasureResult.Failure<Double> failure = failure(analysis, measure);
            assertEquals(MeasureErrorKind.MISSING_DATA, failure.kind());
            assertThat(failure.getCause()).containsInstanceOf(MissingFactorException.class);
            assertThat(failure.message()).startsWith(measure.getName() + ": ");
        }
        assertThat(analysis.getCurve()).isEmpty();
        final MeasureException thrown = org.junit.jupiter.api.Assertions.assertThrows(MeasureException.class,
                () -> analysis.getDouble(Measures.Z_SPREAD));
        assertEquals(Measures.Z_SPREAD, thrown.getMeasure());
        assertEquals(MeasureErrorKind.MISSING_DATA, thrown.getKind());
        assertInstanceOf(MissingFactorException.class, thrown.getCause());
    }

    @Test
    @DisplayName("a price outside the solver's bounds is NOT_CONVERGED, carrying the SolverException and its reason")
    void notConverged() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        // A price of 5 for a 30-year 4.5% bond needs a yield far above the default bounds' 20%.
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond,
                Quote.ofPrice(5.0, TRADE, bond.getMarket()), Measures.YIELD, Measures.PRICE);
        final MeasureResult.Failure<Double> failure = failure(analysis, Measures.YIELD);
        assertEquals(MeasureErrorKind.NOT_CONVERGED, failure.kind());
        final SolverException cause = assertInstanceOf(SolverException.class, failure.cause());
        assertEquals(SolverException.Reason.NO_BRACKET, cause.getReason());
        assertEquals(5.0, analysis.getDouble(Measures.PRICE));
    }

    @Test
    @DisplayName("a quote whose value is not finite is INVALID_INPUT for every measure")
    void nonFiniteQuote() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        for (final double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY}) {
            final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(
                    bond, Quote.ofPrice(value, TRADE, bond.getMarket()), Measures.PRICE, Measures.PRESENT_VALUE,
                    Measures.YIELD);
            for (final Measure<?> measure : analysis.getMeasures()) {
                final MeasureResult.Failure<?> failure = assertInstanceOf(MeasureResult.Failure.class,
                        analysis.result(measure));
                assertEquals(MeasureErrorKind.INVALID_INPUT, failure.kind());
                assertThat(failure.message()).contains("finite");
            }
        }
        // A finite yield whose factor underflows gives an infinite present value: refused too.
        final com.soliscode.quant.rate.InterestRateBasis continuous = new com.soliscode.quant.rate.InterestRateBasis(
                com.soliscode.quant.time.daycount.DayCounts.ACTUAL_365_FIXED,
                new com.soliscode.quant.rate.ContinuousCompounding(), com.soliscode.quant.time.Frequency.ANNUAL);
        final Analysis underflow = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond,
                new com.soliscode.quant.market.quote.YieldQuote(-1000.0, TRADE, TRADE.plusDays(1), bond.getMarket(),
                        continuous), Measures.PRICE, Measures.PRESENT_VALUE);
        for (final Measure<?> measure : underflow.getMeasures()) {
            assertEquals(MeasureErrorKind.INVALID_INPUT, assertInstanceOf(MeasureResult.Failure.class,
                    underflow.result(measure)).kind());
        }
        // A finite clean price whose accrued interest is a caller's NaN: refused too.
        final Priceable nanAccrued = new Priceable() {
            @Override
            public com.soliscode.quant.market.Market getMarket() {
                return bond.getMarket();
            }

            @Override
            public PricingTerms getPricingTerms() {
                return PricingTerms.builder(bond.getCashflows(), bond.getMarket().getMarketConvention(),
                        PriceConvention.CLEAN_PRICE).setAccruedInterest((date, scenario) -> Double.NaN).build();
            }
        };
        final Analysis nan = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(nanAccrued,
                Quote.ofPrice(98.0, TRADE, bond.getMarket()), Measures.PRICE, Measures.PRESENT_VALUE);
        for (final Measure<?> measure : nan.getMeasures()) {
            assertEquals(MeasureErrorKind.INVALID_INPUT, assertInstanceOf(MeasureResult.Failure.class,
                    nan.result(measure)).kind());
        }
        // Under a dirty price the conversion does not read the accrued interest: ACCRUED alone is refused.
        final Priceable dirtyNan = new Priceable() {
            @Override
            public com.soliscode.quant.market.Market getMarket() {
                return bond.getMarket();
            }

            @Override
            public PricingTerms getPricingTerms() {
                return PricingTerms.builder(bond.getCashflows(), bond.getMarket().getMarketConvention(),
                        PriceConvention.DIRTY_PRICE).setAccruedInterest((date, scenario) -> Double.NaN).build();
            }
        };
        final Analysis dirty = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(dirtyNan,
                Quote.ofPrice(98.0, TRADE, bond.getMarket()), Measures.PRICE, Measures.ACCRUED);
        assertEquals(98.0, dirty.getDouble(Measures.PRICE));
        assertEquals(MeasureErrorKind.INVALID_INPUT, assertInstanceOf(MeasureResult.Failure.class,
                dirty.result(Measures.ACCRUED)).kind());
    }

    @Test
    @DisplayName("settlement after the last cash flow is INVALID_INPUT")
    void invalidInput() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final LocalDate late = LocalDate.of(2056, 1, 15);
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario).build()).analyze(bond,
                Quote.ofPrice(100.0, late, bond.getMarket()), Measures.YIELD, Measures.Z_SPREAD);
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(analysis, Measures.YIELD).kind());
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(analysis, Measures.Z_SPREAD).kind());
        assertInstanceOf(IllegalArgumentException.class, failure(analysis, Measures.YIELD).cause());
    }

    @Test
    @DisplayName("the OAS family of a callable under DiscountingModel is NOT_APPLICABLE, its lives are not")
    void oasOfACallable() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario)
                .setModel(DiscountingModel.INSTANCE).build());
        final Analysis analysis = engine.analyze(bond, Quote.ofPrice(101.0, TRADE, bond.getMarket()), Measures.OAS,
                Measures.OAS_DURATION, Measures.OAS_CONVEXITY, Measures.AVERAGE_LIFE, Measures.Z_SPREAD);
        for (final Measure<Double> measure : List.of(Measures.OAS, Measures.OAS_DURATION, Measures.OAS_CONVEXITY)) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE, failure(analysis, measure).kind());
        }
        assertThat(analysis.result(Measures.AVERAGE_LIFE).isValue()).isTrue();
        assertThat(analysis.result(Measures.Z_SPREAD).isValue()).isTrue();
        // An OAS quote cannot become a price under a model that cannot value the call: every measure.
        final Analysis fromOas = engine.analyze(bond, Quote.ofOAS(0.01, TRADE, bond.getMarket()), Measures.PRICE,
                Measures.ACCRUED, Measures.YIELD);
        for (final Measure<?> measure : fromOas.getMeasures()) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE,
                    assertInstanceOf(MeasureResult.Failure.class, fromOas.result(measure)).kind());
        }
    }

    @Test
    @DisplayName("an OAS quote the model cannot value is NOT_APPLICABLE for every measure, even with the index missing")
    void oasQuoteBeforeAccrued() {
        final FixedCouponBond callable = AnalyzeAgainstBondTest.callable();
        // A callable whose accrued interest needs a factor the scenario lacks.
        final Priceable needsIndex = new Priceable() {
            @Override
            public Market getMarket() {
                return callable.getMarket();
            }

            @Override
            public PricingTerms getPricingTerms() {
                return PricingTerms.builder(callable.getCashflows(), callable.getMarket().getMarketConvention(),
                                callable.getPriceConvention())
                                .setOptions(callable.getOptions())
                                .setDefaultOptionConvention(callable.getOptionConvention())
                                .setYieldBasis(callable.getYieldBasis())
                                .setAccruedInterest((date, scenario) -> scenario.requireFactor(
                                        AnalyzeAgainstBondTest.INDEX).getAtDate(date))
                                .build();
            }
        };
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty())
                .setModel(DiscountingModel.INSTANCE).build()).analyze(
                needsIndex, Quote.ofOAS(0.01, TRADE, callable.getMarket()), Measures.PRICE, Measures.OAS);
        for (final Measure<?> measure : analysis.getMeasures()) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE, assertInstanceOf(MeasureResult.Failure.class,
                    analysis.result(measure)).kind(), measure.getName());
        }
    }

    @Test
    @DisplayName("terms with no yield basis: the yield measures are NOT_APPLICABLE, and so is everything from a yield")
    void noYieldBasis() {
        final Market market = Markets.US_TREASURY_BOND_MARKET;
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Priceable noBasis = new Priceable() {
            @Override
            public Market getMarket() {
                return market;
            }

            @Override
            public PricingTerms getPricingTerms() {
                return PricingTerms.builder(bond.getCashflows(), bond.getMarket().getMarketConvention(),
                        PriceConvention.CLEAN_PRICE).build();
            }
        };
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.empty()).build());
        final Analysis analysis = engine.analyze(noBasis, Quote.ofPrice(98.0, TRADE, market), Measures.PRICE,
                Measures.YIELD, Measures.REDEMPTION_DATE, Measures.DV01, Measures.YIELD_TO_WORST);
        assertEquals(98.0, analysis.getDouble(Measures.PRICE));
        for (final Measure<?> measure : List.of(Measures.YIELD, Measures.REDEMPTION_DATE, Measures.DV01,
                Measures.YIELD_TO_WORST)) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE,
                    assertInstanceOf(MeasureResult.Failure.class, analysis.result(measure)).kind());
        }
        // With a basis of its own, the yield is applicable.
        assertThat(engine.analyze(noBasis, Quote.ofPrice(98.0, TRADE, market),
                Measures.yield(InterestRateBases.US_TREASURY_BOND)).result(
                        Measures.yield(InterestRateBases.US_TREASURY_BOND)).isValue()).isTrue();
        final Analysis fromYield = engine.analyze(noBasis, Quote.ofYield(0.05, TRADE, market), Measures.PRICE,
                Measures.ACCRUED);
        for (final Measure<?> measure : fromYield.getMeasures()) {
            assertEquals(MeasureErrorKind.NOT_APPLICABLE,
                    assertInstanceOf(MeasureResult.Failure.class, fromYield.result(measure)).kind());
        }
    }

    @Test
    @DisplayName("the entry refuses a null argument, a null measure and an empty set, and a measure not asked for")
    void refusals() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Quote quote = Quote.ofPrice(98.0, TRADE, bond.getMarket());
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.empty()).build());
        assertThatNullPointerException().isThrownBy(() -> engine.analyze(null, quote, Measures.PRICE))
                .withMessage("instrument");
        assertThatNullPointerException().isThrownBy(() -> engine.analyze(bond, null, Measures.PRICE))
                .withMessage("quote");
        assertThatNullPointerException().isThrownBy(() -> engine.analyze(bond, quote, (Set<Measure<?>>) null))
                .withMessage("measures");
        final Set<Measure<?>> withNull = new HashSet<>();
        withNull.add(null);
        assertThatNullPointerException().isThrownBy(() -> engine.analyze(bond, quote, withNull))
                .withMessage("measure");
        assertThatIllegalArgumentException().isThrownBy(() -> engine.analyze(bond, quote, Set.of()))
                .withMessage("measures must not be empty");
        final Analysis analysis = engine.analyze(bond, quote, Measures.PRICE);
        assertThatThrownBy(() -> analysis.getDouble(Measures.YIELD)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("YIELD");
        assertThatThrownBy(() -> analysis.getNotes(Measures.YIELD)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("an analysis carries the instrument's currency (R-30)")
    void currency() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond,
                Quote.ofPrice(98.0, TRADE, bond.getMarket()), Measures.PRICE);
        assertEquals(java.util.Currency.getInstance("USD"), analysis.getCurrency());
    }
}
