/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedMandatoryTender;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.option.OptionStyle;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.LatticeModel;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// A bond of negative notional is the bond of positive notional paid the other way: its amounts, prices and values
/// have the sign, and its options are exercised, and its yields, spreads and lives are, as the other's are. So each
/// figure is compared with the positive bond's, whose own are tested against published ones elsewhere. An option's
/// price is a size on both (F-002 design section 2).
@DisplayName("A bond of negative notional mirrors the bond of positive notional, its options included")
class NegativeNotionalTest {

    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET;
    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2032, 1, 15);
    private static final LocalDate TRADE = LocalDate.of(2026, 3, 16);
    private static final OptionStyle EXERCISE = new EuropeanOptionStyle(LocalDate.of(2028, 1, 15), 0);

    private static final OptionConvention PROPORTIONAL = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL).build();

    /// What has the notional's sign, and what has not.
    private static final List<Measure<Double>> SIGNED = List.of(Measures.PRICE, Measures.PRESENT_VALUE,
            Measures.ACCRUED, Measures.REDEMPTION_PRICE, Measures.WORST_PRICE, Measures.PRICE_TO_WORST);
    private static final List<Measure<Double>> UNSIGNED = List.of(Measures.YIELD, Measures.YIELD_TO_WORST,
            Measures.Z_SPREAD, Measures.OAS, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE);

    private static final double TOLERANCE = 1e-9;

    private static Bond bond(final double notional, final List<EmbeddedOption> options) {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setCouponRate(0.05)
                .setOriginalNotional(notional).setOptions(options).build();
    }

    private static List<Arguments> cases() {
        final List<Arguments> cases = new ArrayList<>();
        for (final EmbeddedOption option : List.of(new EmbeddedFullCallOption(101.0, EXERCISE, false),
                new EmbeddedPutOption(99.0, EXERCISE, false),
                new EmbeddedPartialCallOption(101.0, 40.0, EXERCISE, false),
                new EmbeddedMandatoryTender(LocalDate.of(2028, 1, 15), 100.0))) {
            for (final OptionConvention convention : List.of(OptionConventions.ALL_OPTIMAL, PROPORTIONAL,
                    OptionConventions.ALL_NEVER)) {
                for (final double rate : new double[] {0.02, 0.08}) {
                    cases.add(Arguments.of(option, convention, rate));
                }
            }
        }
        return cases;
    }

    private static Analysis analysis(final Bond bond, final OptionConvention convention, final Quote quote,
            final double rate, final LatticeModel model) {
        final ZeroRateCurve curve = new ZeroRateCurve.Builder().setBaseDate(quote.getSettleDate())
                .setBasis(InterestRateBases.DEFAULT).addPoint(0.25, rate).addPoint(30.0, rate).build();
        final Scenario scenario = Scenario.empty().overrideFactor(MARKET.getDiscountCurveSymbol(), curve)
                .overrideFactor(MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(0.1));
        final List<Measure<Double>> all = new ArrayList<>(SIGNED);
        all.addAll(UNSIGNED);
        return PricingEngine.of(PricingContext.builder(scenario).setModel(model).setOptionConvention(convention)
                .build()).analyze(bond, quote, all.toArray(Measure<?>[]::new));
    }

    private static void assertMirrors(final Analysis negative, final Analysis positive) {
        for (final Measure<Double> measure : SIGNED) {
            assertThat(negative.getDouble(measure)).as(measure.toString())
                    .isCloseTo(-positive.getDouble(measure), within(TOLERANCE));
        }
        for (final Measure<Double> measure : UNSIGNED) {
            assertThat(negative.getDouble(measure)).as(measure.toString())
                    .isCloseTo(positive.getDouble(measure), within(TOLERANCE));
        }
    }

    @ParameterizedTest(name = "{0}, {1}, at {2}")
    @MethodSource("cases")
    @DisplayName("from a yield and from an OAS on the rate lattice")
    void mirrors(final EmbeddedOption option, final OptionConvention convention, final double rate) {
        final Bond positive = bond(100.0, List.of(option));
        final Bond negative = bond(-100.0, List.of(option));
        for (final LatticeModel model : List.of(LatticeModel.bdt(), LatticeModel.bdt(LatticeModel.Scope.ALL))) {
            for (final Quote quote : List.of(Quote.ofYield(rate, TRADE, MARKET),
                    Quote.ofOAS(0.001, TRADE, MARKET))) {
                assertMirrors(analysis(negative, convention, quote, rate, model),
                        analysis(positive, convention, quote, rate, model));
            }
        }
    }

    /// At 4% the 5% bond is worth 100 paid on 15 January 2028 and the coupons to then, less than to maturity.
    @Test
    @DisplayName("a mandatory tender redeems it, for the size of its price with the notional's sign")
    void mandatoryTender() {
        final EmbeddedMandatoryTender tender = new EmbeddedMandatoryTender(LocalDate.of(2028, 1, 15), 100.0);
        final double tendered = bond(-100.0, List.of(tender)).priceFromYield(0.04, TRADE);

        assertThat(tendered).isEqualTo(-bond(100.0, List.of(tender)).priceFromYield(0.04, TRADE));
        assertThat(tendered).isGreaterThan(bond(-100.0, List.of()).priceFromYield(0.04, TRADE) + 1.0);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(doubles = {-101.0, Double.NaN})
    @DisplayName("an option's price or partial amount that is not a size is refused, naming it")
    void refusedSizes(final double size) {
        final LocalDate date = LocalDate.of(2028, 1, 15);
        final Bond.Builder builder = Bond.builder();
        for (final ThrowingCallable price : List.<ThrowingCallable>of(
                () -> new EmbeddedFullCallOption(size, EXERCISE, false),
                () -> new EmbeddedPutOption(size, EXERCISE, false),
                () -> new EmbeddedPartialCallOption(size, 40.0, EXERCISE, false),
                () -> new EmbeddedMandatoryTender(date, size), () -> new EmbeddedPrerefunding(date, size),
                () -> builder.addPutOption().setPrice(size), () -> builder.addFullCallOption().setPrice(size))) {
            assertThatIllegalArgumentException().isThrownBy(price).withMessageStartingWith("price");
        }
        for (final ThrowingCallable amount : List.<ThrowingCallable>of(
                () -> new EmbeddedPartialCallOption(101.0, size, EXERCISE, false),
                () -> builder.addPartialCallOption().setNotionalAmount(size))) {
            assertThatIllegalArgumentException().isThrownBy(amount).withMessageStartingWith("notionalAmount");
        }
    }

    @ParameterizedTest(name = "notional {0}")
    @ValueSource(doubles = {1e-200, -1e-200})
    @DisplayName("the smallest notional redeems for itself, whatever its sign")
    void smallestNotional(final double notional) {
        assertThat(bond(notional, List.of()).analyzeFromYield(TRADE, 0.04, Set.of(Measures.REDEMPTION_PRICE))
                .getDouble(Measures.REDEMPTION_PRICE)).isEqualTo(notional);
    }

    @Test
    @DisplayName("an option built on it has the notional's size as its default price and amount")
    void defaultPrice() {
        final Bond bond = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setCouponRate(0.05)
                .setOriginalNotional(-100.0)
                .addFullCallOption().setExerciseStyle(EXERCISE).done()
                .addPutOption().setExerciseStyle(EXERCISE).done()
                .addPartialCallOption().setExerciseStyle(EXERCISE).done().build();

        assertThat(bond.getOptions()).containsExactly(new EmbeddedFullCallOption(100.0, EXERCISE, false),
                new EmbeddedPutOption(100.0, EXERCISE, false),
                new EmbeddedPartialCallOption(100.0, 100.0, EXERCISE, false));
    }

    /// One payment is left, of -102.5 on 15 January 2032: the yield has a closed form, as the positive bond's has.
    @Test
    @DisplayName("with one payment left, its yield is the positive bond's")
    void onePaymentLeft() {
        final LocalDate trade = LocalDate.of(2031, 9, 15);
        final double yield = bond(-100.0, List.of()).yieldFromPrice(trade, -101.0);

        assertThat(yield).isEqualTo(bond(100.0, List.of()).yieldFromPrice(trade, 101.0));
    }

    @Test
    @DisplayName("a zero-coupon bond called early has the positive bond's yield to worst")
    void zero() {
        final List<EmbeddedOption> call = List.of(new EmbeddedFullCallOption(85.0, EXERCISE, false));
        final Bond.Builder zero = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOfferingYield(0.03).setOptions(call);
        final Bond positive = zero.build();
        final Bond negative = zero.copy().setOriginalNotional(-100.0).build();
        final OASQuote quote = Quote.ofOAS(0.0, TRADE, MARKET);

        assertMirrors(analysis(negative, OptionConventions.ALL_OPTIMAL, quote, 0.02, LatticeModel.bdt()),
                analysis(positive, OptionConventions.ALL_OPTIMAL, quote, 0.02, LatticeModel.bdt()));
    }
}
