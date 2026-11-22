/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.collection.map.TypedHashMap;

/**
 * Scenario class that allows the construction of a {@link Scenario} object by incrementally
 * adding factor values.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class CustomScenario implements Scenario {

    /** An empty scenario. */
    static final CustomScenario EMPTY = new CustomScenario(new TypedHashMap<>());

    private final TypedHashMap<String> factorMap;

    /**
     * Default constructor for a {@code CustomScenario}.
     */
    public CustomScenario() {
        this.factorMap = new TypedHashMap<>();
    }

    /**
     * Constructs a scenario based upon a map of factors. The scenario holds a copy of the map, so later changes to
     * the map do not change the scenario.
     * @param factorMapArg the factor map to use to construct the scenario.
     * @throws NullPointerException if the {@code factorMapArg} argument is null.
     */
    public CustomScenario(final TypedHashMap<String> factorMapArg) {
        this.factorMap = new TypedHashMap<>(Objects.requireNonNull(factorMapArg, "factorMap"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasFactor(final Symbol<?> symbol) {
        return factorMap.containsKey(symbol);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <F> @Nullable F getFactor(final Symbol<F> symbol) {
        return factorMap.get(symbol);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public <F> Scenario overrideFactor(final Symbol<F> symbol, final F value) {
        return new OverrideFactorScenario(this, symbol, value);
    }

    private static final class OverrideFactorScenario implements Scenario {

        private final Scenario baseScenario;
        private final Symbol<?> overriddenKey;
        private final Object overriddenValue;

        OverrideFactorScenario(final Scenario baseScenarioArg, final Symbol<?> overriddenKeyArg,
                final Object overriddenValueArg) {
            this.baseScenario = baseScenarioArg;
            this.overriddenKey = overriddenKeyArg;
            this.overriddenValue = overriddenValueArg;
        }

        @Override
        public boolean hasFactor(final Symbol<?> symbol) {
            return overriddenKey.equals(symbol) || baseScenario.hasFactor(symbol);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <F> @Nullable F getFactor(final Symbol<F> symbol) {
            if (overriddenKey.equals(symbol)) {
                return (F) overriddenValue; // If it has the same key, it must be the same type.
            } else {
                return baseScenario.getFactor(symbol);
            }
        }

        @Override
        public <F> Scenario overrideFactor(final Symbol<F> symbol, final F value) {
            return new OverrideFactorScenario(this, symbol, value);
        }
    }
}
