/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.LinkedHashSet;
import java.util.List;

import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.OptionConvention;

/// The contexts the tests that called the bond's removed methods price under (F-001 design sections 11 and 22.6):
/// the facade's context ([PricingContext#forInstrument]) with the one choice a removed method gave set on it, an
/// option convention, a solver or the lattice for every bond.
public final class TestEngines {

    private TestEngines() {
    }

    /// The facade's context with an option convention: a bond's `withOptionConvention` or its builder's
    /// `setOptionConvention`, as they were.
    ///
    /// @param instrument the instrument.
    /// @param scenario   the scenario.
    /// @param convention the option convention.
    /// @return the context.
    public static PricingContext withConvention(final Priceable instrument, final Scenario scenario,
            final OptionConvention convention) {
        return PricingContext.forInstrument(instrument, scenario).toBuilder().setOptionConvention(convention).build();
    }

    /// The facade's context valuing every instrument on the lattice, with or without a rate-dependent option, as the
    /// bond's methods named for an OAS did (`LatticeModel.bdt(Scope.ALL)`, section 11).
    ///
    /// @param instrument the instrument.
    /// @param scenario   the scenario.
    /// @return the context.
    public static PricingContext onLattice(final Priceable instrument, final Scenario scenario) {
        return PricingContext.forInstrument(instrument, scenario).toBuilder()
                .setModel(LatticeModel.bdt(LatticeModel.Scope.ALL)).build();
    }

    /// The facade's context with a solver for the yield and the yield to worst: a bond's overloads that took a
    /// `SolverConfig`.
    ///
    /// @param instrument the instrument.
    /// @param scenario   the scenario.
    /// @param config     the solver's settings.
    /// @return the context.
    public static PricingContext withYieldSolver(final Priceable instrument, final Scenario scenario,
            final SolverConfig config) {
        return PricingContext.forInstrument(instrument, scenario).toBuilder().setYieldSolverConfig(config)
                .setYieldToWorstSolverConfig(config).build();
    }

    /// A measure's value under a context.
    ///
    /// @param context    the context.
    /// @param instrument the instrument.
    /// @param quote      the quote.
    /// @param measure    the measure.
    /// @return the value; a failure throws `MeasureException`.
    public static double value(final PricingContext context, final Priceable instrument, final Quote quote,
            final Measure<Double> measure) {
        return PricingEngine.of(context).analyze(instrument, quote, measure).getDouble(measure);
    }

    /// An analysis under a context, the measures in the order given.
    ///
    /// @param context    the context.
    /// @param instrument the instrument.
    /// @param quote      the quote.
    /// @param measures   the measures.
    /// @return the analysis.
    public static Analysis analyze(final PricingContext context, final Priceable instrument, final Quote quote,
            final Measure<?>... measures) {
        return PricingEngine.of(context).analyze(instrument, quote, new LinkedHashSet<>(List.of(measures)));
    }

    /// The raw first derivative of the present value in the solved variable that an analysis type gave, from its
    /// normalized duration: −PV × duration (R-17, R-18).
    ///
    /// @param analysis the analysis, with `PRESENT_VALUE` and the duration.
    /// @param duration the duration measure.
    /// @return dPV/dx.
    public static double rawDuration(final Analysis analysis, final Measure<Double> duration) {
        return -analysis.getDouble(Measures.PRESENT_VALUE) * analysis.getDouble(duration);
    }

    /// The raw second derivative of the present value that an analysis type gave, from its normalized convexity:
    /// PV × convexity.
    ///
    /// @param analysis  the analysis, with `PRESENT_VALUE` and the convexity.
    /// @param convexity the convexity measure.
    /// @return d²PV/dx².
    public static double rawConvexity(final Analysis analysis, final Measure<Double> convexity) {
        return analysis.getDouble(Measures.PRESENT_VALUE) * analysis.getDouble(convexity);
    }
}
