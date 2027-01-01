/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.OptionConvention;

/// The settings a [PricingEngine] prices under (F-001 requirements R-05 to R-07, R-09, R-26, R-40; design sections 3
/// and 19.4). Only the scenario is required; each other setting has a default:
///
/// | Setting | Default |
/// |---------|---------|
/// | the model | [LatticeModel#bdt()], since #72 (the user's decision on #71) |
/// | the option convention | none: each instrument's default ([PricingTerms#getDefaultOptionConvention()]) |
/// | the discount curve and volatility symbols | none: the quote's own, then the quote's market's (R-09) |
/// | the solver of the yield, the yield to worst, the z-spread and the model's spread | none: design section 12.4's |
/// | the bumps of the effective measures, the key-rate DV01s and vega | [Bumps#DEFAULT] (R-25, D-4) |
/// | the cache | [PricingCache#none()] |
///
/// Instances are immutable and safe to share; build one with [#builder(Scenario)].
public final class PricingContext {

    private final Scenario scenario;
    private final ValuationModel model;
    private final @Nullable OptionConvention optionConvention;
    private final @Nullable Symbol<ZeroRateCurve> discountCurveSymbol;
    private final @Nullable Symbol<FactorPath<Double>> volatilitySymbol;
    private final @Nullable SolverConfig yieldSolverConfig;
    private final @Nullable SolverConfig yieldToWorstSolverConfig;
    private final @Nullable SolverConfig zSpreadSolverConfig;
    private final @Nullable SolverConfig modelSpreadSolverConfig;
    private final @Nullable SolverConfig parRateSolverConfig;
    private final Bumps bumps;
    private final PricingCache cache;

    private PricingContext(final Builder builder) {
        this.scenario = builder.scenario;
        this.model = builder.model;
        this.optionConvention = builder.optionConvention;
        this.discountCurveSymbol = builder.discountCurveSymbol;
        this.volatilitySymbol = builder.volatilitySymbol;
        this.yieldSolverConfig = builder.yieldSolverConfig;
        this.yieldToWorstSolverConfig = builder.yieldToWorstSolverConfig;
        this.zSpreadSolverConfig = builder.zSpreadSolverConfig;
        this.modelSpreadSolverConfig = builder.modelSpreadSolverConfig;
        this.parRateSolverConfig = builder.parRateSolverConfig;
        this.bumps = builder.bumps;
        this.cache = builder.cache;
    }

    /// Returns a builder of a context with a scenario and every other setting at its default.
    ///
    /// @param scenario the scenario.
    /// @return a new builder.
    /// @throws NullPointerException if `scenario` is `null`.
    public static Builder builder(final Scenario scenario) {
        return new Builder(scenario);
    }

    /// Returns the context the bond's facade prices an instrument by (F-001 design sections 10 and 22.1): every
    /// setting at its default but the yield's and the yield to worst's solvers, which are the instrument's market
    /// convention's (`MarketConvention.getYieldSolverConfig()`), or none where it sets none. The option convention is
    /// none, so the instrument's terms' default applies, which for a bond is its market's.
    ///
    /// @param instrument the instrument.
    /// @param scenario   the scenario.
    /// @return the context.
    /// @throws NullPointerException if an argument is `null`.
    public static PricingContext forInstrument(final Priceable instrument, final Scenario scenario) {
        Objects.requireNonNull(instrument, "instrument");
        Objects.requireNonNull(scenario, "scenario");
        final @Nullable SolverConfig config = instrument.getPricingTerms().getMarketConvention()
                .getYieldSolverConfig().orElse(null);
        return builder(scenario).setYieldSolverConfig(config).setYieldToWorstSolverConfig(config).build();
    }

    /// Returns a builder that starts from this context's settings.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder(scenario).setModel(model).setOptionConvention(optionConvention)
                .setDiscountCurveSymbol(discountCurveSymbol).setVolatilitySymbol(volatilitySymbol)
                .setYieldSolverConfig(yieldSolverConfig).setYieldToWorstSolverConfig(yieldToWorstSolverConfig)
                .setZSpreadSolverConfig(zSpreadSolverConfig).setModelSpreadSolverConfig(modelSpreadSolverConfig)
                .setParRateSolverConfig(parRateSolverConfig)
                .setBumps(bumps).setCache(cache);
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

    /// Returns the valuation model.
    ///
    /// @return the model.
    public ValuationModel getModel() {
        return model;
    }

    /// Returns the option convention that overrides each instrument's default (R-07).
    ///
    /// @return the convention, or empty for each instrument's default.
    public Optional<OptionConvention> getOptionConvention() {
        return Optional.ofNullable(optionConvention);
    }

    /// Returns the symbol of the discount curve that overrides the quote's market's (R-09).
    ///
    /// @return the symbol, or empty for the quote's own, then its market's.
    public Optional<Symbol<ZeroRateCurve>> getDiscountCurveSymbol() {
        return Optional.ofNullable(discountCurveSymbol);
    }

    /// Returns the symbol of the volatility that overrides the quote's market's (R-09).
    ///
    /// @return the symbol, or empty for the quote's own, then its market's.
    public Optional<Symbol<FactorPath<Double>>> getVolatilitySymbol() {
        return Optional.ofNullable(volatilitySymbol);
    }

    /// Returns the yield's solver settings.
    ///
    /// @return the settings, or empty for the default of design section 12.4.
    public Optional<SolverConfig> getYieldSolverConfig() {
        return Optional.ofNullable(yieldSolverConfig);
    }

    /// Returns the yield to worst's solver settings.
    ///
    /// @return the settings, or empty for the default of design section 12.4.
    public Optional<SolverConfig> getYieldToWorstSolverConfig() {
        return Optional.ofNullable(yieldToWorstSolverConfig);
    }

    /// Returns the z-spread's solver settings.
    ///
    /// @return the settings, or empty for the default of design section 12.4.
    public Optional<SolverConfig> getZSpreadSolverConfig() {
        return Optional.ofNullable(zSpreadSolverConfig);
    }

    /// Returns the model spread's solver settings.
    ///
    /// @return the settings, or empty for the default of design section 12.4: the z-spread's under a model whose
    ///         spread is a z-spread, the OAS's under one whose spread is an OAS.
    public Optional<SolverConfig> getModelSpreadSolverConfig() {
        return Optional.ofNullable(modelSpreadSolverConfig);
    }

    /// Returns the solver settings of a par rate that has to be solved for ([Measures#PAR_RATE]).
    ///
    /// @return the settings, or empty for the default: [com.soliscode.quant.math.solver.SolverMethod#BRENT], an
    ///         accuracy of 1e-12 on the rate and 1e-10 on the value for an original notional of 100, and at most 100
    ///         evaluations, for rates from -10% to 20%.
    public Optional<SolverConfig> getParRateSolverConfig() {
        return Optional.ofNullable(parRateSolverConfig);
    }

    /// Returns the bumps of the effective measures, the key-rate DV01s and vega (R-25).
    ///
    /// @return the bumps.
    public Bumps getBumps() {
        return bumps;
    }

    /// Returns the cache.
    ///
    /// @return the cache.
    public PricingCache getCache() {
        return cache;
    }

    /// A builder of [PricingContext]s.
    public static final class Builder {

        private Scenario scenario;
        private ValuationModel model = LatticeModel.bdt();
        private @Nullable OptionConvention optionConvention;
        private @Nullable Symbol<ZeroRateCurve> discountCurveSymbol;
        private @Nullable Symbol<FactorPath<Double>> volatilitySymbol;
        private @Nullable SolverConfig yieldSolverConfig;
        private @Nullable SolverConfig yieldToWorstSolverConfig;
        private @Nullable SolverConfig zSpreadSolverConfig;
        private @Nullable SolverConfig modelSpreadSolverConfig;
        private @Nullable SolverConfig parRateSolverConfig;
        private Bumps bumps = Bumps.DEFAULT;
        private PricingCache cache = PricingCache.none();

        private Builder(final Scenario scenarioArg) {
            this.scenario = Objects.requireNonNull(scenarioArg, "scenario");
        }

        /// Sets the valuation model; by default [LatticeModel#bdt()].
        ///
        /// @param modelArg the model.
        /// @return this builder.
        /// @throws NullPointerException if `modelArg` is `null`.
        public Builder setModel(final ValuationModel modelArg) {
            this.model = Objects.requireNonNull(modelArg, "model");
            return this;
        }

        /// Sets the option convention that decides which options are exercised, for every instrument; by default
        /// none, for each instrument's default convention (R-07).
        ///
        /// @param conventionArg the convention, or `null` for each instrument's default.
        /// @return this builder.
        public Builder setOptionConvention(final @Nullable OptionConvention conventionArg) {
            this.optionConvention = conventionArg;
            return this;
        }

        /// Sets the symbol of the discount curve, used where the quote names none (R-09); by default none, for the
        /// quote's market's.
        ///
        /// @param symbolArg the symbol, or `null` for the quote's market's.
        /// @return this builder.
        public Builder setDiscountCurveSymbol(final @Nullable Symbol<ZeroRateCurve> symbolArg) {
            this.discountCurveSymbol = symbolArg;
            return this;
        }

        /// Sets the symbol of the volatility, used where the quote names none (R-09); by default none, for the
        /// quote's market's.
        ///
        /// @param symbolArg the symbol, or `null` for the quote's market's.
        /// @return this builder.
        public Builder setVolatilitySymbol(final @Nullable Symbol<FactorPath<Double>> symbolArg) {
            this.volatilitySymbol = symbolArg;
            return this;
        }

        /// Sets the yield's solver settings; by default none, for the default of design section 12.4.
        ///
        /// @param configArg the settings, or `null` for the default.
        /// @return this builder.
        public Builder setYieldSolverConfig(final @Nullable SolverConfig configArg) {
            this.yieldSolverConfig = configArg;
            return this;
        }

        /// Sets the yield to worst's solver settings; by default none, for the default of design section 12.4.
        ///
        /// @param configArg the settings, or `null` for the default.
        /// @return this builder.
        public Builder setYieldToWorstSolverConfig(final @Nullable SolverConfig configArg) {
            this.yieldToWorstSolverConfig = configArg;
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

        /// Sets the model spread's solver settings; by default none, for the default of design section 12.4.
        ///
        /// @param configArg the settings, or `null` for the default.
        /// @return this builder.
        public Builder setModelSpreadSolverConfig(final @Nullable SolverConfig configArg) {
            this.modelSpreadSolverConfig = configArg;
            return this;
        }

        /// Sets the solver settings of a par rate that has to be solved for; by default none, for the default that
        /// [PricingContext#getParRateSolverConfig()] states. A par rate found from a formula has no bounds.
        ///
        /// The value has no derivative in the rate, so [com.soliscode.quant.math.solver.SolverMethod#NEWTON_BISECTION]
        /// is solved by Brent's method, with the note [MeasureNote#SOLVER_FALLBACK]. Narrow the bounds where the value
        /// has more than one such rate, or where the terms cannot be made at one of them: over many periods of unequal
        /// length, a leg repaid in level payments cannot at 20%.
        ///
        /// @param configArg the settings, or `null` for the default. The accuracy on the value is for an original
        ///                  notional of 100.
        /// @return this builder.
        public Builder setParRateSolverConfig(final @Nullable SolverConfig configArg) {
            this.parRateSolverConfig = configArg;
            return this;
        }

        /// Sets the bumps of the effective measures, the key-rate DV01s and vega; by default [Bumps#DEFAULT] (R-25).
        ///
        /// @param bumpsArg the bumps.
        /// @return this builder.
        /// @throws NullPointerException if `bumpsArg` is `null`.
        public Builder setBumps(final Bumps bumpsArg) {
            this.bumps = Objects.requireNonNull(bumpsArg, "bumps");
            return this;
        }

        /// Sets the cache; by default [PricingCache#none()].
        ///
        /// @param cacheArg the cache.
        /// @return this builder.
        /// @throws NullPointerException if `cacheArg` is `null`.
        public Builder setCache(final PricingCache cacheArg) {
            this.cache = Objects.requireNonNull(cacheArg, "cache");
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
