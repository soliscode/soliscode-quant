/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Objects;

/// The pricing engine (F-001 design section 4): it prices any [Priceable] under its [PricingContext]. Changing the
/// context changes the engine, never the instrument. This is the first cut that the primitive path needs (#70):
/// [#prepare]. `analyze` is #71's.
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

    /// Prepares an instrument for the primitive path (F-001 requirements R-37): its terms are read and its cash flows
    /// compiled once, under the context's scenario and the terms' default option convention, for a trade on a date
    /// settling on another.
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
