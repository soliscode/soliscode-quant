/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;

/// The figures of a bond that [BondFiguresTest] holds: from a price of 99% of its notional, and its price from a yield
/// of 4.3%.
final class BondFigures {

    /// The measures from a price, in the order of the figures. The price from a yield follows them.
    static final List<Measure<?>> MEASURES = List.of(Measures.ACCRUED, Measures.YIELD, Measures.YIELD_TO_WORST,
            Measures.REDEMPTION_DATE, Measures.WORST_DATE, Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY,
            Measures.DV01, Measures.Z_SPREAD, Measures.OAS, Measures.OAS_DURATION, Measures.AVERAGE_LIFE);

    private BondFigures() {
    }

    /// Returns the figures: each a number, a date, or the kind of error.
    static List<String> of(final Instrument<BondMarket> bond, final double notional, final LocalDate trade,
            final Scenario scenario) {
        final List<String> figures = new ArrayList<>();
        final Analysis analysis = bond.analyze(Quote.ofPrice(0.99 * notional, trade, bond.getMarket()),
                new LinkedHashSet<>(MEASURES), scenario);
        MEASURES.forEach(measure -> figures.add(figure(analysis.result(measure))));
        final Quote yield = Quote.ofYield(0.043, trade, bond.getMarket());
        figures.add(figure(bond.analyze(yield, Set.of(Measures.PRICE), scenario).result(Measures.PRICE)));
        return figures;
    }

    private static String figure(final MeasureResult<?> result) {
        return switch (result) {
            case MeasureResult.Value<?> value -> value.value().toString();
            case MeasureResult.Failure<?> failure -> failure.kind().toString();
        };
    }
}
