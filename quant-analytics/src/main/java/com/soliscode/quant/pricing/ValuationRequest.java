/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.OptionConvention;

/// What a [ValuationModel] needs to prepare a valuation (F-001 design sections 6 and 19.5), all of it exported types,
/// so that a model of a caller's own can be written against them: the instrument's terms, the dates, the option
/// convention, the scenario, the discount curve, the volatility and lattice where the scenario holds them, and the
/// cache. The engine makes each request; it is immutable.
public final class ValuationRequest {

    private final PricingTerms terms;
    private final LocalDate tradeDate;
    private final LocalDate settleDate;
    private final OptionConvention optionConvention;
    private final Scenario scenario;
    private final ZeroRateCurve curve;
    private final @Nullable FactorPath<Double> volatility;
    private final @Nullable RateLattice lattice;
    private final PricingCache cache;
    private final Supplier<CompiledCashflows> spreadCompiled;

    ValuationRequest(final PricingTerms termsArg, final LocalDate tradeDateArg, final LocalDate settleDateArg,
            final OptionConvention optionConventionArg, final Scenario scenarioArg, final ZeroRateCurve curveArg,
            final @Nullable FactorPath<Double> volatilityArg, final @Nullable RateLattice latticeArg,
            final PricingCache cacheArg, final Supplier<CompiledCashflows> spreadCompiledArg) {
        this.terms = termsArg;
        this.tradeDate = tradeDateArg;
        this.settleDate = settleDateArg;
        this.optionConvention = optionConventionArg;
        this.scenario = scenarioArg;
        this.curve = curveArg;
        this.volatility = volatilityArg;
        this.lattice = latticeArg;
        this.cache = cacheArg;
        this.spreadCompiled = spreadCompiledArg;
    }

    /// Returns the instrument's terms.
    ///
    /// @return the terms.
    public PricingTerms getTerms() {
        return terms;
    }

    /// Returns the trade date, which decides the options remaining.
    ///
    /// @return the trade date.
    public LocalDate getTradeDate() {
        return tradeDate;
    }

    /// Returns the settlement date, which the valuation is at.
    ///
    /// @return the settlement date.
    public LocalDate getSettleDate() {
        return settleDate;
    }

    /// Returns the option convention that decides which options are exercised: the context's, else the terms'
    /// default (R-07).
    ///
    /// @return the convention.
    public OptionConvention getOptionConvention() {
        return optionConvention;
    }

    /// Returns the scenario.
    ///
    /// @return the scenario.
    public Scenario getScenario() {
        return scenario;
    }

    /// Returns the discount curve (R-09).
    ///
    /// @return the curve.
    public ZeroRateCurve getCurve() {
        return curve;
    }

    /// Returns the volatility, where the model has one (R-09).
    ///
    /// @return the volatility, or empty.
    public Optional<FactorPath<Double>> getVolatility() {
        return Optional.ofNullable(volatility);
    }

    /// Returns the lattice the scenario holds under the curve's lattice symbol (F-007 R-10, R-11): for the
    /// [LatticeModel], the market's [com.soliscode.quant.market.Market#getDiscountLatticeSymbol()] where the curve is
    /// the quote's market's discount curve, else the curve's key; for a caller's model, the curve's key (F-001 design
    /// section 20.3).
    ///
    /// @return the lattice, or empty.
    public Optional<RateLattice> getLattice() {
        return Optional.ofNullable(lattice);
    }

    /// Returns the engine's cache, which a model may memoize its calibration in.
    ///
    /// @return the cache.
    public PricingCache getCache() {
        return cache;
    }

    /// The z-spread's compiled walk, which the run makes once, when first asked: payment dates, life on the curve's
    /// day count. The library's models read it, so that nothing is compiled twice (R-36); a caller's model that does
    /// not ask for it is not refused by the scenario on its account. It runs the call's step, which is single-threaded
    /// and lives as long as the call: read it within `ValuationModel.prepare`, on the call's thread, and keep the
    /// walk, not the request.
    CompiledCashflows spreadCompiled() {
        return spreadCompiled.get();
    }

    /// The same request on a shifted curve and scenario, with the walk of the cash flows compiled on them.
    ValuationRequest shifted(final ZeroRateCurve shiftedCurve, final Scenario shiftedScenario,
            final Supplier<CompiledCashflows> shiftedCompiled) {
        return new ValuationRequest(terms, tradeDate, settleDate, optionConvention, shiftedScenario, shiftedCurve,
                volatility, lattice, cache, shiftedCompiled);
    }
}
