/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.util.function.Supplier;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.Market;

/// The base class for instrument specifications. A specification sets the default values in an instrument builder
/// and builds the instrument from the builder.
///
/// @param <B> The type of the instrument builder.
/// @param <M> The type of the market the instrument trades in.
/// @param <I> The type of the instrument.
public abstract class InstrumentSpec<B extends Instrument.Builder<B, M, I>, M extends Market, I extends Instrument<M>> {

    /// Creates a new `InstrumentSpec`.
    public InstrumentSpec() {
    }

    /// Returns a supplier of the exception thrown when a required field has not been set in a builder.
    ///
    /// @param fieldName The name of the missing field, used in the exception message.
    /// @return A supplier of an [IncompleteBuilderException] for the field.
    public static Supplier<IncompleteBuilderException> missingField(final String fieldName) {
        return () -> new IncompleteBuilderException("Missing field " + fieldName);
    }

    /// Sets the default values for this specification in the builder.
    ///
    /// @param builder The builder to set the default values in.
    public abstract void setDefaults(B builder);

    /// Builds the instrument from the values set in the builder.
    ///
    /// @param builder The builder holding the values for the instrument.
    /// @return The instrument.
    public abstract I build(B builder);

    /// Sets the market in the builder, and the market's default holiday calendar. Each subclass overrides this
    /// method to add its own defaults, calling it through `super` first, so a call through any of the base types
    /// sets every default the specification has.
    ///
    /// @param builder The builder to set the values in.
    /// @param market  The market to take the values from.
    protected void setDefaultsFromMarket(final B builder, final M market) {
        builder.setMarket(market);
        builder.setHolidayCalendar(market.getDefaultCalendar());
    }
}
