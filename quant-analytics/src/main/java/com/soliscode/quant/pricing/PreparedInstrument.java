/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.calc.CompiledCashflows.Scratch;
import com.soliscode.quant.calc.CompiledYield;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.daycount.DayCounts;

/// An instrument prepared for the primitive path (F-001 requirements R-37, design sections 14 and 14.1): its terms
/// read and the yield's walk compiled once, by [PricingEngine#prepare]. Its methods each take a `double` and give
/// one, with `double` arithmetic over the compiled arrays only: no automatic differentiation, no boxing, and, for a
/// bond without options, no allocation once the thread has made its first call (R-38).
///
/// - The yield's methods run on the compiled walk of the terms, with their discount-to function and time measure:
///   F-006's one calculation, which `calc`'s yield methods run too.
/// - Where the terms have a [YieldView], a price is in its unit, and the yield is of its cash flows (F-002 design
///   section 5); the view is asked once, when the instrument is prepared.
/// - The z-spread's run on the walk to payment dates, discounted on the curve the context names, else the one the
///   instrument's market names (`Market.getDiscountCurveSymbol()`, R-09), in the context's scenario. That walk is
///   compiled at the first z-spread call, since it may need what the yield's does not: the money an index-linked bond
///   pays is known only from projections of its index, and its real yield needs none.
/// - The options are exercised by the context's option convention, else the terms' default (R-07).
/// - Each solve uses the context's solver settings for its variable, else design section 12.4's default. A
///   closed-form yield of one payment left is bounded by the yield's settings only where the context gives them.
///
/// A prepared instrument is immutable and safe to share between threads. A solve's scratch is per thread, and never
/// decides a result.
public final class PreparedInstrument {

    /// One solve's scratch per thread, so that a solve allocates nothing once the thread has one.
    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    private final LocalDate settleDate;
    private final Scenario scenario;
    private final PriceConvention priceConvention;
    private final double accruedInterest;
    // The view's accrued interest and unit: the money's, and 1, without a view.
    private final double quotedAccrued;
    private final double unit;
    // The index a view's margin is over; NaN without one.
    private final double referenceRate;
    private final @Nullable CompiledYield compiledYield;
    private final SolverConfig yieldConfig;
    private final SolverMethod yieldMethod;
    private final boolean boundClosedForm;
    private final Supplier<CompiledCashflows> spreadWalk;
    private final Symbol<ZeroRateCurve> curveSymbol;
    private final @Nullable ZeroRateCurve curve;
    // The z-spread's walk on its curve, made at the first z-spread call, so that a curve or a level of an index that
    // the yield does not need (a curve that does not reach the last cash flow, say) fails no call but the z-spread's.
    // A benign race: each thread that makes it makes the same immutable value.
    private volatile @Nullable OnCurve onCurve;
    private final SolverConfig spreadConfig;
    private final SolverMethod spreadMethod;
    private final CompileKey yieldKey;
    private final @Nullable CompileKey spreadKey;
    private final boolean spreadMeasured;

    PreparedInstrument(final Priceable instrument, final LocalDate tradeDate, final LocalDate settleDateArg,
            final PricingContext context) {
        final PricingTerms terms = instrument.getPricingTerms();
        final OptionConvention convention = context.getOptionConvention().orElse(terms.getDefaultOptionConvention());
        this.settleDate = settleDateArg;
        this.spreadMeasured = terms.isSpreadMeasured();
        this.scenario = context.getScenario();
        this.priceConvention = terms.getPriceConvention();
        // A dirty price holds the accrued interest already, so it is not asked for.
        this.accruedInterest = priceConvention == PriceConvention.DIRTY_PRICE ? 0.0
                : terms.accruedInterest(settleDateArg, scenario);

        final @Nullable YieldFlows view = terms.getYieldView().map(v -> v.at(settleDateArg, scenario)).orElse(null);
        this.quotedAccrued = view == null ? accruedInterest : view.accruedInterest();
        this.unit = view == null ? 1.0 : view.unit();
        this.referenceRate = view == null ? Double.NaN : view.referenceRate();
        final Optional<InterestRateBasis> basis = yieldBasis(terms, view);
        this.compiledYield = basis.map(b -> Compiling.yieldWalk(terms, view, b, tradeDate, settleDateArg,
                terms.getOptions(), convention, scenario)).orElse(null);
        final Optional<SolverConfig> givenYield = context.getYieldSolverConfig();
        this.yieldConfig = givenYield.orElse(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
        this.yieldMethod = yieldConfig.getMethod().orElse(SolverMethod.NEWTON_BISECTION);
        this.boundClosedForm = givenYield.isPresent();

        this.curveSymbol = context.getDiscountCurveSymbol().orElse(instrument.getMarket().getDiscountCurveSymbol());
        final @Nullable ZeroRateCurve found = scenario.getFactor(curveSymbol);
        this.curve = found;
        // The primitive path reports no life, so the z-spread's is measured on a day count that refuses no dates.
        this.spreadWalk = () -> Compiling.spreadWalk(terms, tradeDate, settleDateArg, convention, scenario,
                DayCounts.ACTUAL_365_FIXED);
        this.spreadConfig = context.getZSpreadSolverConfig().orElse(BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
        this.spreadMethod = spreadConfig.getMethod().orElse(SolverMethod.NEWTON_BISECTION);

        final IdentityKey instrumentKey = new IdentityKey(instrument);
        // The options read the scenario too (an exercise test, an exercise's cash flow).
        final @Nullable IdentityKey scenarioKey = terms.isScenarioDependent() || !terms.getOptions().isEmpty()
                ? new IdentityKey(scenario) : null;
        this.yieldKey = new CompileKey(CompileKey.Form.YIELD, instrumentKey, tradeDate, settleDateArg, convention,
                basis.map(BasisKey::of).orElse(null), view == null ? scenarioKey : new IdentityKey(scenario));
        // The same form as `analyze`'s z-spread key, though this walk's life is on Actual/365 Fixed: harmless while
        // `prepare` uses no cache (design section 19.7), which it must not without a form of its own.
        this.spreadKey = found == null ? null : new CompileKey(CompileKey.Form.Z_SPREAD, instrumentKey, tradeDate,
                settleDateArg, convention, new IdentityKey(found), scenarioKey);
    }

    /// The basis of the view, else the terms'; none where no yield measures the instrument.
    private static Optional<InterestRateBasis> yieldBasis(final PricingTerms terms, final @Nullable YieldFlows view) {
        if (!terms.isSpreadMeasured()) {
            return Optional.empty();
        }
        return view == null ? terms.getYieldBasis() : view.basis().or(terms::getYieldBasis);
    }

    /// Returns the price from a yield on the yield basis of the terms' view if it has one, else the terms', with the
    /// context's option convention, else the terms' default.
    ///
    /// @param yieldValue the yield.
    /// @return the price, by the terms' price convention.
    /// @throws IllegalArgumentException naming `yield` if it is not finite, or if the instrument is perpetual and has
    ///         no finite value at it.
    /// @throws IllegalStateException if neither the terms' view nor the terms have a yield basis, or if no yield
    ///         measures the instrument ([PricingTerms#isSpreadMeasured()]).
    public double priceFromYield(final double yieldValue) {
        requireFinite(yieldValue, "yield");
        final CompiledYield prepared = requireYield();
        final double presentValue = prepared.presentValue(yieldValue);
        requireFiniteTail(prepared.getCompiled(), presentValue, yieldValue, "yield");
        return priceConvention.priceFromPresentValue(presentValue, quotedAccrued);
    }

    /// Returns the yield, on the yield basis of the terms' view if it has one, else the terms', that gives a price.
    ///
    /// @param price the price, by the terms' price convention.
    /// @return the yield.
    /// @throws IllegalArgumentException naming `price` if it is not finite, or if no cash flow remains (#54).
    /// @throws IllegalStateException if neither the terms' view nor the terms have a yield basis, or if no yield
    ///         measures the instrument ([PricingTerms#isSpreadMeasured()]).
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double yieldFromPrice(final double price) {
        requireFinite(price, "price");
        final CompiledYield prepared = requireYield();
        final double presentValue = priceConvention.presentValueFromPrice(price, quotedAccrued);
        return prepared.yieldFromPresentValue(presentValue, yieldConfig, yieldMethod, boundClosedForm, scratch());
    }

    /// Returns the price from a discount margin: the price from a yield of the index that the terms' view holds, plus
    /// the margin ([Measures#DISCOUNT_MARGIN]).
    ///
    /// @param margin the discount margin, as a decimal: 0.001 is 10 basis points.
    /// @return the price, by the terms' price convention.
    /// @throws IllegalArgumentException naming `margin` if it is not finite, or if the index plus the margin is so far
    ///         below zero that a period's compound factor is not positive, or that there is no finite price.
    /// @throws IllegalStateException if the terms have no view with a reference rate.
    public double priceFromDiscountMargin(final double margin) {
        requireFinite(margin, "margin");
        final double index = requireReferenceRate();
        final double yieldValue = index + margin;
        requireFinite(yieldValue, "margin over the index");
        final CompiledYield prepared = requireYield();
        final double presentValue = prepared.presentValue(yieldValue);
        if (!Double.isFinite(presentValue) && prepared.getCompiled().isPerpetual()) {
            throw new IllegalArgumentException("margin: a perpetual instrument has no finite value at " + margin
                    + " over an index of " + index);
        }
        final double price = priceConvention.priceFromPresentValue(presentValue, quotedAccrued);
        if (!Double.isFinite(price)) {
            throw new IllegalArgumentException("margin: " + margin + " over an index of " + index
                    + (Double.isNaN(price) ? " takes the compound factor of a period to zero or below"
                            : " takes the compound factor to a payment too close to zero for a finite price"));
        }
        return price;
    }

    /// Returns the discount margin that gives a price ([Measures#DISCOUNT_MARGIN]).
    ///
    /// @param price the price, by the terms' price convention.
    /// @return the discount margin.
    /// @throws IllegalArgumentException naming `price` if it is not finite, or if no cash flow remains.
    /// @throws IllegalStateException if the terms have no view with a reference rate.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double discountMarginFromPrice(final double price) {
        final double index = requireReferenceRate();
        return yieldFromPrice(price) - index;
    }

    /// Returns the price from a z-spread over the discount curve's zero rates.
    ///
    /// @param spread the z-spread.
    /// @return the price, by the terms' price convention.
    /// @throws IllegalArgumentException naming `spread` if it is not finite, if it is not 0 for an instrument that no
    ///         spread measures ([PricingTerms#isSpreadMeasured()]), or if the instrument is perpetual and has no finite
    ///         value at it.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has no discount curve, or lacks a
    ///         factor that the cash flows need.
    public double priceFromZSpread(final double spread) {
        requireFinite(spread, "spread");
        if (!spreadMeasured && spread != 0.0) {
            throw new IllegalArgumentException("spread: the instrument pays and receives, so it is priced at a spread"
                    + " of 0 alone, not " + spread);
        }
        final OnCurve walk = requireCurve();
        final double presentValue = walk.compiled().presentValue(walk.discounting(), spread);
        requireFiniteTail(walk.compiled(), presentValue, spread, "spread");
        return priceConvention.priceFromPresentValue(presentValue, accruedInterest) / unit;
    }

    /// Returns the z-spread over the discount curve's zero rates that gives a price.
    ///
    /// @param price the price, by the terms' price convention.
    /// @return the z-spread.
    /// @throws IllegalArgumentException naming `price` if it is not finite, or if no cash flow remains (#54).
    /// @throws IllegalStateException if no spread measures the instrument ([PricingTerms#isSpreadMeasured()]).
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has no discount curve, or lacks a
    ///         factor that the cash flows need.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double zSpreadFromPrice(final double price) {
        requireFinite(price, "price");
        requireSpreadMeasured();
        final OnCurve walk = requireCurve();
        if (walk.compiled().getCashflowCount() == 0) {
            throw CashflowCalculations.noCashflowRemains(settleDate, "a z-spread");
        }
        final double presentValue = priceConvention.presentValueFromPrice(price * unit, accruedInterest);
        return walk.compiled().solve(walk.discounting(), "z-spread", presentValue, spreadConfig, spreadMethod,
                scratch());
    }

    /// The key of the yield's compile step.
    CompileKey yieldKey() {
        return yieldKey;
    }

    /// The key of the z-spread's compile step, or `null` without a curve.
    @Nullable CompileKey spreadKey() {
        return spreadKey;
    }

    /// Refuses a yield or a spread of an instrument that has none ([PricingTerms#isSpreadMeasured()]).
    private void requireSpreadMeasured() {
        if (!spreadMeasured) {
            throw new IllegalStateException("the instrument pays and receives, so no one yield or spread gives its"
                    + " price");
        }
    }

    private double requireReferenceRate() {
        requireSpreadMeasured();
        if (Double.isNaN(referenceRate)) {
            throw new IllegalStateException("the instrument is not quoted on a discount margin: its terms have no"
                    + " view with a reference rate");
        }
        return referenceRate;
    }

    private CompiledYield requireYield() {
        requireSpreadMeasured();
        final CompiledYield prepared = compiledYield;
        if (prepared == null) {
            throw new IllegalStateException("the instrument's terms have no yield basis");
        }
        return prepared;
    }

    private OnCurve requireCurve() {
        final OnCurve made = onCurve;
        if (made != null) {
            return made;
        }
        final ZeroRateCurve found = curve;
        if (found == null) {
            // A new exception for each call, from the lookup itself.
            scenario.requireFactor(curveSymbol);
            throw new IllegalStateException("the scenario has no factor " + curveSymbol);
        }
        final CompiledCashflows compiled = spreadWalk.get();
        final OnCurve walk = new OnCurve(compiled, compiled.curveDiscounting(found));
        onCurve = walk;
        return walk;
    }

    /// The z-spread's compiled walk, and the curve's discounting of it.
    private record OnCurve(CompiledCashflows compiled, Discounting discounting) {
    }

    /// The thread's scratch, or a new one where a solve on this thread holds it already: the walk runs a caller's
    /// code, which may start another solve.
    private static Scratch scratch() {
        final Scratch scratch = SCRATCH.get();
        return scratch.isInUse() ? new Scratch() : scratch;
    }

    /// Refuses a yield or spread at which a perpetual instrument has no finite value. The value of one that ends is
    /// given whatever it is.
    private static void requireFiniteTail(final CompiledCashflows compiled, final double presentValue,
            final double value, final String name) {
        if (!Double.isFinite(presentValue) && compiled.isPerpetual()) {
            throw new IllegalArgumentException(name + ": a perpetual instrument has no finite value at " + value);
        }
    }

    private static void requireFinite(final double value, final String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite: " + value);
        }
    }
}
