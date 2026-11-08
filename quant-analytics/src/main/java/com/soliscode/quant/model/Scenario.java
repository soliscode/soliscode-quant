package com.soliscode.quant.model;

import java.util.NoSuchElementException;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.collection.map.TypedHashMap;
import com.soliscode.quant.market.Symbol;

/**
 * A market scenario that is used to analyze instruments with uncertain cashflows and to use
 * valuation models that require information on future rates.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Scenario {

    /**
     * Determines if a market scenario contains data for a factor.
     * @param symbol the key for the factor.
     * @return {@code true} if the scenario contains the factor, {@code false} if it does not.
      */
    boolean hasFactor(Symbol<?> symbol);

    /**
     * Gets the factor for the key from the scenario.
     * @param <F> the type for the factor.
     * @param symbol the key for the factor.
     * @return the factor value, or {@code null} if it is not in the scenario.
     */
    <F> @Nullable F getFactor(Symbol<F> symbol);

    /**
     * Gets the factor for the key from the scenario, which must hold it.
     * @param <F> the type for the factor.
     * @param symbol the key for the factor.
     * @return the factor value.
     * @throws NoSuchElementException if the factor is not in the scenario.
     */
    default <F> F requireFactor(final Symbol<F> symbol) {
        final F factor = getFactor(symbol);
        if (factor == null) {
            throw new NoSuchElementException("The scenario has no factor for the symbol " + symbol);
        }
        return factor;
    }

    /**
     * Creates a new scenario with the new value of the factor.
     * @param <F> the type for the factor.
     * @param symbol the key for the factor.
     * @param value the value for the factor.
     * @return the new scenario.
     */
    <F> Scenario overrideFactor(Symbol<F> symbol, F value);

    /**
     * Creates an empty scenario.
     *
     * @return an empty scenario.
     */
    static Scenario empty() {
        return CustomScenario.EMPTY;
    }

    /**
     * Create a scenario with a single factor with a given key and value.
     *
     * @param <F> the type of the factor.
     * @param symbol the key for the factor.
     * @param factor the value of the factor.
     * @return the new scenario containing the single factor.
     */
    static <F> Scenario of(final Symbol<F> symbol, final F factor) {
        return new Builder().addFactor(symbol, factor).build();
    }

    /**
     * Create a builder for a {@code Scenario} object.
     *
     * @return a new builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Create a builder that is a copy of another builder.
     * @param other the builder to copy.
     * @return a new instance of the builder.
     */
    static Builder copy(final Builder other) {
        return new Builder(other);
    }

    /**
     * Builder for {@code Scenario} objects.
     */
    class Builder implements com.soliscode.common.core.builder.Builder<Builder, Scenario> {

        private TypedHashMap<String> factorMap;

        /**
         * Default constructor for {@code Scenario.Builder} objects.
         */
        public Builder() {
            factorMap = new TypedHashMap<>();
        }

        /**
         * Copy constructor for {@code Scenario.Builder} objects.
         *
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            factorMap = new TypedHashMap<>(other.factorMap);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder copy() {
            factorMap = new TypedHashMap<>(factorMap);
            return this;
        }

        /**
         * Builds a scenario object base upon the factors that have been set into the builder.
         * @return the new scenario.
         */
        @Override
        public Scenario build() {
            return new CustomScenario(new TypedHashMap<>(factorMap));
        }

        /**
         * Adds a factor to the scenario.
         *
         * @param <F> the type for the factor.
         * @param symbol the key for the factor.
         * @param factor the value for the factor.
         * @return An instance of the builder.
         */
        public <F> Builder addFactor(final Symbol<F> symbol, final F factor) {
            factorMap.put(symbol, factor);
            return this;
        }
    }
}
