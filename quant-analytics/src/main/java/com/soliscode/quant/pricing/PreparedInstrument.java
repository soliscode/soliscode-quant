/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.calc.CompiledCashflows.Scratch;
import com.soliscode.quant.calc.CompiledYield;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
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
/// read and its cash flows compiled once, by [PricingEngine#prepare]. Its four methods each take a `double` and give
/// one, with `double` arithmetic over the compiled arrays only: no automatic differentiation, no boxing, and, for a
/// bond without options, no allocation once the thread has made its first call (R-38).
///
/// - The yield's methods run on the compiled walk of the terms, with their discount-to function and time measure:
///   F-006's one calculation, which `calc`'s yield methods run too.
/// - The z-spread's run on the walk to payment dates, discounted on the curve the instrument's market names
///   (`Market.getDiscountCurveSymbol()`, R-09) in the context's scenario.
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
    private final @Nullable CompiledYield compiledYield;
    private final SolverConfig yieldConfig;
    private final SolverMethod yieldMethod;
    private final boolean boundClosedForm;
    private final CompiledCashflows spreadCompiled;
    private final Symbol<ZeroRateCurve> curveSymbol;
    private final @Nullable ZeroRateCurve curve;
    // The curve's discounting, made at the first z-spread call, so that a curve the yield does not need (one that
    // does not reach the last cash flow, say) fails no call but the z-spread's. A benign race: each thread that makes
    // it makes the same immutable value.
    private volatile @Nullable Discounting spreadDiscounting;
    private final SolverConfig spreadConfig;
    private final SolverMethod spreadMethod;
    private final CompileKey yieldKey;
    private final @Nullable CompileKey spreadKey;

    PreparedInstrument(final Priceable instrument, final LocalDate tradeDate, final LocalDate settleDateArg,
            final PricingContext context) {
        final PricingTerms terms = instrument.getPricingTerms();
        final OptionConvention convention = terms.getDefaultOptionConvention();
        this.settleDate = settleDateArg;
        this.scenario = context.getScenario();
        this.priceConvention = terms.getPriceConvention();
        this.accruedInterest = terms.accruedInterest(settleDateArg, scenario);

        final Optional<InterestRateBasis> basis = terms.getYieldBasis();
        this.compiledYield = basis.map(b -> compileYield(terms, b, tradeDate, convention)).orElse(null);
        final Optional<SolverConfig> givenYield = context.getYieldSolverConfig();
        this.yieldConfig = givenYield.orElse(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
        this.yieldMethod = yieldConfig.getMethod().orElse(SolverMethod.NEWTON_BISECTION);
        this.boundClosedForm = givenYield.isPresent();

        this.curveSymbol = instrument.getMarket().getDiscountCurveSymbol();
        final @Nullable ZeroRateCurve found = scenario.getFactor(curveSymbol);
        this.curve = found;
        // The primitive path reports no life, so the z-spread's is measured on a day count that refuses no dates,
        // and the curve is asked nothing until the first z-spread call.
        this.spreadCompiled = CompiledCashflows.compile(terms.getCashflows(), tradeDate, settleDateArg,
                terms.getOptions(), convention, scenario, Cashflow::getDate, List.of(), DayCounts.ACTUAL_365_FIXED);
        this.spreadConfig = context.getZSpreadSolverConfig().orElse(BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
        this.spreadMethod = spreadConfig.getMethod().orElse(SolverMethod.NEWTON_BISECTION);

        final IdentityKey instrumentKey = new IdentityKey(instrument);
        // The options read the scenario too (an exercise test, an exercise's cash flow).
        final @Nullable IdentityKey scenarioKey = terms.isScenarioDependent() || !terms.getOptions().isEmpty()
                ? new IdentityKey(scenario) : null;
        this.yieldKey = new CompileKey(CompileKey.Form.YIELD, instrumentKey, tradeDate, settleDateArg, convention,
                basis.orElse(null), scenarioKey);
        this.spreadKey = found == null ? null : new CompileKey(CompileKey.Form.Z_SPREAD, instrumentKey, tradeDate,
                settleDateArg, convention, new IdentityKey(found), scenarioKey);
    }

    /// The yield's compiled walk: the terms' time measure mapped onto `calc`'s plain inputs.
    private CompiledYield compileYield(final PricingTerms terms, final InterestRateBasis basis,
            final LocalDate tradeDate, final OptionConvention convention) {
        final InterestRateBasis finalBasis = basis.getFinalPeriodBasis().orElse(basis);
        final CashflowSchedule cashflows = terms.getCashflows();
        if (terms.getTimeMeasure() instanceof TimeMeasure.DiscountBond discount) {
            // The builder of the terms checked that the schedule is one principal payment.
            final PrincipalPayment redemption = (PrincipalPayment) cashflows.get(0);
            final LocalDate discounted = terms.getDiscountTo().apply(redemption);
            final double notional = cashflows.getOriginalNotional();
            // What the redemption pays: the notional at par, as a zero's is.
            final double amount = redemption.getCashAmount(scenario, notional);
            final CompiledCashflows compiled = CompiledCashflows.compileDiscountBond(redemption.getScheduledDate(),
                    redemption.getDate(), discounted, notional, amount, tradeDate, settleDate,
                    discount.getPeriodDates(), terms.getOptions(), convention, basis.getDayCount(), scenario);
            return CompiledYield.discountBond(compiled, redemption.getScheduledDate(), discounted, amount, basis,
                    finalBasis);
        }
        final CompiledCashflows compiled = CompiledCashflows.compile(cashflows, tradeDate, settleDate,
                terms.getOptions(), convention, scenario, terms.getDiscountTo(),
                terms.getTimeMeasure().getPeriodDates(), basis.getDayCount());
        return CompiledYield.coupon(compiled, terms.getOptions(), tradeDate, convention, basis, finalBasis);
    }

    /// Returns the price from a yield on the terms' yield basis, with the terms' default option convention.
    ///
    /// @param yieldValue the yield.
    /// @return the price, by the terms' price convention.
    /// @throws IllegalArgumentException naming `yield` if it is not finite.
    /// @throws IllegalStateException if the terms have no yield basis.
    public double priceFromYield(final double yieldValue) {
        requireFinite(yieldValue, "yield");
        final double presentValue = requireYield().presentValue(yieldValue);
        return priceConvention.priceFromPresentValue(presentValue, accruedInterest);
    }

    /// Returns the yield on the terms' yield basis that gives a price.
    ///
    /// @param price the price, by the terms' price convention.
    /// @return the yield.
    /// @throws IllegalArgumentException naming `price` if it is not finite, or if no cash flow remains (#54).
    /// @throws IllegalStateException if the terms have no yield basis.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double yieldFromPrice(final double price) {
        requireFinite(price, "price");
        final CompiledYield prepared = requireYield();
        final double presentValue = priceConvention.presentValueFromPrice(price, accruedInterest);
        return prepared.yieldFromPresentValue(presentValue, yieldConfig, yieldMethod, boundClosedForm, scratch());
    }

    /// Returns the price from a z-spread over the discount curve's zero rates.
    ///
    /// @param spread the z-spread.
    /// @return the price, by the terms' price convention.
    /// @throws IllegalArgumentException naming `spread` if it is not finite.
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has no discount curve.
    public double priceFromZSpread(final double spread) {
        requireFinite(spread, "spread");
        final double presentValue = spreadCompiled.presentValue(requireCurve(), spread);
        return priceConvention.priceFromPresentValue(presentValue, accruedInterest);
    }

    /// Returns the z-spread over the discount curve's zero rates that gives a price.
    ///
    /// @param price the price, by the terms' price convention.
    /// @return the z-spread.
    /// @throws IllegalArgumentException naming `price` if it is not finite, or if no cash flow remains (#54).
    /// @throws com.soliscode.quant.model.MissingFactorException if the scenario has no discount curve.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double zSpreadFromPrice(final double price) {
        requireFinite(price, "price");
        final Discounting discounting = requireCurve();
        if (spreadCompiled.getCashflowCount() == 0) {
            throw CashflowCalculations.noCashflowRemains(settleDate, "a z-spread");
        }
        final double presentValue = priceConvention.presentValueFromPrice(price, accruedInterest);
        return spreadCompiled.solve(discounting, "z-spread", presentValue, spreadConfig, spreadMethod, scratch());
    }

    /// The key of the yield's compile step.
    CompileKey yieldKey() {
        return yieldKey;
    }

    /// The key of the z-spread's compile step, or `null` without a curve.
    @Nullable CompileKey spreadKey() {
        return spreadKey;
    }

    private CompiledYield requireYield() {
        final CompiledYield prepared = compiledYield;
        if (prepared == null) {
            throw new IllegalStateException("the instrument's terms have no yield basis");
        }
        return prepared;
    }

    private Discounting requireCurve() {
        final Discounting made = spreadDiscounting;
        if (made != null) {
            return made;
        }
        final ZeroRateCurve onCurve = curve;
        if (onCurve == null) {
            // A new exception for each call, from the lookup itself.
            scenario.requireFactor(curveSymbol);
            throw new IllegalStateException("the scenario has no factor " + curveSymbol);
        }
        final Discounting discounting = spreadCompiled.curveDiscounting(onCurve);
        spreadDiscounting = discounting;
        return discounting;
    }

    /// The thread's scratch, or a new one where a solve on this thread holds it already: the walk runs a caller's
    /// code, which may start another solve.
    private static Scratch scratch() {
        final Scratch scratch = SCRATCH.get();
        return scratch.isInUse() ? new Scratch() : scratch;
    }

    private static void requireFinite(final double value, final String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite: " + value);
        }
    }
}
