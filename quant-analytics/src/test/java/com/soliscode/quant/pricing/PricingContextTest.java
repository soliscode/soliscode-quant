/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.OptionConventions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/// The pricing context's settings and defaults (F-001 requirements R-06, R-07, R-09; design sections 3 and 19.4).
@DisplayName("The pricing context")
class PricingContextTest {

    private static final Symbol<ZeroRateCurve> CURVE = Symbol.of("T-0071 curve", ZeroRateCurve.class);
    private static final Symbol<FactorPath<Double>> VOLATILITY = Symbol.ofGenericType("T-0071 vol",
            FactorPath.class);

    @Test
    @DisplayName("only the scenario is required; the rest have their defaults")
    void defaults() {
        final PricingContext context = PricingContext.builder(Scenario.empty()).build();
        assertSame(LatticeModel.bdt(), context.getModel());
        assertSame(PricingCache.none(), context.getCache());
        assertThat(context.getOptionConvention()).isEmpty();
        assertThat(context.getDiscountCurveSymbol()).isEmpty();
        assertThat(context.getVolatilitySymbol()).isEmpty();
        assertThat(context.getYieldSolverConfig()).isEmpty();
        assertThat(context.getYieldToWorstSolverConfig()).isEmpty();
        assertThat(context.getZSpreadSolverConfig()).isEmpty();
        assertThat(context.getModelSpreadSolverConfig()).isEmpty();
        assertThat(context.getParRateSolverConfig()).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> PricingContext.builder(null)).withMessage("scenario");
        assertThatNullPointerException().isThrownBy(() -> PricingContext.builder(Scenario.empty()).setModel(null))
                .withMessage("model");
        assertThatNullPointerException().isThrownBy(() -> PricingContext.builder(Scenario.empty()).setCache(null))
                .withMessage("cache");
    }

    @Test
    @DisplayName("toBuilder and withScenario keep every setting")
    void copies() {
        final PricingCache cache = PricingCache.bounded(3);
        final ValuationModel model = new ValuationModel() {
            @Override
            public String getName() {
                return "test";
            }

            @Override
            public SpreadKind getSpreadKind() {
                return SpreadKind.OAS;
            }

            @Override
            public boolean valuesRateDependentOptions() {
                return true;
            }

            @Override
            public boolean hasVolatility() {
                return false;
            }

            @Override
            public ModelValuation prepare(final ValuationRequest request) {
                return DiscountingModel.INSTANCE.prepare(request);
            }
        };
        final PricingContext context = PricingContext.builder(Scenario.empty())
                .setModel(model)
                .setOptionConvention(OptionConventions.ALL_NEVER)
                .setDiscountCurveSymbol(CURVE)
                .setVolatilitySymbol(VOLATILITY)
                .setYieldSolverConfig(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG)
                .setYieldToWorstSolverConfig(BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG)
                .setZSpreadSolverConfig(BondCalculations.DEFAULT_OAS_SOLVER_CONFIG)
                .setModelSpreadSolverConfig(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG)
                .setParRateSolverConfig(BondCalculations.DEFAULT_OAS_SOLVER_CONFIG)
                .setCache(cache)
                .build();
        final Scenario other = Scenario.empty().overrideFactor(CURVE, AnalyzeAgainstBondTest.flat(
                LocalDate.of(2026, 1, 1), 0.04));
        for (final PricingContext copy : new PricingContext[] {context.toBuilder().build(),
                context.withScenario(other)}) {
            assertEquals(context.getOptionConvention(), copy.getOptionConvention());
            assertEquals(context.getDiscountCurveSymbol(), copy.getDiscountCurveSymbol());
            assertEquals(context.getVolatilitySymbol(), copy.getVolatilitySymbol());
            assertEquals(context.getYieldSolverConfig(), copy.getYieldSolverConfig());
            assertEquals(context.getYieldToWorstSolverConfig(), copy.getYieldToWorstSolverConfig());
            assertEquals(context.getZSpreadSolverConfig(), copy.getZSpreadSolverConfig());
            assertEquals(context.getModelSpreadSolverConfig(), copy.getModelSpreadSolverConfig());
            assertEquals(context.getParRateSolverConfig(), copy.getParRateSolverConfig());
            assertSame(cache, copy.getCache());
            assertSame(model, copy.getModel());
        }
        assertSame(other, context.withScenario(other).getScenario());
    }

    @Test
    @DisplayName("the context's curve symbol and option convention reach analyze and prepare alike (R-07, R-09)")
    void curveAndConvention() {
        final Bond bond = AnalyzeAgainstBondTest.callable();
        final LocalDate trade = LocalDate.of(2026, 1, 15);
        final Quote quote = Quote.ofPrice(103.0, trade, bond.getMarket());
        // The curve only under the context's symbol: the quote's market names another.
        final Scenario scenario = Scenario.empty().overrideFactor(CURVE, AnalyzeAgainstBondTest.flat(
                quote.getSettleDate().minusDays(10), 0.04));
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario).setDiscountCurveSymbol(CURVE)
                .setOptionConvention(OptionConventions.ALL_NEVER).build());
        final Analysis analysis = engine.analyze(bond, quote, Measures.Z_SPREAD, Measures.YIELD,
                Measures.REDEMPTION_DATE);
        final PreparedInstrument prepared = engine.prepare(bond, trade, quote.getSettleDate());
        assertEquals(prepared.zSpreadFromPrice(103.0), analysis.getDouble(Measures.Z_SPREAD));
        assertEquals(prepared.yieldFromPrice(103.0), analysis.getDouble(Measures.YIELD));
        // ALL_NEVER prices to maturity, where the bond's own convention would call.
        assertEquals(bond.getMaturityDate(), analysis.get(Measures.REDEMPTION_DATE));
        final PricingEngine own = PricingEngine.of(PricingContext.builder(scenario).setDiscountCurveSymbol(CURVE)
                .build());
        assertThat(own.analyze(bond, quote, Measures.REDEMPTION_DATE).get(Measures.REDEMPTION_DATE))
                .isBefore(bond.getMaturityDate());
    }

    @Test
    @DisplayName("forInstrument takes the market convention's yield solver, or none, and every other default (22.1)")
    void forInstrument() {
        final Scenario scenario = Scenario.empty();
        final Bond treasury = AnalyzeAgainstBondTest.treasury();
        final PricingContext context = PricingContext.forInstrument(treasury, scenario);
        final var config = Markets.US_TREASURY_BOND_MARKET.getMarketConvention().getYieldSolverConfig();
        assertThat(config).isPresent();
        assertEquals(config, context.getYieldSolverConfig());
        assertEquals(config, context.getYieldToWorstSolverConfig());
        assertSame(scenario, context.getScenario());
        assertSame(LatticeModel.bdt(), context.getModel());
        assertSame(PricingCache.none(), context.getCache());
        assertSame(Bumps.DEFAULT, context.getBumps());
        assertThat(context.getOptionConvention()).isEmpty();
        assertThat(context.getDiscountCurveSymbol()).isEmpty();
        assertThat(context.getVolatilitySymbol()).isEmpty();
        assertThat(context.getZSpreadSolverConfig()).isEmpty();
        assertThat(context.getModelSpreadSolverConfig()).isEmpty();

        // The default bond market's convention sets no yield solver, so neither does the context.
        final PricingContext none = PricingContext.forInstrument(AnalyzeAgainstBondTest.callable(), scenario);
        assertThat(Markets.DEFAULT_BOND_MARKET.getMarketConvention().getYieldSolverConfig()).isEmpty();
        assertThat(none.getYieldSolverConfig()).isEmpty();
        assertThat(none.getYieldToWorstSolverConfig()).isEmpty();

        assertThatNullPointerException().isThrownBy(() -> PricingContext.forInstrument(null, scenario))
                .withMessage("instrument");
        assertThatNullPointerException().isThrownBy(() -> PricingContext.forInstrument(treasury, null))
                .withMessage("scenario");
    }
}
