/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.instrument.AbstractBond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// `analyze` against the bonds' own methods (F-001 design section 19.9), under a context that sets the market's
/// yield settings for the yield and the yield to worst, as the bonds use them. The engine runs the same compiled
/// walks and solves, so its values are the bonds' (section 17: 1e-12 relative, or the solver's accuracy for a
/// solved variable). The figures are the bonds'; F-006's and F-007's tests check those against independent sources.
@DisplayName("analyze against the bond's methods")
class AnalyzeAgainstBondTest {

    static final String INDEX_KEY = "T-0071 Index";
    static final Symbol<RatePath> INDEX = Symbol.of(INDEX_KEY, RatePath.class);

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final double RELATIVE = 1e-12;
    private static final Set<Measure<?>> MEASURES = Set.of(Measures.PRICE, Measures.PRESENT_VALUE,
            Measures.ACCRUED, Measures.YIELD, Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE,
            Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY, Measures.DV01, Measures.YIELD_TO_WORST,
            Measures.WORST_DATE, Measures.WORST_PRICE, Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE,
            Measures.Z_SPREAD_DURATION, Measures.Z_SPREAD_CONVEXITY);

    static FixedCouponBond treasury() {
        return FixedCouponBond.builder()
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 2, 15))
                .setMaturityDate(LocalDate.of(2055, 2, 15))
                .setAnnualRate(0.045)
                .build();
    }

    static FixedCouponBond callable() {
        return FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.06)
                .addFullCallOption()
                    .setPrice(100.0)
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(LocalDate.of(2030, 3, 1))
                        .done()
                    .done()
                .build();
    }

    static ZeroCouponBond zero() {
        return new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setOfferingYield(0.04)
                .addOption(new EmbeddedFullCallOption(90.0, new AmericanOptionStyle(LocalDate.of(2029, 1, 15),
                        LocalDate.of(2031, 1, 15), 0), false))
                .build();
    }

    /// A 5% bond whose last coupon floats on [#INDEX], as #70's `PreparedInstrumentTest` builds one.
    static final class FloatingLastCouponBond extends FixedCouponBond {

        private final CashflowSchedule floatingCashflows;

        FloatingLastCouponBond(final FixedCouponBond bond) {
            super(bond, bond.getOptionConvention());
            final List<Cashflow> cashflows = new ArrayList<>(bond.getCashflows());
            final FloatingRate rate = new FloatingRate(INDEX_KEY, 1.0, 0.01, InterestRateBases.DEFAULT,
                    Frequency.SEMIANNUAL, Optional.empty(), Optional.empty());
            final LocalDate maturity = bond.getMaturityDate();
            cashflows.add(new FloatingCoupon(rate, new SchedulePeriod(maturity.minusMonths(6), maturity,
                    maturity.minusMonths(6), maturity, PeriodLength.REGULAR)));
            Collections.sort(cashflows);
            this.floatingCashflows = CashflowSchedule.of(cashflows, bond.getCashflows().getOriginalNotional());
        }

        @Override
        public CashflowSchedule getCashflows() {
            return floatingCashflows;
        }
    }

    static FixedCouponBond floating() {
        return new FloatingLastCouponBond(FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 7, 15))
                .setMaturityDate(LocalDate.of(2030, 7, 15))
                .setAnnualRate(0.05)
                .build());
    }

    static Scenario withIndex(final Scenario scenario, final double rate) {
        return scenario.overrideFactor(INDEX, new ConstantRatePath(rate, InterestRateBases.DEFAULT, 0.5));
    }

    static ZeroRateCurve flat(final LocalDate base, final double rate) {
        return new ZeroRateCurve.Builder()
                .setBaseDate(base)
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, rate)
                .addPoint(40.0, rate)
                .build();
    }

    static Scenario scenario(final Market market, final double curveRate) {
        final LocalDate settle = Quote.ofPrice(100.0, TRADE, market).getSettleDate();
        return Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), flat(settle.minusDays(10), curveRate));
    }

    /// The context the bond's methods price under: its market's yield settings for the yield and the yield to worst,
    /// under `DiscountingModel`, whose lives and OAS these tests compare with the z-spread's (#71; since #72 the
    /// default is the lattice model).
    static PricingContext marketContext(final AbstractBond bond, final Scenario scenario) {
        final var config = bond.getMarket().getMarketConvention().getYieldSolverConfig().orElse(null);
        return PricingContext.builder(scenario).setYieldSolverConfig(config).setYieldToWorstSolverConfig(config)
                .setModel(DiscountingModel.INSTANCE).build();
    }

    static Stream<Arguments> bonds() {
        return Stream.of(Arguments.of("US Treasury 30-year bullet", treasury(), 96.5),
                Arguments.of("callable", callable(), 104.0), Arguments.of("callable zero", zero(), 80.0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("from a price, every measure is the bond's")
    void fromPrice(final String name, final AbstractBond bond, final double price) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PriceQuote quote = Quote.ofPrice(price, TRADE, market);
        final Analysis analysis = PricingEngine.of(marketContext(bond, scenario)).analyze(bond, quote, MEASURES);

        final double presentValue = bond.presentValueFromQuote(quote, scenario);
        assertEquals(price, analysis.getDouble(Measures.PRICE));
        assertEquals(presentValue, analysis.getDouble(Measures.PRESENT_VALUE));
        assertEquals(bond.accruedInterest(quote.getSettleDate(), scenario), analysis.getDouble(Measures.ACCRUED));

        final YieldAnalysis yield = bond.yieldAnalysisFromPrice(quote, scenario);
        assertEquals(bond.yieldFromPrice(quote, scenario), analysis.getDouble(Measures.YIELD));
        assertEquals(yield.getPriceToDate(), analysis.get(Measures.REDEMPTION_DATE));
        assertEquals(yield.getRedemptionPrice(), analysis.getDouble(Measures.REDEMPTION_PRICE));
        // R-17's normalization undone by hand: the raw dPV/dy is -PV x duration, d2PV/dy2 is PV x convexity.
        assertThat(-presentValue * analysis.getDouble(Measures.MODIFIED_DURATION))
                .isCloseTo(yield.getDuration(), within(Math.abs(yield.getDuration()) * RELATIVE));
        assertThat(presentValue * analysis.getDouble(Measures.MODIFIED_CONVEXITY))
                .isCloseTo(yield.getConvexity(), within(Math.abs(yield.getConvexity()) * RELATIVE));
        assertThat(analysis.getDouble(Measures.DV01))
                .isCloseTo(-yield.getDuration() * 0.0001, within(Math.abs(yield.getDuration()) * 1e-4 * RELATIVE));

        // The yield to worst within the solver's accuracy, the engine's Newton derivative being the closed form's.
        final YieldAnalysis worst = bond.yieldToWorstAnalysisFromPrice(quote, scenario);
        assertThat(analysis.getDouble(Measures.YIELD_TO_WORST)).isCloseTo(bond.yieldToWorstFromPrice(quote, scenario),
                within(1e-10));
        assertEquals(worst.getPriceToDate(), analysis.get(Measures.WORST_DATE));
        assertThat(analysis.getDouble(Measures.WORST_PRICE)).isCloseTo(worst.getRedemptionPrice(),
                within(Math.abs(worst.getRedemptionPrice()) * RELATIVE));

        final ZSpreadAnalysis spread = bond.zSpreadAnalysisFromPrice(quote, scenario);
        assertEquals(bond.zSpreadFromPrice(quote, scenario), analysis.getDouble(Measures.Z_SPREAD));
        assertEquals(spread.getPriceToDate(), analysis.get(Measures.Z_SPREAD_REDEMPTION_DATE));
        assertThat(-presentValue * analysis.getDouble(Measures.Z_SPREAD_DURATION))
                .isCloseTo(spread.getDuration(), within(Math.abs(spread.getDuration()) * RELATIVE));
        assertThat(presentValue * analysis.getDouble(Measures.Z_SPREAD_CONVEXITY))
                .isCloseTo(spread.getConvexity(), within(Math.abs(spread.getConvexity()) * RELATIVE));
        assertThat(analysis.getCurve()).containsSame(scenario.requireFactor(market.getDiscountCurveSymbol()));
        assertThat(analysis.getVolatility()).isEmpty();
        assertEquals("Discounting", analysis.getModelName());
        assertEquals(quote.getTradeDate(), analysis.getTradeDate());
        assertEquals(quote.getSettleDate(), analysis.getSettleDate());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("from a yield and from a z-spread, the price and present value are the bond's and the quote's "
            + "variable is taken from it")
    void fromYieldAndZSpread(final String name, final AbstractBond bond, final double price) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));

        final Quote yieldQuote = Quote.ofYield(0.051, TRADE, market);
        final Analysis fromYield = engine.analyze(bond, yieldQuote, Measures.PRICE, Measures.PRESENT_VALUE,
                Measures.YIELD);
        assertThat(fromYield.getDouble(Measures.PRICE)).isCloseTo(bond.priceFromQuote(yieldQuote, scenario),
                within(price * RELATIVE));
        assertEquals(bond.presentValueFromQuote(yieldQuote, scenario), fromYield.getDouble(Measures.PRESENT_VALUE));
        assertEquals(0.051, fromYield.getDouble(Measures.YIELD));

        final Quote zSpreadQuote = Quote.ofZSpread(0.0123, TRADE, market);
        final Analysis fromSpread = engine.analyze(bond, zSpreadQuote, Measures.PRESENT_VALUE, Measures.Z_SPREAD);
        assertEquals(bond.presentValueFromQuote(zSpreadQuote, scenario),
                fromSpread.getDouble(Measures.PRESENT_VALUE));
        assertEquals(0.0123, fromSpread.getDouble(Measures.Z_SPREAD));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bonds")
    @DisplayName("YIELD and Z_SPREAD from a price, and the price from a yield and a z-spread, are the primitive "
            + "path's, bit for bit (R-37)")
    void againstThePrimitivePath(final String name, final AbstractBond bond, final double price) {
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));
        final PriceQuote quote = Quote.ofPrice(price, TRADE, market);
        final PreparedInstrument prepared = engine.prepare(bond, TRADE, quote.getSettleDate());
        final Analysis analysis = engine.analyze(bond, quote, Measures.YIELD, Measures.Z_SPREAD);
        assertEquals(prepared.yieldFromPrice(price), analysis.getDouble(Measures.YIELD));
        assertEquals(prepared.zSpreadFromPrice(price), analysis.getDouble(Measures.Z_SPREAD));
        // The other two of R-37's comparisons: the price from a yield and from a z-spread. Settled mid-period, a
        // coupon bond's accrued interest is not zero; a zero accrues none.
        if (!(bond instanceof ZeroCouponBond)) {
            assertThat(bond.accruedInterest(quote.getSettleDate(), scenario)).isNotZero();
        }
        for (final double yield : new double[] {0.03, 0.055}) {
            assertEquals(prepared.priceFromYield(yield), engine.analyze(bond, Quote.ofYield(yield, TRADE, market),
                    Measures.PRICE).getDouble(Measures.PRICE));
        }
        for (final double spread : new double[] {-0.002, 0.0123}) {
            assertEquals(prepared.priceFromZSpread(spread), engine.analyze(bond,
                    Quote.ofZSpread(spread, TRADE, market), Measures.PRICE).getDouble(Measures.PRICE));
        }
    }

    @Test
    @DisplayName("a bond whose last coupon floats: its measures read the index from the scenario, and a missing index "
            + "is MISSING_DATA")
    void floatingCoupon() {
        final FixedCouponBond bond = floating();
        final Market market = bond.getMarket();
        final Scenario scenario = withIndex(scenario(market, 0.04), 0.03);
        final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario).build());
        final Analysis analysis = engine.analyze(bond, quote, Measures.PRICE, Measures.PRESENT_VALUE,
                Measures.ACCRUED, Measures.YIELD, Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE);
        assertEquals(bond.presentValueFromQuote(quote, scenario), analysis.getDouble(Measures.PRESENT_VALUE));
        assertEquals(bond.accruedInterest(quote.getSettleDate(), scenario), analysis.getDouble(Measures.ACCRUED));
        // FixedCouponBond's yield methods read the schedule it was built with, not getCashflows(), so the yield is
        // calc's on the whole schedule, as the terms give it; the z-spread methods read getCashflows().
        assertEquals(CashflowYieldCalculations.yieldFromPrice(bond.getCashflows(), TRADE, quote.getSettleDate(),
                101.0, bond.getYieldBasis(), bond.getOptions(), bond.getOptionConvention(), bond.getPriceConvention(),
                scenario, bond.getPricingTerms().getDiscountTo()), analysis.getDouble(Measures.YIELD));
        assertEquals(bond.zSpreadFromPrice(quote, scenario), analysis.getDouble(Measures.Z_SPREAD));
        assertEquals(bond.zSpreadAnalysisFromPrice(quote, scenario).getPriceToDate(),
                analysis.get(Measures.Z_SPREAD_REDEMPTION_DATE));

        final Analysis missing = PricingEngine.of(PricingContext.builder(scenario(market, 0.04)).build())
                .analyze(bond, quote, Measures.PRICE, Measures.YIELD, Measures.Z_SPREAD);
        assertEquals(101.0, missing.getDouble(Measures.PRICE));
        for (final Measure<Double> measure : List.of(Measures.YIELD, Measures.Z_SPREAD)) {
            assertEquals(MeasureErrorKind.MISSING_DATA, ((MeasureResult.Failure<?>) missing.result(measure))
                    .kind());
        }
    }

    @Test
    @DisplayName("a benchmark spread quote is priced and yields as the bond's; a yield quote on a basis of its own is "
            + "priced on it, gives that yield on it and solves the terms'")
    void spreadAndBasisQuotes() {
        final FixedCouponBond bond = treasury();
        final Market market = bond.getMarket();
        final Scenario scenario = withIndex(scenario(market, 0.04), 0.035);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));
        final SpreadQuote spread = Quote.ofSpread(0.012, INDEX, TRADE, market);
        final Analysis fromSpread = engine.analyze(bond, spread, Measures.PRICE, Measures.YIELD);
        assertThat(fromSpread.getDouble(Measures.PRICE)).isCloseTo(bond.priceFromQuote(spread, scenario),
                within(100 * RELATIVE));
        assertEquals(bond.yieldFromQuote(spread, scenario), fromSpread.getDouble(Measures.YIELD));

        final InterestRateBasis annual = InterestRateBases.DEFAULT;
        final YieldQuote onAnnual = new YieldQuote(0.05, TRADE, spread.getSettleDate(), market, annual);
        final Analysis fromYield = engine.analyze(bond, onAnnual, Measures.PRICE, Measures.yield(annual),
                Measures.YIELD);
        assertThat(fromYield.getDouble(Measures.PRICE)).isCloseTo(bond.priceFromQuote(onAnnual, scenario),
                within(100 * RELATIVE));
        assertEquals(0.05, fromYield.getDouble(Measures.yield(annual)));
        // On the terms' own basis the yield is solved, and differs from the quoted annual one.
        assertThat(fromYield.getDouble(Measures.YIELD)).isNotEqualTo(0.05);
        assertEquals(bond.yieldFromPrice(Quote.ofPriceLike(onAnnual, fromYield.getDouble(Measures.PRICE)),
                scenario), fromYield.getDouble(Measures.YIELD));
    }

    @Test
    @DisplayName("a bullet's OAS under DiscountingModel is its z-spread, bit for bit, from every quote (R-16, D-8)")
    void oasIsTheZSpread() {
        final FixedCouponBond bond = treasury();
        final Market market = bond.getMarket();
        final Scenario scenario = scenario(market, 0.04);
        final PricingEngine engine = PricingEngine.of(marketContext(bond, scenario));
        for (final Quote quote : new Quote[] {Quote.ofPrice(96.5, TRADE, market), Quote.ofYield(0.05, TRADE, market),
                Quote.ofZSpread(0.0123, TRADE, market), Quote.ofOAS(0.0123, TRADE, market)}) {
            final Analysis analysis = engine.analyze(bond, quote, Measures.Z_SPREAD, Measures.OAS,
                    Measures.Z_SPREAD_DURATION, Measures.OAS_DURATION, Measures.Z_SPREAD_CONVEXITY,
                    Measures.OAS_CONVEXITY);
            assertEquals(analysis.getDouble(Measures.Z_SPREAD), analysis.getDouble(Measures.OAS), quote.toString());
            assertEquals(analysis.getDouble(Measures.Z_SPREAD_DURATION), analysis.getDouble(Measures.OAS_DURATION));
            assertEquals(analysis.getDouble(Measures.Z_SPREAD_CONVEXITY),
                    analysis.getDouble(Measures.OAS_CONVEXITY));
        }
        final Analysis fromZSpread = engine.analyze(bond, Quote.ofZSpread(0.0123, TRADE, market), Measures.OAS);
        assertEquals(0.0123, fromZSpread.getDouble(Measures.OAS));
        final Analysis fromOas = engine.analyze(bond, Quote.ofOAS(0.0123, TRADE, market), Measures.Z_SPREAD);
        assertEquals(0.0123, fromOas.getDouble(Measures.Z_SPREAD));
    }

    @Test
    @DisplayName("the lives are the z-spread analysis's, for a bullet and for a callable under DiscountingModel")
    void lives() {
        for (final AbstractBond bond : new AbstractBond[] {treasury(), callable()}) {
            final Market market = bond.getMarket();
            final Scenario scenario = scenario(market, 0.04);
            final PriceQuote quote = Quote.ofPrice(101.0, TRADE, market);
            final Analysis analysis = PricingEngine.of(marketContext(bond, scenario)).analyze(bond, quote,
                    Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE);
            final ZSpreadAnalysis spread = bond.zSpreadAnalysisFromPrice(quote, scenario);
            assertEquals(spread.getAverageLife(), analysis.getDouble(Measures.AVERAGE_LIFE));
            assertEquals(Math.max(0.0, spread.getZeroCurve().getDayCount().yearFraction(quote.getSettleDate(),
                    spread.getPriceToDate())), analysis.getDouble(Measures.MAXIMUM_LIFE));
        }
    }

    @Test
    @DisplayName("a premium callable priced to maturity whose worst redemption is a call at 102: WORST_PRICE is 102 "
            + "and REDEMPTION_PRICE 100")
    void worstPriceOfAPremiumCall() {
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.08)
                .addFullCallOption()
                    .setPrice(102.0)
                    .setEuropeanOptionStyle()
                        .setExpirationDate(LocalDate.of(2028, 3, 1))
                        .done()
                    .done()
                .build();
        final Scenario scenario = scenario(bond.getMarket(), 0.04);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(scenario)
                .setOptionConvention(com.soliscode.quant.option.OptionConventions.ALL_NEVER).build())
                .analyze(bond, Quote.ofPrice(115.0, TRADE, bond.getMarket()), Measures.WORST_PRICE,
                        Measures.REDEMPTION_PRICE, Measures.WORST_DATE, Measures.REDEMPTION_DATE);
        assertThat(analysis.getDouble(Measures.WORST_PRICE)).isCloseTo(102.0, within(1e-12));
        assertThat(analysis.getDouble(Measures.REDEMPTION_PRICE)).isCloseTo(100.0, within(1e-12));
        assertEquals(LocalDate.of(2028, 3, 1), analysis.get(Measures.WORST_DATE));
        assertEquals(LocalDate.of(2035, 3, 1), analysis.get(Measures.REDEMPTION_DATE));
    }
}
