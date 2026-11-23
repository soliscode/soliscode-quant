/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Currency;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/// The result of one [PricingEngine#analyze] call (F-001 requirements R-30, design section 19.8): for each measure
/// asked for, its value or why it has none, with what the analysis was made from. It is immutable and safe to share.
public final class Analysis {

    private final Currency currency;
    private final LocalDate tradeDate;
    private final LocalDate settleDate;
    private final String modelName;
    private final @Nullable ZeroRateCurve curve;
    private final @Nullable FactorPath<Double> volatility;
    private final Map<Measure<?>, MeasureResult<?>> results;
    private final Map<Measure<?>, Set<MeasureNote>> notes;

    Analysis(final Currency currencyArg, final LocalDate tradeDateArg, final LocalDate settleDateArg,
            final String modelNameArg, final @Nullable ZeroRateCurve curveArg,
            final @Nullable FactorPath<Double> volatilityArg, final Map<Measure<?>, MeasureResult<?>> resultsArg,
            final Map<Measure<?>, Set<MeasureNote>> notesArg) {
        this.currency = currencyArg;
        this.tradeDate = tradeDateArg;
        this.settleDate = settleDateArg;
        this.modelName = modelNameArg;
        this.curve = curveArg;
        this.volatility = volatilityArg;
        this.results = Collections.unmodifiableMap(new LinkedHashMap<>(resultsArg));
        final Map<Measure<?>, Set<MeasureNote>> copied = new LinkedHashMap<>();
        notesArg.forEach((measure, set) -> {
            final Set<MeasureNote> copy = EnumSet.noneOf(MeasureNote.class);
            copy.addAll(set);
            copied.put(measure, Collections.unmodifiableSet(copy));
        });
        this.notes = Collections.unmodifiableMap(copied);
    }

    /// Returns the currency of the instrument's amounts, and of every amount here.
    ///
    /// @return the currency.
    public Currency getCurrency() {
        return currency;
    }

    /// Returns the quote's trade date.
    ///
    /// @return the trade date.
    public LocalDate getTradeDate() {
        return tradeDate;
    }

    /// Returns the quote's settlement date, which every value is at.
    ///
    /// @return the settlement date.
    public LocalDate getSettleDate() {
        return settleDate;
    }

    /// Returns the name of the context's model.
    ///
    /// @return the model's name.
    public String getModelName() {
        return modelName;
    }

    /// Returns the discount curve the analysis used, where a measure or the quote needed one.
    ///
    /// @return the curve, or empty.
    public Optional<ZeroRateCurve> getCurve() {
        return Optional.ofNullable(curve);
    }

    /// Returns the volatility the analysis used, where the model has one.
    ///
    /// @return the volatility, or empty.
    public Optional<FactorPath<Double>> getVolatility() {
        return Optional.ofNullable(volatility);
    }

    /// Returns the measures asked for, in the order they were asked.
    ///
    /// @return the measures.
    public Set<Measure<?>> getMeasures() {
        return results.keySet();
    }

    /// Returns a measure's result: its value or its error.
    ///
    /// @param <T>     the type of the measure's value.
    /// @param measure the measure.
    /// @return the result.
    /// @throws IllegalArgumentException naming `measure` if it was not asked for.
    public <T> MeasureResult<T> result(final Measure<T> measure) {
        return switch (found(measure)) {
            case MeasureResult.Value<?> value -> new MeasureResult.Value<>(measure.getValueType().cast(value.value()));
            case MeasureResult.Failure<?> error -> new MeasureResult.Failure<>(error.kind(), error.message(),
                    error.cause());
        };
    }

    /// Returns a measure's value.
    ///
    /// @param <T>     the type of the measure's value.
    /// @param measure the measure.
    /// @return the value.
    /// @throws IllegalArgumentException naming `measure` if it was not asked for.
    /// @throws MeasureException if the measure has no value.
    public <T> T get(final Measure<T> measure) {
        return switch (found(measure)) {
            case MeasureResult.Value<?> value -> measure.getValueType().cast(value.value());
            case MeasureResult.Failure<?> error -> throw new MeasureException(measure, error);
        };
    }

    /// Returns the value of a measure whose value is a number.
    ///
    /// @param measure the measure.
    /// @return the value.
    /// @throws IllegalArgumentException naming `measure` if it was not asked for.
    /// @throws MeasureException if the measure has no value.
    public double getDouble(final Measure<Double> measure) {
        return switch (found(measure)) {
            case MeasureResult.Value<?> value -> (Double) value.value();
            case MeasureResult.Failure<?> error -> throw new MeasureException(measure, error);
        };
    }

    /// Returns the notes on how a measure's value was reached: [MeasureNote#SOLVER_FALLBACK] where a solve it took
    /// fell back to Brent's method.
    ///
    /// @param measure the measure.
    /// @return the notes, empty where there are none.
    /// @throws IllegalArgumentException naming `measure` if it was not asked for.
    public Set<MeasureNote> getNotes(final Measure<?> measure) {
        found(measure);
        final Set<MeasureNote> set = notes.get(measure);
        return set == null ? Set.of() : set;
    }

    private MeasureResult<?> found(final Measure<?> measure) {
        Objects.requireNonNull(measure, "measure");
        final MeasureResult<?> result = results.get(measure);
        if (result == null) {
            throw new IllegalArgumentException("measure " + measure.getName() + " was not asked for");
        }
        return result;
    }

    @Override
    public String toString() {
        return "Analysis[" + settleDate + ", " + modelName + ", " + results + "]";
    }
}
