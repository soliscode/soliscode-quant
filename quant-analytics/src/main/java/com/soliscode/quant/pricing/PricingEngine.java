/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import com.soliscode.quant.market.quote.Quote;

/// The pricing engine (F-001 design sections 4, 5 and 19.6): it prices any [Priceable] under its [PricingContext].
/// Changing the context changes the engine, never the instrument. [#analyze] is the one entry point for the
/// measures; [#prepare] is the primitive path.
///
/// An engine is immutable and safe to share between threads.
public final class PricingEngine {

    private final PricingContext context;

    private PricingEngine(final PricingContext contextArg) {
        this.context = contextArg;
    }

    /// Returns an engine that prices under a context.
    ///
    /// @param context the context.
    /// @return the engine.
    /// @throws NullPointerException if `context` is `null`.
    public static PricingEngine of(final PricingContext context) {
        return new PricingEngine(Objects.requireNonNull(context, "context"));
    }

    /// Returns the engine's context.
    ///
    /// @return the context.
    public PricingContext getContext() {
        return context;
    }

    /// Analyses an instrument from a quote (F-001 requirements R-01, R-02, R-31): the quote is converted to a price
    /// once, each solved variable is solved once, and each measure asked for gets its value or its error. One
    /// measure's error does not stop the others; an exception that is not a refusal or a missing input (design
    /// section 15) propagates.
    ///
    /// @param instrument the instrument.
    /// @param quote      the quote, whose trade and settlement dates the analysis is at.
    /// @param measures   the measures.
    /// @return the analysis.
    /// @throws NullPointerException naming the argument if `instrument`, `quote` or `measures` is `null`, or a
    ///         measure in it is.
    /// @throws IllegalArgumentException if `measures` is empty.
    public Analysis analyze(final Priceable instrument, final Quote quote, final Set<? extends Measure<?>> measures) {
        Objects.requireNonNull(instrument, "instrument");
        Objects.requireNonNull(quote, "quote");
        Objects.requireNonNull(measures, "measures");
        if (measures.isEmpty()) {
            throw new IllegalArgumentException("measures must not be empty");
        }
        final Set<Measure<?>> copied = new LinkedHashSet<>();
        for (final Measure<?> measure : measures) {
            copied.add(Objects.requireNonNull(measure, "measure"));
        }
        return new AnalysisRun(context, instrument, quote).run(copied);
    }

    /// Analyses an instrument from a quote, as [#analyze(Priceable, Quote, Set)] does.
    ///
    /// @param instrument the instrument.
    /// @param quote      the quote.
    /// @param measures   the measures.
    /// @return the analysis.
    /// @throws NullPointerException naming the argument if an argument, or a measure, is `null`.
    /// @throws IllegalArgumentException if no measure is given.
    public Analysis analyze(final Priceable instrument, final Quote quote, final Measure<?>... measures) {
        Objects.requireNonNull(measures, "measures");
        final Set<Measure<?>> set = new LinkedHashSet<>();
        for (final Measure<?> measure : Arrays.asList(measures)) {
            set.add(Objects.requireNonNull(measure, "measure"));
        }
        return analyze(instrument, quote, set);
    }

    /// Prepares an instrument for the primitive path (F-001 requirements R-37): its terms are read and its cash flows
    /// compiled once, under the context's scenario and option convention (else the terms' default), for a trade on a
    /// date settling on another. Those that a z-spread discounts are compiled at the first call that takes or gives
    /// one, so a market factor that only they need is missing there and not here.
    ///
    /// @param instrument the instrument.
    /// @param tradeDate  the trade date, which decides the options remaining.
    /// @param settleDate the settlement date.
    /// @return the prepared instrument.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws com.soliscode.quant.model.MissingFactorException if a floating cash flow's rate is not in the
    ///         scenario.
    public PreparedInstrument prepare(final Priceable instrument, final LocalDate tradeDate,
            final LocalDate settleDate) {
        return new PreparedInstrument(Objects.requireNonNull(instrument, "instrument"),
                Objects.requireNonNull(tradeDate, "tradeDate"), Objects.requireNonNull(settleDate, "settleDate"),
                context);
    }
}
