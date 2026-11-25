/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.AbstractBond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.PeriodicCompounding;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/// A caller's own instrument and raw cash flows (F-001 requirements R-03, R-04), the solver's fallback note (R-30),
/// the quote's one conversion (R-02), a caller's model, a present value of zero, and the yield to worst's risk
/// (R-17), as design section 19.9 lists them.
@DisplayName("Callers' instruments and models")
class CallerInstrumentsTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    /// Newton's method with room for `BRENT`, which a valuation without a derivative falls back to: the z-spread's
    /// default 20 evaluations are too few for it.
    private static final SolverConfig MODEL_SPREAD = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-10, 1e-8, 100,
            -0.1, 0.2);

    /// The measures a caller's instrument is held to: every one whose value the terms alone decide.
    private static final List<Measure<?>> MEASURES = List.of(Measures.PRICE, Measures.PRESENT_VALUE,
            Measures.ACCRUED, Measures.YIELD, Measures.REDEMPTION_DATE, Measures.MODIFIED_DURATION,
            Measures.YIELD_TO_WORST, Measures.WORST_DATE, Measures.Z_SPREAD, Measures.Z_SPREAD_DURATION,
            Measures.AVERAGE_LIFE);

    /// A caller's own instrument, implementing only `Priceable`, over another's market and terms.
    private static Priceable ownInstrument(final Priceable of) {
        final PricingTerms terms = of.getPricingTerms();
        return new Priceable() {
            @Override
            public Market getMarket() {
                return of.getMarket();
            }

            @Override
            public PricingTerms getPricingTerms() {
                return terms;
            }
        };
    }

    private static void assertSameMeasures(final AbstractBond bond, final Priceable other, final double price) {
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario)
                .setModel(DiscountingModel.INSTANCE).build());
        final PriceQuote quote = Quote.ofPrice(price, TRADE, bond.getMarket());
        final Analysis expected = engine.analyze(bond, quote, new java.util.LinkedHashSet<>(MEASURES));
        final Analysis actual = engine.analyze(other, quote, new java.util.LinkedHashSet<>(MEASURES));
        for (final Measure<?> measure : MEASURES) {
            assertEquals(expected.get(measure), actual.get(measure), measure.getName());
        }
    }

    @Test
    @DisplayName("a caller's own Priceable gives a coupon bond's and a zero's measures exactly (R-03)")
    void ownPriceable() {
        assertSameMeasures(AnalyzeAgainstBondTest.callable(), ownInstrument(AnalyzeAgainstBondTest.callable()),
                103.0);
        final ZeroCouponBond zero = AnalyzeAgainstBondTest.zero();
        assertSameMeasures(zero, ownInstrument(zero), 80.0);
    }

    @Test
    @DisplayName("a CashflowInstrument from a bond's schedule gives its measures exactly, a zero's with a DiscountBond "
            + "time measure (R-04)")
    void cashflowInstrument() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final CashflowInstrument coupon = CashflowInstrument.builder(bond.getCashflows(),
                (BondMarket) bond.getMarket(), bond.getYieldBasis(), bond.getPriceConvention())
                .setOptions(bond.getOptions()).build();
        assertSameMeasures(bond, coupon, 103.0);

        final ZeroCouponBond zero = AnalyzeAgainstBondTest.zero();
        final BondMarket market = zero.getMarket();
        final CashflowInstrument discount = CashflowInstrument.builder(zero.getCashflows(), market,
                zero.getYieldBasis(), zero.getPriceConvention())
                .setOptions(zero.getOptions())
                .setTimeMeasure(TimeMeasure.discountBond(zero.getPeriodDates(),
                        market.getMarketConvention().getZeroCouponConvention()))
                .build();
        assertSameMeasures(zero, discount, 80.0);
        assertEquals(market, discount.getMarket());
        assertEquals(java.util.Currency.getInstance("USD"), discount.getCurrency());
    }

    @Test
    @DisplayName("a CashflowInstrument's own discount-to function gives calc's price with that function")
    void ownDiscountTo() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        // Each coupon discounted a month later than it is paid.
        final java.util.function.Function<Cashflow, LocalDate> later = cashflow -> cashflow.getDate().plusMonths(1);
        final CashflowInstrument moved = CashflowInstrument.builder(bond.getCashflows(), bond.getMarket(),
                bond.getYieldBasis(), bond.getPriceConvention()).setDiscountTo(later).build();
        final YieldQuote quote = Quote.ofYield(0.05, TRADE, bond.getMarket());
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.empty()).build());
        final double price = engine.analyze(moved, quote, Measures.PRICE).getDouble(Measures.PRICE);
        assertEquals(CashflowYieldCalculations.priceFromYield(bond.getCashflows(), TRADE, quote.getSettleDate(),
                0.05, bond.getYieldBasis(), List.of(), bond.getOptionConvention(), bond.getPriceConvention(),
                Scenario.empty(), later), price);
        assertNotEquals(engine.analyze(bond, quote, Measures.PRICE).getDouble(Measures.PRICE), price);
    }

    /// Periodic compounding without `discountFactorDerivative`, as a caller's own might be.
    private static final class NoDerivative implements Compounding {

        private final Compounding inner = new PeriodicCompounding();

        @Override
        public double compoundFactor(final double annualRate, final double years, final Frequency frequency) {
            return inner.compoundFactor(annualRate, years, frequency);
        }

        @Override
        public <N> N compoundFactor(final N annualRate, final double years, final Frequency frequency) {
            return inner.compoundFactor(annualRate, years, frequency);
        }

        @Override
        public double impliedRate(final double compoundFactor, final double years, final Frequency frequency) {
            return inner.impliedRate(compoundFactor, years, frequency);
        }

        @Override
        public String name() {
            return "NoDerivative";
        }
    }

    @Test
    @DisplayName("a Compounding without discountFactorDerivative notes SOLVER_FALLBACK on the yield and the yield to "
            + "worst, not on the price")
    void solverFallback() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, new NoDerivative(),
                Frequency.SEMIANNUAL);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond,
                Quote.ofPrice(103.0, TRADE, bond.getMarket()), Measures.PRICE, Measures.yield(basis),
                Measures.yieldToWorst(basis), Measures.modifiedDuration(basis));
        assertThat(analysis.getNotes(Measures.yield(basis))).containsExactly(MeasureNote.SOLVER_FALLBACK);
        assertThat(analysis.getNotes(Measures.yieldToWorst(basis))).containsExactly(MeasureNote.SOLVER_FALLBACK);
        assertThat(analysis.getNotes(Measures.modifiedDuration(basis))).containsExactly(MeasureNote.SOLVER_FALLBACK);
        assertThat(analysis.getNotes(Measures.PRICE)).isEmpty();
        // The same yield as Newton's on periodic compounding, within the accuracy.
        final InterestRateBasis periodic = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, new PeriodicCompounding(),
                Frequency.SEMIANNUAL);
        final double newton = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(bond,
                Quote.ofPrice(103.0, TRADE, bond.getMarket()), Measures.yield(periodic))
                .getDouble(Measures.yield(periodic));
        assertThat(analysis.getDouble(Measures.yield(basis))).isCloseTo(newton, within(1e-5));
    }

    /// A caller's model that counts its preparations and valuations, and values on the curve less a liquidity
    /// adjustment of a fixed amount: its spread is a z-spread, but it is not the curve's.
    private static final class CountingModel implements ValuationModel {

        private final AtomicInteger prepared = new AtomicInteger();
        private final AtomicInteger valued = new AtomicInteger();
        private final double adjustment;

        CountingModel(final double adjustmentArg) {
            this.adjustment = adjustmentArg;
        }

        @Override
        public String getName() {
            return "Counting";
        }

        @Override
        public SpreadKind getSpreadKind() {
            return SpreadKind.Z_SPREAD;
        }

        @Override
        public boolean valuesRateDependentOptions() {
            return false;
        }

        @Override
        public boolean hasVolatility() {
            return false;
        }

        @Override
        public ModelValuation prepare(final ValuationRequest request) {
            prepared.incrementAndGet();
            final ModelValuation curve = DiscountingModel.INSTANCE.prepare(request);
            return new ModelValuation() {
                @Override
                public double presentValue(final double spread) {
                    valued.incrementAndGet();
                    return curve.presentValue(spread) - adjustment;
                }

                @Override
                public ModelSensitivity sensitivity(final double spread) {
                    final ModelSensitivity on = curve.sensitivity(spread);
                    return new ModelSensitivity(on.getValue() - adjustment, on.getFirstDerivative(),
                            on.getSecondDerivative());
                }

                @Override
                public ModelLives lives(final double spread) {
                    return curve.lives(spread);
                }
            };
        }
    }

    @Test
    @DisplayName("the quote becomes a price once: one prepare and one solve per call, and from an OAS quote no solve "
            + "(R-02)")
    void oneConversion() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final CountingModel model = new CountingModel(0.0);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario).setModel(model)
                .setModelSpreadSolverConfig(MODEL_SPREAD).build());
        final Analysis analysis = engine.analyze(bond, Quote.ofPrice(96.0, TRADE, bond.getMarket()), Measures.OAS,
                Measures.OAS_DURATION, Measures.OAS_CONVEXITY, Measures.AVERAGE_LIFE, Measures.PRICE);
        assertEquals(1, model.prepared.get());
        // A caller's valuation without a derivative solves by BRENT, noted, since the z-spread kind's method is
        // Newton's.
        assertThat(analysis.getNotes(Measures.OAS)).containsExactly(MeasureNote.SOLVER_FALLBACK);
        final int afterSolve = model.valued.get();
        assertThat(afterSolve).isPositive();
        // One solve: the five measures value the model as often as the OAS alone does.
        final CountingModel alone = new CountingModel(0.0);
        PricingEngine.of(PricingContext.builder(scenario).setModel(alone).setModelSpreadSolverConfig(MODEL_SPREAD)
                .build()).analyze(bond, Quote.ofPrice(96.0, TRADE, bond.getMarket()), Measures.OAS);
        assertEquals(alone.valued.get(), afterSolve);

        final CountingModel fromOas = new CountingModel(0.0);
        PricingEngine.of(PricingContext.builder(scenario).setModel(fromOas).build()).analyze(bond,
                Quote.ofOAS(0.01, TRADE, bond.getMarket()), Measures.OAS, Measures.PRICE, Measures.OAS_DURATION);
        assertEquals(1, fromOas.prepared.get());
        // One valuation, the quote's conversion to a price, and no solve.
        assertEquals(1, fromOas.valued.get());
    }

    @Test
    @DisplayName("a caller's z-spread model that values off the plain curve: the OAS from a z-spread quote is solved "
            + "and reprices it")
    void callersZSpreadModel() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final CountingModel model = new CountingModel(0.5);
        final Quote quote = Quote.ofZSpread(0.0123, TRADE, bond.getMarket());
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario).setModel(model)
                .setModelSpreadSolverConfig(MODEL_SPREAD).build())
                .analyze(bond, quote, Measures.OAS, Measures.Z_SPREAD, Measures.PRESENT_VALUE);
        assertEquals(0.0123, analysis.getDouble(Measures.Z_SPREAD));
        final double oas = analysis.getDouble(Measures.OAS);
        assertNotEquals(0.0123, oas);
        // The model at the OAS gives the quote's present value, within the solver's residual.
        final double presentValue = analysis.getDouble(Measures.PRESENT_VALUE);
        final Analysis atOas = PricingEngine.of(PricingContext.builder(scenario).setModel(model).build())
                .analyze(bond, Quote.ofOAS(oas, TRADE, bond.getMarket()), Measures.PRESENT_VALUE);
        assertThat(atOas.getDouble(Measures.PRESENT_VALUE)).isCloseTo(presentValue, within(1e-8));
        // Without room for BRENT, the default budget runs out: NOT_CONVERGED, a typed error, not an exception.
        final Analysis tight = PricingEngine.of(PricingContext.builder(scenario).setModel(model).build())
                .analyze(bond, quote, Measures.OAS);
        assertEquals(MeasureErrorKind.NOT_CONVERGED, assertInstanceOf(MeasureResult.Failure.class,
                tight.result(Measures.OAS)).kind());
    }

    /// A caller's model whose spread is an OAS: the curve's valuation, with its derivative, under another name.
    private static class OasKindModel implements ValuationModel {

        @Override
        public String getName() {
            return "OAS kind";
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
    }

    @Test
    @DisplayName("a model whose spread is an OAS solves it by BRENT by default, and by Newton where its settings say, "
            + "neither noted, and is not the z-spread's shortcut")
    void oasKindModel() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final Quote quote = Quote.ofZSpread(0.0123, TRADE, bond.getMarket());
        final Analysis byDefault = PricingEngine.of(PricingContext.builder(scenario).setModel(new OasKindModel())
                .build()).analyze(bond, quote, Measures.OAS, Measures.Z_SPREAD);
        // The model values the call by the convention on the curve, so its spread is the quoted z-spread's root.
        assertThat(byDefault.getDouble(Measures.OAS)).isCloseTo(0.0123, within(1e-5));
        assertThat(byDefault.getNotes(Measures.OAS)).isEmpty();
        final Analysis byNewton = PricingEngine.of(PricingContext.builder(scenario).setModel(new OasKindModel())
                .setModelSpreadSolverConfig(MODEL_SPREAD).build()).analyze(bond, quote, Measures.OAS);
        assertThat(byNewton.getDouble(Measures.OAS)).isCloseTo(0.0123, within(1e-9));
        assertThat(byNewton.getNotes(Measures.OAS)).isEmpty();
        assertEquals("OAS kind", byNewton.getModelName());
    }

    @Test
    @DisplayName("a caller's valuation whose lives refuse fails AVERAGE_LIFE alone, INVALID_INPUT, and not the call")
    void lazyPartFails() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final ValuationModel refusing = new OasKindModel() {
            @Override
            public ModelValuation prepare(final ValuationRequest request) {
                final ModelValuation curve = super.prepare(request);
                return new ModelValuation() {
                    @Override
                    public double presentValue(final double spread) {
                        return curve.presentValue(spread);
                    }

                    @Override
                    public ModelSensitivity sensitivity(final double spread) {
                        return curve.sensitivity(spread);
                    }

                    @Override
                    public ModelLives lives(final double spread) {
                        throw new IllegalArgumentException("no life at " + spread);
                    }
                };
            }
        };
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario).setModel(refusing).build())
                .analyze(bond, Quote.ofPrice(96.0, TRADE, bond.getMarket()), Measures.PRICE, Measures.OAS,
                        Measures.AVERAGE_LIFE, Measures.OAS_DURATION);
        assertEquals(96.0, analysis.getDouble(Measures.PRICE));
        assertThat(analysis.result(Measures.OAS).isValue()).isTrue();
        assertThat(analysis.result(Measures.OAS_DURATION).isValue()).isTrue();
        final MeasureResult.Failure<?> failure = assertInstanceOf(MeasureResult.Failure.class,
                analysis.result(Measures.AVERAGE_LIFE));
        assertEquals(MeasureErrorKind.INVALID_INPUT, failure.kind());
        assertInstanceOf(IllegalArgumentException.class, failure.cause());
    }

    @Test
    @DisplayName("a caller's model that projects floating coupons itself values an OAS quote without the index")
    void modelWithoutTheCompiledWalk() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.floating();
        // The curve, but not the index the last coupon floats on.
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final ValuationModel own = new OasKindModel() {
            @Override
            public ModelValuation prepare(final ValuationRequest request) {
                return new ModelValuation() {
                    @Override
                    public double presentValue(final double spread) {
                        return 100.0 - 400.0 * spread;
                    }

                    @Override
                    public ModelSensitivity sensitivity(final double spread) {
                        return new ModelSensitivity(presentValue(spread), -400.0, 0.0);
                    }

                    @Override
                    public ModelLives lives(final double spread) {
                        return new ModelLives(4.0, 4.5);
                    }
                };
            }
        };
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario).setModel(own).build())
                .analyze(bond, Quote.ofOAS(0.01, TRADE, bond.getMarket()), Measures.PRESENT_VALUE, Measures.OAS,
                        Measures.AVERAGE_LIFE);
        assertEquals(96.0, analysis.getDouble(Measures.PRESENT_VALUE));
        assertEquals(0.01, analysis.getDouble(Measures.OAS));
        assertEquals(4.0, analysis.getDouble(Measures.AVERAGE_LIFE));
    }

    @Test
    @DisplayName("at a present value of zero, the durations and convexities are NOT_APPLICABLE and DV01 is a value")
    void zeroPresentValue() {
        final BondMarket market = Markets.US_TREASURY_BOND_MARKET;
        // One redemption at a price of zero: worth nothing at any yield.
        final CashflowSchedule nothing = CashflowSchedule.of(List.of(new FullPrincipalPayment(LocalDate.of(2030, 1,
                15), 0.0, 100.0)), 100.0);
        final CashflowInstrument instrument = CashflowInstrument.builder(nothing, market,
                market.getDefaultYieldBasis(), PriceConvention.DIRTY_PRICE).build();
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(
                instrument, Quote.ofYield(0.05, TRADE, market), Measures.PRESENT_VALUE, Measures.MODIFIED_DURATION,
                Measures.MODIFIED_CONVEXITY, Measures.DV01);
        assertEquals(0.0, analysis.getDouble(Measures.PRESENT_VALUE));
        assertEquals(MeasureErrorKind.NOT_APPLICABLE, assertInstanceOf(MeasureResult.Failure.class,
                analysis.result(Measures.MODIFIED_DURATION)).kind());
        assertEquals(MeasureErrorKind.NOT_APPLICABLE, assertInstanceOf(MeasureResult.Failure.class,
                analysis.result(Measures.MODIFIED_CONVEXITY)).kind());
        assertEquals(0.0, Math.abs(analysis.getDouble(Measures.DV01)));
    }

    @Test
    @DisplayName("the yield-to-worst risk measures: at the worst redemption, with its own solver settings (R-17)")
    void toWorstRisk() {
        // A premium callable whose worst redemption is the 2030 call, not maturity.
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = Scenario.empty();
        final PriceQuote quote = Quote.ofPrice(110.0, TRADE, bond.getMarket());
        final SolverConfig worstConfig = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-12, 1e-10, 200, -0.1,
                0.2);
        // A yield config whose bounds do not hold the yield: the yield fails, the yield to worst does not.
        final SolverConfig yieldConfig = new SolverConfig(SolverMethod.NEWTON_BISECTION, 1e-12, 1e-10, 200, 0.15,
                0.2);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario)
                .setYieldToWorstSolverConfig(worstConfig).setYieldSolverConfig(yieldConfig)
                .setOptionConvention(com.soliscode.quant.option.OptionConventions.ALL_NEVER).build());
        final Measure<Double> duration = Measures.modifiedDuration(YieldKind.TO_WORST, null);
        final Measure<Double> convexity = Measures.modifiedConvexity(YieldKind.TO_WORST, null);
        final Measure<Double> dv01 = Measures.dv01(YieldKind.TO_WORST, null);
        final Analysis analysis = engine.analyze(bond, quote, Measures.YIELD, Measures.YIELD_TO_WORST,
                Measures.WORST_DATE, Measures.PRESENT_VALUE, duration, convexity, dv01, Measures.REDEMPTION_DATE);
        assertEquals(MeasureErrorKind.NOT_CONVERGED, assertInstanceOf(MeasureResult.Failure.class,
                analysis.result(Measures.YIELD)).kind());

        final double worst = analysis.getDouble(Measures.YIELD_TO_WORST);
        final LocalDate settle = quote.getSettleDate();
        final var discountTo = bond.getPricingTerms().getDiscountTo();
        assertThat(worst).isCloseTo(CashflowYieldToWorstCalculations.yieldToWorstFromPrice(bond.getCashflows(), 110.0,
                bond.getYieldBasis(), TRADE, settle, bond.getPriceConvention(), bond.getOptions(), scenario,
                worstConfig, discountTo), within(1e-10));
        // calc's worst redemption at that yield: the lowest price over the redemptions, the later on a tie (F-006
        // requirements D-5). It is the call, which the convention's walk (to maturity) is not.
        CashflowYieldToWorstCalculations.Redemption atWorst = null;
        double lowest = Double.POSITIVE_INFINITY;
        for (final CashflowYieldToWorstCalculations.Redemption redemption
                : CashflowYieldToWorstCalculations.redemptionsToWorst(bond.getOptions(), TRADE, settle)) {
            final double price = CashflowYieldCalculations.priceFromYield(bond.getCashflows(), TRADE, settle, worst,
                    bond.getYieldBasis(), redemption.options(), redemption.convention(), bond.getPriceConvention(),
                    scenario, discountTo);
            if (price <= lowest) {
                lowest = price;
                atWorst = redemption;
            }
        }
        final CashflowYieldToWorstCalculations.Redemption selected = Objects.requireNonNull(atWorst);
        assertThat(selected.options()).isNotEmpty();
        assertThat(analysis.get(Measures.WORST_DATE)).isBefore(bond.getMaturityDate());
        // The risk measures against central differences of calc's present value on that redemption's walk
        // (design section 17: 1e-6 relative at h = 1e-6, 1e-5 at h = 1e-4).
        final double[] risk = AnalyzeAgainstBondTest.durationAndConvexity(y -> CashflowYieldCalculations
                .presentValueFromYield(bond.getCashflows(), TRADE, settle, y, bond.getYieldBasis(), selected.options(),
                        selected.convention(), scenario, discountTo), worst);
        final double presentValue = analysis.getDouble(Measures.PRESENT_VALUE);
        assertThat(analysis.getDouble(duration)).isCloseTo(risk[0], within(Math.abs(risk[0]) * 1e-6));
        assertThat(analysis.getDouble(convexity)).isCloseTo(risk[1], within(Math.abs(risk[1]) * 1e-5));
        assertThat(analysis.getDouble(dv01)).isCloseTo(presentValue * risk[0] * 0.0001,
                within(Math.abs(presentValue * risk[0]) * 1e-4 * 1e-6));
    }
}
