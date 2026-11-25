/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.AbstractBond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.option.OptionStyle;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// F-001 design section 22.11, the user's two decisions on #74: a present value from a quote reads no accrued
/// interest it does not need, and `PRICE_TO_WORST` is the price of a yield taken as a yield to worst, the inverse of
/// `YIELD_TO_WORST`. The references are `calc`'s `CashflowYieldToWorstCalculations.priceFromYieldToWorst`, which the
/// bond's removed `priceFromYieldToWorst` called, and the engine's own measures that read no accrued interest.
@DisplayName("the conversion's accrued interest, and the price to worst")
class ConversionAndPriceToWorstTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final double RELATIVE = 1e-12;
    private static final Symbol<Double> ACCRUAL_FACTOR = Symbol.of("T-0074 accrual factor", Double.class);

    /// A caller's instrument: the Treasury's terms, but an accrued interest that needs a factor no cash flow reads.
    private static Priceable accruesOnAMissingFactor() {
        final FixedCouponBond treasury = AnalyzeAgainstBondTest.treasury();
        final PricingTerms terms = treasury.getPricingTerms();
        final PricingTerms own = PricingTerms.builder(terms.getCashflows(), terms.getMarketConvention(),
                terms.getPriceConvention())
                .setYieldBasis(terms.getYieldBasis().orElseThrow())
                .setDiscountTo(terms.getDiscountTo())
                .setAccruedInterest((date, scenario) -> scenario.requireFactor(ACCRUAL_FACTOR))
                .build();
        return new Priceable() {
            @Override
            public Market getMarket() {
                return treasury.getMarket();
            }

            @Override
            public PricingTerms getPricingTerms() {
                return own;
            }
        };
    }

    private static MeasureResult.Failure<?> failure(final Analysis analysis, final Measure<?> measure) {
        return assertInstanceOf(MeasureResult.Failure.class, analysis.result(measure), measure.getName());
    }

    @Test
    @DisplayName("from a z-spread, yield or OAS quote, a missing accrued interest fails only PRICE, PRICE_TO_WORST "
            + "and ACCRUED; from a price quote it fails every measure")
    void accruedInterestOnlyWhereRead() {
        final Priceable instrument = accruesOnAMissingFactor();
        final Market market = instrument.getMarket();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(PricingContext.forInstrument(instrument, scenario));
        final List<Measure<?>> values = List.of(Measures.PRESENT_VALUE, Measures.YIELD, Measures.Z_SPREAD,
                Measures.MODIFIED_DURATION, Measures.Z_SPREAD_DURATION, Measures.YIELD_TO_WORST);
        final List<Measure<?>> needAccrued = List.of(Measures.PRICE, Measures.PRICE_TO_WORST, Measures.ACCRUED);
        for (final Quote quote : List.of(Quote.ofZSpread(0.005, TRADE, market), Quote.ofYield(0.045, TRADE, market),
                Quote.ofOAS(0.005, TRADE, market))) {
            final Analysis analysis = TestEngines.analyze(engine.getContext(), instrument, quote,
                    values.toArray(new Measure<?>[0]));
            for (final Measure<?> measure : values) {
                assertTrue(analysis.result(measure).isValue(), () -> quote + " " + analysis.result(measure));
            }
            final Analysis failed = TestEngines.analyze(engine.getContext(), instrument, quote,
                    needAccrued.toArray(new Measure<?>[0]));
            for (final Measure<?> measure : needAccrued) {
                final MeasureResult.Failure<?> f = failure(failed, measure);
                assertEquals(MeasureErrorKind.MISSING_DATA, f.kind(), quote + " " + measure.getName());
                assertInstanceOf(MissingFactorException.class, f.getCause().orElseThrow());
            }
        }
        final PriceQuote price = Quote.ofPrice(96.5, TRADE, market);
        final Analysis fromPrice = TestEngines.analyze(engine.getContext(), instrument, price, Measures.PRICE,
                Measures.PRESENT_VALUE, Measures.YIELD, Measures.Z_SPREAD);
        for (final Measure<?> measure : List.of(Measures.PRICE, Measures.PRESENT_VALUE, Measures.YIELD,
                Measures.Z_SPREAD)) {
            assertEquals(MeasureErrorKind.MISSING_DATA, failure(fromPrice, measure).kind(), measure.getName());
        }
        // With the factor, the instrument's present value from a z-spread is the Treasury's.
        final Scenario withFactor = scenario.overrideFactor(ACCRUAL_FACTOR, 0.0);
        final Quote zSpread = Quote.ofZSpread(0.005, TRADE, market);
        assertEquals(PricingEngine.of(PricingContext.forInstrument(AnalyzeAgainstBondTest.treasury(), scenario))
                .analyze(AnalyzeAgainstBondTest.treasury(), zSpread, Measures.PRESENT_VALUE)
                .getDouble(Measures.PRESENT_VALUE), engine.analyze(instrument, zSpread, Measures.PRESENT_VALUE)
                .getDouble(Measures.PRESENT_VALUE));
        assertEquals(0.0, PricingEngine.of(PricingContext.forInstrument(instrument, withFactor))
                .analyze(instrument, zSpread, Measures.ACCRUED).getDouble(Measures.ACCRUED));
    }

    /// `calc`'s price from a yield to worst on a basis, as the bond's removed `priceFromYieldToWorst` gave it.
    private static double calcPriceToWorst(final AbstractBond bond, final double yield, final InterestRateBasis basis,
            final LocalDate settle, final Scenario scenario) {
        return calcPriceToWorst(bond, yield, basis, settle, scenario, TRADE);
    }

    private static double calcPriceToWorst(final AbstractBond bond, final double yield, final InterestRateBasis basis,
            final LocalDate settle, final Scenario scenario, final LocalDate trade) {
        final var discountTo = bond.getPricingTerms().getDiscountTo();
        if (bond instanceof ZeroCouponBond zero) {
            return CashflowYieldToWorstCalculations.priceFromYieldToWorst(
                    (PrincipalPayment) zero.getCashflows().get(0), discountTo, zero.getOriginalNotional(), yield,
                    basis, trade, settle, zero.getPeriodDates(), zero.getOptions());
        }
        return CashflowYieldToWorstCalculations.priceFromYieldToWorst(bond.getCashflows(), yield, basis, trade,
                settle, bond.getPriceConvention(), bond.getOptions(), scenario, discountTo);
    }

    @Test
    @DisplayName("PRICE_TO_WORST from a yield quote is calc's price from a yield to worst, and inverts the yield to "
            + "worst on the quote's basis")
    void priceToWorstIsCalcs() {
        final FixedCouponBond premium = FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.08)
                .addOption(new EmbeddedFullCallOption(102.0, new AmericanOptionStyle(LocalDate.of(2028, 3, 1),
                        LocalDate.of(2035, 3, 1), 30), false))
                .build();
        for (final AbstractBond bond : List.of(AnalyzeAgainstBondTest.callable(), premium,
                AnalyzeAgainstBondTest.zero(), AnalyzeAgainstBondTest.treasury())) {
            final Market market = bond.getMarket();
            final Scenario scenario = AnalyzeAgainstBondTest.scenario(market, 0.04);
            final PricingContext context = PricingContext.forInstrument(bond, scenario);
            for (final YieldQuote quote : List.of(Quote.ofYield(0.045, TRADE, market),
                    new YieldQuote(0.045, TRADE, Quote.ofYield(0.045, TRADE, market).getSettleDate(), market,
                            InterestRateBases.DEFAULT))) {
                final InterestRateBasis basis = quote.getBasis().orElse(bond.getYieldBasis());
                final double expected = calcPriceToWorst(bond, 0.045, basis, quote.getSettleDate(), scenario);
                final double priceToWorst = TestEngines.value(context, bond, quote, Measures.PRICE_TO_WORST);
                assertThat(priceToWorst).as(bond + " " + quote).isCloseTo(expected,
                        within(Math.abs(expected) * RELATIVE));
                // The inverse: the yield to worst on the quote's basis from a price quote of that price.
                final double yieldToWorst = TestEngines.value(context, bond, Quote.ofPrice(priceToWorst, TRADE,
                        market), Measures.yieldToWorst(basis));
                assertEquals(0.045, yieldToWorst, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getAccuracy());
            }
        }
    }

    /// A call that its own exercise rule never exercises: `ONLY_OPTIMAL_CALLS` follows that rule, while the yield to
    /// worst forces every call on its date.
    static final class DecliningCall extends EmbeddedFullCallOption {

        DecliningCall(final double price, final OptionStyle style) {
            super(price, style, false);
        }

        @Override
        public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
                final double originalNotional, final double currentNotional, final Scenario scenario) {
            return false;
        }
    }

    @Test
    @DisplayName("a call whose own rule declines it: PRICE_TO_WORST still forces it, as calc's price to worst does, "
            + "where PRICE under ONLY_OPTIMAL_CALLS prices to maturity")
    void priceToWorstForcesADecliningCall() {
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.08)
                .addOption(new DecliningCall(100.0, new AmericanOptionStyle(LocalDate.of(2028, 3, 1),
                        LocalDate.of(2035, 3, 1), 30)))
                .build();
        final Market market = bond.getMarket();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(market, 0.04);
        final YieldQuote quote = Quote.ofYield(0.05, TRADE, market);
        final double expected = calcPriceToWorst(bond, 0.05, bond.getYieldBasis(), quote.getSettleDate(), scenario);
        final double priceToWorst = TestEngines.value(PricingContext.forInstrument(bond, scenario), bond, quote,
                Measures.PRICE_TO_WORST);
        assertThat(priceToWorst).isCloseTo(expected, within(Math.abs(expected) * RELATIVE));
        final double toConvention = TestEngines.value(TestEngines.withConvention(bond, scenario,
                OptionConventions.ONLY_OPTIMAL_CALLS), bond, quote, Measures.PRICE);
        final double toMaturity = TestEngines.value(TestEngines.withConvention(bond, scenario,
                OptionConventions.ALL_NEVER), bond, quote, Measures.PRICE);
        assertEquals(toMaturity, toConvention, Math.abs(toMaturity) * RELATIVE);
        // At 5% the 8% bond is above par, so a call at 100 is the worst redemption: its forced price is lower.
        assertThat(priceToWorst).isLessThan(toMaturity);
    }

    /// A call whose exercise test reads a factor the scenario does not hold: only the convention's walk asks it.
    static final class FactorCall extends EmbeddedFullCallOption {

        FactorCall(final double price, final OptionStyle style) {
            super(price, style, false);
        }

        @Override
        public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
                final double originalNotional, final double currentNotional, final Scenario scenario) {
            return presentValue > scenario.requireFactor(ACCRUAL_FACTOR);
        }
    }

    @Test
    @DisplayName("PRICE_TO_WORST from a yield prices the forced redemptions alone: a call whose exercise test needs a "
            + "missing factor fails PRICE, not PRICE_TO_WORST")
    void priceToWorstReadsNoConversion() {
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.08)
                .addOption(new FactorCall(100.0, new AmericanOptionStyle(LocalDate.of(2028, 3, 1),
                        LocalDate.of(2035, 3, 1), 30)))
                .build();
        final Market market = bond.getMarket();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(market, 0.04);
        final YieldQuote quote = Quote.ofYield(0.05, TRADE, market);
        final Analysis analysis = TestEngines.analyze(PricingContext.forInstrument(bond, scenario), bond, quote,
                Measures.PRICE, Measures.PRICE_TO_WORST);
        assertEquals(MeasureErrorKind.MISSING_DATA, failure(analysis, Measures.PRICE).kind());
        final double expected = calcPriceToWorst(bond, 0.05, bond.getYieldBasis(), quote.getSettleDate(), scenario);
        assertThat(analysis.getDouble(Measures.PRICE_TO_WORST)).isCloseTo(expected,
                within(Math.abs(expected) * RELATIVE));
        // A quote that is not finite is still refused.
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure(TestEngines.analyze(PricingContext.forInstrument(bond,
                scenario), bond, Quote.ofYield(Double.NaN, TRADE, market), Measures.PRICE_TO_WORST),
                Measures.PRICE_TO_WORST).kind());
    }

    @Test
    @DisplayName("settled at maturity, PRICE_TO_WORST is calc's 0, not a refusal; a spread over a benchmark that is "
            + "not finite is INVALID_INPUT")
    void priceToWorstAtMaturityAndAnInfiniteBenchmark() {
        for (final AbstractBond bond : List.of(AnalyzeAgainstBondTest.zero(), AnalyzeAgainstBondTest.callable())) {
            final Market market = bond.getMarket();
            final LocalDate trade = bond.getMaturityDate();
            final YieldQuote quote = Quote.ofYield(0.05, trade, market);
            final Scenario scenario = Scenario.empty();
            final double expected = calcPriceToWorst(bond, 0.05, bond.getYieldBasis(), quote.getSettleDate(),
                    scenario, trade);
            assertEquals(0.0, expected, bond.toString());
            assertEquals(expected, TestEngines.value(PricingContext.forInstrument(bond, scenario), bond, quote,
                    Measures.PRICE_TO_WORST), bond.toString());
        }
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        // A benchmark whose rate is +infinity at every date, which a ConstantRatePath refuses to hold: a proxy.
        final RatePath infiniteRate = (RatePath) Proxy.newProxyInstance(RatePath.class.getClassLoader(),
                new Class<?>[] {RatePath.class}, (proxy, method, args) -> {
                    if ("getAtDate".equals(method.getName())) {
                        return Double.POSITIVE_INFINITY;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        final Scenario infinite = Scenario.empty().overrideFactor(AnalyzeAgainstBondTest.INDEX, infiniteRate);
        final Analysis analysis = TestEngines.analyze(PricingContext.forInstrument(bond, infinite), bond,
                Quote.ofSpread(0.01, AnalyzeAgainstBondTest.INDEX, TRADE, market), Measures.PRICE_TO_WORST,
                Measures.PRESENT_VALUE, Measures.PRICE);
        for (final Measure<?> measure : List.of(Measures.PRICE_TO_WORST, Measures.PRESENT_VALUE, Measures.PRICE)) {
            assertEquals(MeasureErrorKind.INVALID_INPUT, failure(analysis, measure).kind(), measure.getName());
        }
    }

    @Test
    @DisplayName("price(CONVENTION) is PRICE and price(TO_WORST) PRICE_TO_WORST; from a price quote, PRICE_TO_WORST is "
            + "the quote")
    void factoryAndAPriceQuote() {
        assertSame(Measures.PRICE, Measures.price(YieldKind.CONVENTION));
        assertSame(Measures.PRICE_TO_WORST, Measures.price(YieldKind.TO_WORST));
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Market market = bond.getMarket();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(market, 0.04);
        assertEquals(103.25, TestEngines.value(PricingContext.forInstrument(bond, scenario), bond,
                Quote.ofPrice(103.25, TRADE, market), Measures.PRICE_TO_WORST));
    }
}
