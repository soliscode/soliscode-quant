/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// Options of the issuer on one date (F-006 design section 3.5): a value does not depend on the order that options of
/// different kinds were added in. The bond pays 8% twice a year for ten years, and is valued at 4%.
@DisplayName("Issuer options on one date")
class SameDateOptionsTest {

    private static final double EXACT = 1e-10;
    private static final BondMarket MARKET = Markets.US_CORPORATE_BOND_MARKET;
    private static final LocalDate START = LocalDate.of(2026, 1, 15);
    private static final LocalDate DATE = LocalDate.of(2028, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2036, 1, 15);
    private static final EmbeddedOption PARTIAL = new EmbeddedPartialCallOption(100.0, 50.0, on(DATE), false);
    private static final EmbeddedOption SINKING = new EmbeddedSinkingOption(List.of(DATE), List.of(0.5),
            List.of(100.0));

    private static OptionStyle on(final LocalDate date) {
        return new EuropeanOptionStyle(date, 0);
    }

    private static EmbeddedOption call(final double price) {
        return new EmbeddedFullCallOption(price, on(DATE), false);
    }

    /// Four coupons of 4, and an amount with the last, at 2% a period.
    private static double value(final double onTheDate) {
        double value = onTheDate * Math.pow(1.02, -4.0);
        for (int i = 1; i <= 4; i++) {
            value += 4.0 * Math.pow(1.02, -i);
        }
        return value;
    }

    private static Analysis analyze(final ExerciseStrategy strategy, final EmbeddedOption first,
            final EmbeddedOption second) {
        final Bond bond = Bond.builder().setMarket(MARKET).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setCouponRate(0.08).addOption(first).addOption(second).build();
        final OptionConvention convention = OptionConvention.builder().setDefaultStrategy(strategy).build();
        return PricingEngine.of(PricingContext.builder(Scenario.empty()).setOptionConvention(convention).build())
                .analyze(bond, new YieldQuote(0.04, START, START, MARKET),
                Set.of(Measures.PRESENT_VALUE, Measures.REDEMPTION_PRICE));
    }

    private static void inEitherOrder(final ExerciseStrategy strategy, final EmbeddedOption one,
            final EmbeddedOption other, final double onTheDate, final double redemptionPrice) {
        for (final Analysis analysis : List.of(analyze(strategy, one, other), analyze(strategy, other, one))) {
            assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(value(onTheDate), within(EXACT));
            assertThat(analysis.get(Measures.REDEMPTION_PRICE)).isCloseTo(redemptionPrice, within(EXACT));
        }
    }

    @ParameterizedTest
    @EnumSource(names = {"OPTIMAL", "ALWAYS", "OPTIMAL_PROPORTIONAL", "ALWAYS_PROPORTIONAL", "ALWAYS_FULL"})
    @DisplayName("A call in whole redeems every bond at its price, and leaves nothing for a call in part")
    void fullBeforePartial(final ExerciseStrategy strategy) {
        inEitherOrder(strategy, call(102.0), PARTIAL, 102.0, 102.0);
        inEitherOrder(strategy, call(102.0), SINKING, 102.0, 102.0);
    }

    @Test
    @DisplayName("A call in whole is decided on what a call in part leaves the bond worth")
    void fullDecidedOnWhatPartialLeaves() {
        // The last sixteen coupons of 4 and the maturity.
        double rest = 100.0 * Math.pow(1.02, -16.0);
        for (int i = 1; i <= 16; i++) {
            rest += 4.0 * Math.pow(1.02, -i);
        }
        // 127.2, so half of it and half of 100 is 113.6: below a call at 115.
        inEitherOrder(ExerciseStrategy.OPTIMAL_PROPORTIONAL, call(115.0), SINKING, 0.5 * 100.0 + 0.5 * rest, 100.0);
    }

    @ParameterizedTest
    @EnumSource(names = {"NEVER", "OPTIMAL", "ALWAYS_PROPORTIONAL", "ALWAYS_FULL"})
    @DisplayName("A certain redemption takes place at its price whatever else falls on its date")
    void certainFirst(final ExerciseStrategy strategy) {
        final EmbeddedOption certain = new EmbeddedPrerefunding(DATE, 101.0);
        inEitherOrder(strategy, certain, PARTIAL, 101.0, 101.0);
        inEitherOrder(strategy, certain, call(100.0), 101.0, 101.0);
        inEitherOrder(strategy, certain, new EmbeddedPutOption(103.0, on(DATE), false), 101.0, 101.0);
    }
}
