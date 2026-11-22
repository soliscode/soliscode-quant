/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;

/// The settings a [PricingEngine] prices under (F-001 requirements R-06, design section 3): the scenario, and the
/// solver for each solved variable. A setting left unset takes the default that design section 12.4 states for its
/// variable. This is the first cut that the primitive path needs (#70); #71 adds the model, the option convention,
/// the symbols, the other solvers, the bumps and the cache.
///
/// Instances are immutable and safe to share; build one with [#builder(Scenario)].
public final class PricingContext {

    private final Scenario scenario;
    private final @Nullable SolverConfig yieldSolverConfig;
    private final @Nullable SolverConfig zSpreadSolverConfig;

    private PricingContext(final Builder builder) {
        this.scenario = builder.scenario;
        this.yieldSolverConfig = builder.yieldSolverConfig;
        this.zSpreadSolverConfig = builder.zSpreadSolverConfig;
    }

    /// Returns a builder of a context with a scenario and every other setting at its default.
    ///
    /// @param scenario the scenario.
    /// @return a new builder.
    /// @throws NullPointerException if `scenario` is `null`.
    public static Builder builder(final Scenario scenario) {
        return new Builder(scenario);
    }

    /// Returns a builder that starts from this context's settings.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder(scenario).setYieldSolverConfig(yieldSolverConfig)
                .setZSpreadSolverConfig(zSpreadSolverConfig);
    }

    /// Returns a copy of this context with another scenario.
    ///
    /// @param scenarioArg the scenario.
    /// @return the context.
    /// @throws NullPointerException if `scenarioArg` is `null`.
    public PricingContext withScenario(final Scenario scenarioArg) {
        final Builder builder = toBuilder();
        builder.scenario = Objects.requireNonNull(scenarioArg, "scenario");
        return builder.build();
    }

    /// Returns the scenario.
    ///
    /// @return the scenario.
    public Scenario getScenario() {
        return scenario;
    }

    /// Returns the yield's solver settings.
    ///
    /// @return the settings, or empty for the default of design section 12.4.
    public Optional<SolverConfig> getYieldSolverConfig() {
        return Optional.ofNullable(yieldSolverConfig);
    }

    /// Returns the z-spread's solver settings.
    ///
    /// @return the settings, or empty for the default of design section 12.4.
    public Optional<SolverConfig> getZSpreadSolverConfig() {
        return Optional.ofNullable(zSpreadSolverConfig);
    }

    /// A builder of [PricingContext]s.
    public static final class Builder {

        private Scenario scenario;
        private @Nullable SolverConfig yieldSolverConfig;
        private @Nullable SolverConfig zSpreadSolverConfig;

        private Builder(final Scenario scenarioArg) {
            this.scenario = Objects.requireNonNull(scenarioArg, "scenario");
        }

        /// Sets the yield's solver settings; by default none, for the default of design section 12.4.
        ///
        /// @param configArg the settings, or `null` for the default.
        /// @return this builder.
        public Builder setYieldSolverConfig(final @Nullable SolverConfig configArg) {
            this.yieldSolverConfig = configArg;
            return this;
        }

        /// Sets the z-spread's solver settings; by default none, for the default of design section 12.4.
        ///
        /// @param configArg the settings, or `null` for the default.
        /// @return this builder.
        public Builder setZSpreadSolverConfig(final @Nullable SolverConfig configArg) {
            this.zSpreadSolverConfig = configArg;
            return this;
        }

        /// Builds the context.
        ///
        /// @return the context.
        public PricingContext build() {
            return new PricingContext(this);
        }
    }
}
