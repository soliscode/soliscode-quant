/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Determinism, the cache and threads (F-001 requirements R-32, R-40, R-41; design sections 18 and 19.9): the same
/// analysis with no cache, a cold and a warm cache, its measures in shuffled orders and on 8 threads at once, each
/// compared bit for bit; and the cache's own contract.
@DisplayName("Determinism, the cache and threads")
class DeterminismAndCacheTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final List<Measure<?>> MEASURES = List.of(Measures.PRICE, Measures.PRESENT_VALUE,
            Measures.ACCRUED, Measures.YIELD, Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE,
            Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY, Measures.DV01, Measures.YIELD_TO_WORST,
            Measures.WORST_DATE, Measures.WORST_PRICE, Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE,
            Measures.Z_SPREAD_DURATION, Measures.Z_SPREAD_CONVEXITY, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE,
            Measures.OAS, Measures.OAS_DURATION, Measures.OAS_CONVEXITY, Measures.EFFECTIVE_DURATION,
            Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01, Measures.VEGA);

    /// The two models the determinism tests run under (design section 20.7): the curve, and every bond on the
    /// lattice.
    static List<ValuationModel> models() {
        return List.of(DiscountingModel.INSTANCE, LatticeModel.bdt(LatticeModel.Scope.ALL));
    }

    /// The curve at a rate and a volatility of 10%, under the market's symbols.
    private static Scenario withVolatility(final Market market, final double curveRate) {
        return AnalyzeAgainstBondTest.scenario(market, curveRate).overrideFactor(market.getVolatilitySymbol(),
                new ConstantFactorPath<>(0.1));
    }

    private static Analysis analyze(final FixedCouponBond bond, final Scenario scenario, final PricingCache cache,
            final OptionConvention convention, final LocalDate trade, final List<Measure<?>> measures) {
        return analyze(DiscountingModel.INSTANCE, bond, scenario, cache, convention, trade, measures);
    }

    private static Analysis analyze(final ValuationModel model, final FixedCouponBond bond, final Scenario scenario,
            final PricingCache cache, final OptionConvention convention, final LocalDate trade,
            final List<Measure<?>> measures) {
        return analyze(model, bond, scenario, cache, convention, Quote.ofPrice(101.0, trade, bond.getMarket()),
                measures);
    }

    private static Analysis analyze(final FixedCouponBond bond, final Scenario scenario, final PricingCache cache,
            final OptionConvention convention, final Quote quote, final List<Measure<?>> measures) {
        return analyze(DiscountingModel.INSTANCE, bond, scenario, cache, convention, quote, measures);
    }

    private static Analysis analyze(final ValuationModel model, final FixedCouponBond bond, final Scenario scenario,
            final PricingCache cache, final OptionConvention convention, final Quote quote,
            final List<Measure<?>> measures) {
        final PricingContext context = PricingContext.builder(scenario).setCache(cache).setModel(model)
                .setOptionConvention(convention).build();
        return PricingEngine.of(context).analyze(bond, quote, new LinkedHashSet<>(measures));
    }

    /// Every result of two analyses, bit for bit: values by `Double.compare`, failures by kind and message.
    private static void assertSameResults(final Analysis expected, final Analysis actual) {
        for (final Measure<?> measure : MEASURES) {
            final MeasureResult<?> one = expected.result(measure);
            final MeasureResult<?> other = actual.result(measure);
            if (one instanceof MeasureResult.Value<?> value && value.value() instanceof Double number) {
                assertEquals(0, Double.compare(number, (Double) ((MeasureResult.Value<?>) other).value()),
                        measure.getName());
            } else if (one instanceof MeasureResult.Value<?> value) {
                assertEquals(value.value(), ((MeasureResult.Value<?>) other).value(), measure.getName());
            } else {
                final MeasureResult.Failure<?> failure = (MeasureResult.Failure<?>) one;
                final MeasureResult.Failure<?> otherFailure = (MeasureResult.Failure<?>) other;
                assertEquals(failure.kind(), otherFailure.kind(), measure.getName());
                assertEquals(failure.message(), otherFailure.message(), measure.getName());
            }
            assertEquals(expected.getNotes(measure), actual.getNotes(measure));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    @DisplayName("with no cache, a cold cache and a warm one, the results are the same, bit for bit")
    void cacheStates(final ValuationModel model) {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = withVolatility(bond.getMarket(), 0.04);
        final OptionConvention convention = OptionConventions.ALL_OPTIMAL;
        final Analysis none = analyze(model, bond, scenario, PricingCache.none(), convention, TRADE, MEASURES);
        final PricingCache cache = PricingCache.bounded(64);
        final Analysis cold = analyze(model, bond, scenario, cache, convention, TRADE, MEASURES);
        assertThat(cache.size()).isPositive();
        final Analysis warm = analyze(model, bond, scenario, cache, convention, TRADE, MEASURES);
        assertSameResults(none, cold);
        assertSameResults(none, warm);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    @DisplayName("a warm cache keeps the option convention and the trade date apart, across a call's notice")
    void keysTellTheInputsApart(final ValuationModel model) {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = withVolatility(bond.getMarket(), 0.04);
        final PricingCache cache = PricingCache.bounded(64);
        // The call's first exercise is 2030-03-01; the two trade dates lie either side of it.
        for (final LocalDate trade : List.of(LocalDate.of(2030, 2, 1), LocalDate.of(2030, 4, 1))) {
            for (final OptionConvention convention : List.of(OptionConventions.ALL_OPTIMAL,
                    OptionConventions.ALL_NEVER)) {
                analyze(model, bond, scenario, cache, convention, trade, MEASURES);
            }
        }
        for (final LocalDate trade : List.of(LocalDate.of(2030, 2, 1), LocalDate.of(2030, 4, 1))) {
            for (final OptionConvention convention : List.of(OptionConventions.ALL_OPTIMAL,
                    OptionConventions.ALL_NEVER)) {
                assertSameResults(analyze(model, bond, scenario, PricingCache.none(), convention, trade, MEASURES),
                        analyze(model, bond, scenario, cache, convention, trade, MEASURES));
            }
        }
        // The two conventions do give different yields, so a key missing the convention would fail above.
        assertThat(analyze(model, bond, scenario, PricingCache.none(), OptionConventions.ALL_OPTIMAL, TRADE, MEASURES)
                .getDouble(Measures.YIELD)).isNotEqualTo(analyze(model, bond, scenario, PricingCache.none(),
                        OptionConventions.ALL_NEVER, TRADE, MEASURES).getDouble(Measures.YIELD));
    }

    @Test
    @DisplayName("a warm cache keeps two trade dates apart that settle on one date, either side of a call's notice")
    void tradeDateKey() {
        // A European call on 2030-03-01 with 30 days' notice: noticed by 2030-01-30.
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 3, 1))
                .setMaturityDate(LocalDate.of(2035, 3, 1))
                .setAnnualRate(0.06)
                .addOption(new com.soliscode.quant.option.EmbeddedFullCallOption(100.0,
                        new com.soliscode.quant.option.EuropeanOptionStyle(LocalDate.of(2030, 3, 1), 30), false))
                .build();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final LocalDate settle = LocalDate.of(2030, 2, 20);
        final List<Quote> quotes = List.of(
                new com.soliscode.quant.market.quote.PriceQuote(100.0, LocalDate.of(2030, 1, 15), settle,
                        bond.getMarket()),
                new com.soliscode.quant.market.quote.PriceQuote(100.0, LocalDate.of(2030, 2, 15), settle,
                        bond.getMarket()));
        // Every option remaining is exercised, so the redemption is the call's where the call remains.
        final OptionConvention convention = OptionConventions.ALL_ALWAYS;
        final Analysis before = analyze(bond, scenario, PricingCache.none(), convention, quotes.get(0), MEASURES);
        final Analysis after = analyze(bond, scenario, PricingCache.none(), convention, quotes.get(1), MEASURES);
        // The two trade dates redeem differently, so a key without the trade date would mix them.
        assertThat(before.get(Measures.REDEMPTION_DATE)).isNotEqualTo(after.get(Measures.REDEMPTION_DATE));
        final PricingCache cache = PricingCache.bounded(64);
        analyze(bond, scenario, cache, convention, quotes.get(0), MEASURES);
        assertSameResults(after, analyze(bond, scenario, cache, convention, quotes.get(1), MEASURES));
        assertSameResults(before, analyze(bond, scenario, cache, convention, quotes.get(0), MEASURES));
    }

    @Test
    @DisplayName("a warm cache keeps two scenarios apart for a floating coupon, whose cash flows read them")
    void scenarioKey() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.floating();
        final Scenario base = AnalyzeAgainstBondTest.scenario(bond.getMarket(), 0.04);
        final Scenario low = AnalyzeAgainstBondTest.withIndex(base, 0.02);
        final Scenario high = AnalyzeAgainstBondTest.withIndex(base, 0.06);
        final List<Measure<?>> measures = List.of(Measures.YIELD, Measures.Z_SPREAD, Measures.PRESENT_VALUE);
        final PricingCache cache = PricingCache.bounded(64);
        final Analysis lowCold = analyze(bond, low, cache, OptionConventions.ALL_NEVER, TRADE, measures);
        final Analysis highWarm = analyze(bond, high, cache, OptionConventions.ALL_NEVER, TRADE, measures);
        final Analysis highNone = analyze(bond, high, PricingCache.none(), OptionConventions.ALL_NEVER, TRADE,
                measures);
        assertThat(lowCold.getDouble(Measures.YIELD)).isNotEqualTo(highNone.getDouble(Measures.YIELD));
        for (final Measure<?> measure : measures) {
            assertEquals(highNone.get(measure), highWarm.get(measure), measure.getName());
        }
    }

    @Test
    @DisplayName("a warm cache keeps a caller's basis apart from an equal one whose day count it overrides")
    void basisClassKey() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final com.soliscode.quant.rate.Compounding periodic = new com.soliscode.quant.rate.PeriodicCompounding();
        final com.soliscode.quant.rate.InterestRateBasis plain = new com.soliscode.quant.rate.InterestRateBasis(
                com.soliscode.quant.time.daycount.DayCounts.THIRTY_360_ISDA, periodic,
                com.soliscode.quant.time.Frequency.SEMIANNUAL);
        // Equal to the plain basis by equals(), but its times are on Actual/365 Fixed.
        final com.soliscode.quant.rate.InterestRateBasis overriding = new com.soliscode.quant.rate.InterestRateBasis(
                com.soliscode.quant.time.daycount.DayCounts.THIRTY_360_ISDA, periodic,
                com.soliscode.quant.time.Frequency.SEMIANNUAL) {
            @Override
            public com.soliscode.quant.time.daycount.DayCount getDayCount() {
                return com.soliscode.quant.time.daycount.DayCounts.ACTUAL_365_FIXED;
            }
        };
        assertEquals(plain, overriding);
        final Quote quote = Quote.ofPrice(97.0, TRADE, bond.getMarket());
        final PricingCache cache = PricingCache.bounded(16);
        final PricingEngine warm = PricingEngine.of(PricingContext.builder(Scenario.empty()).setCache(cache).build());
        final PricingEngine none = PricingEngine.of(PricingContext.builder(Scenario.empty()).build());
        warm.analyze(bond, quote, Measures.yield(plain));
        final double fromWarm = warm.analyze(bond, quote, Measures.yield(overriding))
                .getDouble(Measures.yield(overriding));
        final double fromNone = none.analyze(bond, quote, Measures.yield(overriding))
                .getDouble(Measures.yield(overriding));
        assertEquals(0, Double.compare(fromNone, fromWarm));
        assertThat(fromNone).isNotEqualTo(none.analyze(bond, quote, Measures.yield(plain))
                .getDouble(Measures.yield(plain)));
        // The final-period basis, which the walk also reads, is keyed by its class too.
        final com.soliscode.quant.time.daycount.DayCount thirty = com.soliscode.quant.time.daycount.DayCounts
                .THIRTY_360_ISDA;
        final com.soliscode.quant.time.Frequency semiannual = com.soliscode.quant.time.Frequency.SEMIANNUAL;
        final com.soliscode.quant.rate.InterestRateBasis withPlainFinal = new com.soliscode.quant.rate
                .InterestRateBasis(thirty, periodic, semiannual, plain);
        final com.soliscode.quant.rate.InterestRateBasis withOverridingFinal = new com.soliscode.quant.rate
                .InterestRateBasis(thirty, periodic, semiannual, overriding);
        assertEquals(withPlainFinal, withOverridingFinal);
        assertThat(BasisKey.of(withPlainFinal)).isNotEqualTo(BasisKey.of(withOverridingFinal));
        // The library's bases by value; a caller's subclass by identity, two equal instances of it apart.
        assertEquals(BasisKey.of(plain), BasisKey.of(new com.soliscode.quant.rate.InterestRateBasis(thirty, periodic,
                semiannual)));
        assertEquals(BasisKey.of(overriding), BasisKey.of(overriding));
        final com.soliscode.quant.rate.InterestRateBasis another = new com.soliscode.quant.rate.InterestRateBasis(
                thirty, periodic, semiannual) {
            @Override
            public com.soliscode.quant.time.daycount.DayCount getDayCount() {
                return com.soliscode.quant.time.daycount.DayCounts.ACTUAL_365_FIXED;
            }
        };
        assertThat(BasisKey.of(another)).isNotEqualTo(BasisKey.of(overriding));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    @DisplayName("the order the measures are asked in changes no value")
    void shuffledOrders(final ValuationModel model) {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = withVolatility(bond.getMarket(), 0.04);
        final Analysis expected = analyze(model, bond, scenario, PricingCache.none(), OptionConventions.ALL_OPTIMAL,
                TRADE, MEASURES);
        final Random random = new Random(71);
        for (int i = 0; i < 5; i++) {
            final List<Measure<?>> shuffled = new ArrayList<>(MEASURES);
            Collections.shuffle(shuffled, random);
            final Analysis actual = analyze(model, bond, scenario, PricingCache.none(), OptionConventions.ALL_OPTIMAL,
                    TRADE, shuffled);
            assertSameResults(expected, actual);
            assertEquals(shuffled, List.copyOf(actual.getMeasures()));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("models")
    @DisplayName("on 8 threads at once, sharing an engine and its cache, the results are those of one thread")
    void threads(final ValuationModel model) throws Exception {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.callable();
        final Scenario scenario = withVolatility(bond.getMarket(), 0.04);
        final Analysis expected = analyze(model, bond, scenario, PricingCache.none(), OptionConventions.ALL_OPTIMAL,
                TRADE, MEASURES);
        // One entry, so the threads evict each other's under contention.
        final PricingCache cache = PricingCache.bounded(1);
        final ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            final List<Callable<Analysis>> tasks = new ArrayList<>();
            for (int i = 0; i < 64; i++) {
                tasks.add(() -> analyze(model, bond, scenario, cache, OptionConventions.ALL_OPTIMAL, TRADE, MEASURES));
            }
            for (final Future<Analysis> future : pool.invokeAll(tasks)) {
                assertSameResults(expected, future.get());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("the cache: none() holds nothing, bounded(n) evicts the oldest, computes once, and keeps no failure")
    void cacheContract() {
        final PricingCache none = PricingCache.none();
        final AtomicInteger computed = new AtomicInteger();
        assertEquals("a", none.get("k", String.class, () -> {
            computed.incrementAndGet();
            return "a";
        }));
        none.get("k", String.class, () -> {
            computed.incrementAndGet();
            return "a";
        });
        assertEquals(2, computed.get());
        assertEquals(0, none.size());
        assertEquals(0, none.getMaxEntries());

        final PricingCache cache = PricingCache.bounded(2);
        assertEquals(2, cache.getMaxEntries());
        final String first = cache.get("one", String.class, () -> new String("1"));
        assertSame(first, cache.get("one", String.class, () -> "other"));
        cache.get("two", String.class, () -> "2");
        cache.get("three", String.class, () -> "3");
        assertEquals(2, cache.size());
        // "one" was the oldest, so it was evicted and is computed again.
        assertEquals("again", cache.get("one", String.class, () -> "again"));

        assertThrows(IllegalStateException.class, () -> cache.get("fails", String.class, () -> {
            throw new IllegalStateException("no");
        }));
        assertEquals("ok", cache.get("fails", String.class, () -> "ok"));
        cache.clear();
        assertEquals(0, cache.size());
        assertThrows(ClassCastException.class, () -> {
            cache.get("x", String.class, () -> "s");
            cache.get("x", Integer.class, () -> 1);
        });
        assertThatIllegalArgumentException().isThrownBy(() -> PricingCache.bounded(0)).withMessageContaining(
                "maxEntries");
        final Market market = AnalyzeAgainstBondTest.treasury().getMarket();
        assertThat(market.getCurrency().getCurrencyCode()).isEqualTo("USD");
    }

    @Test
    @DisplayName("clear() racing publication on 8 threads leaves the cache within its bound and its order in step")
    void clearUnderContention() throws Exception {
        final PricingCache cache = PricingCache.bounded(1);
        final ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            final List<Callable<Integer>> tasks = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                final int thread = t;
                tasks.add(() -> {
                    for (int i = 0; i < 2_000; i++) {
                        if (thread == 0 && i % 7 == 0) {
                            cache.clear();
                        } else {
                            cache.get(thread * 10_000 + i, Integer.class, () -> 1);
                        }
                    }
                    return thread;
                });
            }
            for (final Future<Integer> future : pool.invokeAll(tasks)) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(cache.size()).isLessThanOrEqualTo(1);
        // With the order in step, a new key evicts the one entry, never itself.
        cache.get("last", String.class, () -> "x");
        assertEquals("x", cache.get("last", String.class, () -> "recomputed"));
        assertEquals(1, cache.size());
    }

    @Test
    @DisplayName("the measures asked for keep their order in the analysis, and a set is not changed by it")
    void measuresAreCopied() {
        final FixedCouponBond bond = AnalyzeAgainstBondTest.treasury();
        final Set<Measure<?>> asked = new LinkedHashSet<>(List.of(Measures.YIELD, Measures.PRICE));
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .analyze(bond, Quote.ofPrice(99.0, TRADE, bond.getMarket()), asked);
        asked.add(Measures.ACCRUED);
        assertEquals(List.of(Measures.YIELD, Measures.PRICE), List.copyOf(analysis.getMeasures()));
    }
}
