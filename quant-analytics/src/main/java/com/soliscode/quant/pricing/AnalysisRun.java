/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.calc.CompiledCashflows.Discounting;
import com.soliscode.quant.calc.CompiledCashflows.Scratch;
import com.soliscode.quant.calc.CompiledYield;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.math.BrentRootSolver;
import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.CurveShiftable;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.LatticeCalibrationException;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.pricing.Measure.DateMeasure;
import com.soliscode.quant.pricing.Measure.KeyRateMeasure;
import com.soliscode.quant.pricing.Measure.RedemptionDateMeasure;
import com.soliscode.quant.pricing.Measure.RedemptionPriceMeasure;
import com.soliscode.quant.pricing.Measure.ValueMeasure;
import com.soliscode.quant.pricing.Measure.YieldMeasure;
import com.soliscode.quant.pricing.Measure.YieldRiskMeasure;
import com.soliscode.quant.rate.InterestRateBasis;

/// One [PricingEngine#analyze] call (F-001 design sections 5 and 19.6). Each step is computed once, when the first
/// measure that needs it asks, and kept with its value or its error; the measures are taken in a fixed order. Every
/// step is a pure function of its inputs, so neither the order nor the cache changes a value (R-32, R-40).
///
/// A run is used once, on one thread.
final class AnalysisRun {

    private static final DSFactory SECOND_ORDER = new DSFactory(1, 2);
    private static final double DV01_SHIFT = 0.0001;
    // The rounding an effective convexity's second difference must exceed, in ulps of the largest value (21.5).
    private static final double SECOND_DIFFERENCE_ULPS = 64.0;
    // The lattice OAS's start, calc's INITIAL_OAS_GUESS (design section 20.4).
    private static final double LATTICE_START = 0.0;
    // How far below the lowest yield at which a perpetual has a value its sign there is asked.
    private static final double BELOW_LOWEST = 1e-6;
    // A par rate that is solved for (F-002 design section 8.2): its settings, where the solve starts, and the original
    // notional that the accuracy on the value is for.
    private static final SolverConfig PAR_RATE_SOLVER_CONFIG = new SolverConfig(SolverMethod.BRENT, 1e-12, 1e-10, 100,
            -0.10, 0.20);
    private static final double PAR_RATE_START = 0.03;
    private static final double PAR_RATE_NOTIONAL = 100.0;

    private final PricingContext context;
    private final Priceable instrument;
    private final PricingTerms terms;
    private final Quote quote;
    private final LocalDate tradeDate;
    private final LocalDate settleDate;
    private final Scenario scenario;
    private final OptionConvention convention;
    private final ValuationModel model;
    private final PricingCache cache;
    private final IdentityKey instrumentKey;
    private final @Nullable IdentityKey scenarioKey;
    private final @Nullable IdentityKey yieldScenarioKey;
    private final PriceConvention priceConvention;

    private final Step<Double> accrued;
    // The terms' view of the quote, asked once, when a measure first needs it (F-002 design section 5).
    private final Step<YieldFlows> yieldView;
    // The quote's present value, forced for every measure, and its price, which only PRICE and PRICE_TO_WORST read
    // (design section 22.11): a present value from a yield, spread, z-spread or OAS quote reads no accrued interest,
    // but from a yield or spread quote with a yield view, whose clean price is turned into money.
    private final Step<Double> quotePresentValue;
    private final Step<Double> quotePrice;
    private final Step<ResolvedCurve> resolvedCurve;
    private final Step<CurveStep> curveStep;
    private final Step<SpreadSolve> zSpread;
    private final Step<ModelValuation> valuation;
    private final Step<SpreadSolve> modelSpread;
    // The bumps (design section 21.5): V0, and each pair of values (V+, V-) at the held spread.
    private final Step<Double> unbumped;
    private final Step<double[]> parallelBump;
    private final Step<double[]> dv01Bump;
    private final Step<KeyRateDv01s> keyRateBumps;
    private final Step<Vega> volatilityBump;
    private final Map<BasisKey, Step<YieldSolve>> yields = new HashMap<>();
    private final Map<BasisKey, Step<YieldSolve>> worsts = new HashMap<>();
    // The to-worst walks of this call, per basis, which YIELD_TO_WORST and PRICE_TO_WORST share (R-36).
    private final Map<BasisKey, Step<List<CompiledYield>>> worstWalks = new HashMap<>();
    // The yield's compiled walks of this call, per basis, so that a call compiles each once whatever its cache.
    private final Map<BasisKey, CompiledYield> compiledYields = new HashMap<>();
    private @Nullable FactorPath<Double> usedVolatility;
    // The held lattice's curve, which the analysis reports where no step read the scenario's.
    private @Nullable ZeroRateCurve latticeCurve;
    // What the model was prepared from, which a shift of cash flows that move with the curve starts from.
    private @Nullable ValuationRequest modelRequest;

    AnalysisRun(final PricingContext contextArg, final Priceable instrumentArg, final Quote quoteArg) {
        this.context = contextArg;
        this.instrument = instrumentArg;
        this.terms = instrumentArg.getPricingTerms();
        this.quote = quoteArg;
        this.tradeDate = quoteArg.getTradeDate();
        this.settleDate = quoteArg.getSettleDate();
        this.scenario = contextArg.getScenario();
        this.convention = contextArg.getOptionConvention().orElse(terms.getDefaultOptionConvention());
        this.model = contextArg.getModel();
        this.cache = contextArg.getCache();
        this.instrumentKey = new IdentityKey(instrumentArg);
        // The options read the scenario too (an exercise test, an exercise's cash flow).
        this.scenarioKey = terms.isScenarioDependent() || !terms.getOptions().isEmpty()
                ? new IdentityKey(scenario) : null;
        // A view reads the scenario, whatever the terms say of their own cash flows.
        this.yieldScenarioKey = terms.getYieldView().isPresent() ? new IdentityKey(scenario) : scenarioKey;
        this.priceConvention = terms.getPriceConvention();
        this.accrued = new Step<>(() -> terms.accruedInterest(settleDate, scenario));
        this.yieldView = new Step<>(() -> terms.getYieldView().orElseThrow().at(settleDate, scenario));
        this.quotePresentValue = new Step<>(this::convert);
        this.quotePrice = new Step<>(this::priceOfQuote);
        this.resolvedCurve = new Step<>(this::resolveCurve);
        this.curveStep = new Step<>(this::compileOnCurve);
        this.zSpread = new Step<>(this::solveZSpread);
        this.valuation = new Step<>(this::prepareModel);
        // Where no spread measures the value, the bumps hold none: the value on the curves, whatever the quote.
        this.modelSpread = new Step<>(() -> terms.isSpreadMeasured() ? solveModelSpread()
                : SpreadSolve.onModel(0.0, valuation.get(), false));
        final Bumps bumps = contextArg.getBumps();
        this.unbumped = new Step<>(() -> valuation.get().presentValue(heldSpread()));
        this.parallelBump = new Step<>(() -> bumpPair(CurveShift.parallel(bumps.getParallelShift()),
                CurveShift.parallel(-bumps.getParallelShift())));
        this.dv01Bump = new Step<>(() -> bumpPair(CurveShift.parallel(bumps.getDv01Shift()),
                CurveShift.parallel(-bumps.getDv01Shift())));
        this.keyRateBumps = new Step<>(() -> keyRates(bumps));
        this.volatilityBump = new Step<>(() -> vega(bumps.getVolatilityShift()));
    }

    /// Runs the call for the measures asked for.
    Analysis run(final Set<? extends Measure<?>> measures) {
        final List<Measure<?>> ordered = new ArrayList<>(measures);
        ordered.sort(Comparator.comparingInt(AnalysisRun::rank));
        final Map<Measure<?>, MeasureResult<?>> computed = new HashMap<>();
        final Map<Measure<?>, Set<MeasureNote>> notes = new HashMap<>();
        for (final Measure<?> measure : ordered) {
            final Set<MeasureNote> measureNotes = EnumSet.noneOf(MeasureNote.class);
            computed.put(measure, compute(measure, measureNotes));
            if (!measureNotes.isEmpty()) {
                notes.put(measure, measureNotes);
            }
        }
        // The results in the order asked.
        final Map<Measure<?>, MeasureResult<?>> results = new LinkedHashMap<>();
        for (final Measure<?> measure : measures) {
            results.put(measure, Objects.requireNonNull(computed.get(measure), "result"));
        }
        final ResolvedCurve curve = resolvedCurve.valueIfDone();
        return new Analysis(instrument.getCurrency(), tradeDate, settleDate, model.getName(),
                curve == null ? latticeCurve : curve.curve(), usedVolatility, results, notes);
    }

    /// The order of section 7's table, which the steps follow.
    private static int rank(final Measure<?> measure) {
        return switch (measure) {
            case ValueMeasure value -> rank(value.kind());
            case YieldMeasure yield -> yield.kind() == YieldKind.CONVENTION ? 3 : 6;
            case RedemptionDateMeasure date -> date.kind() == YieldKind.CONVENTION ? 4 : 7;
            case RedemptionPriceMeasure price -> price.kind() == YieldKind.CONVENTION ? 5 : 8;
            case DateMeasure date -> 10;
            case YieldRiskMeasure risk -> 12;
            case KeyRateMeasure keyRate -> 16;
        };
    }

    private static int rank(final ValueMeasure.ValueKind kind) {
        return switch (kind) {
            case PRICE -> 0;
            case PRICE_TO_WORST -> 8;
            case DISCOUNT_MARGIN -> 4;
            case PRESENT_VALUE -> 1;
            case ACCRUED -> 2;
            case Z_SPREAD -> 9;
            case OAS -> 11;
            case Z_SPREAD_DURATION, Z_SPREAD_CONVEXITY -> 13;
            case OAS_DURATION, OAS_CONVEXITY -> 14;
            case EFFECTIVE_DURATION, EFFECTIVE_CONVEXITY, EFFECTIVE_DV01 -> 15;
            case VEGA -> 17;
            case PAR_RATE -> 19;
            case AVERAGE_LIFE, MAXIMUM_LIFE -> 18;
        };
    }

    private MeasureResult<?> compute(final Measure<?> measure, final Set<MeasureNote> notes) {
        try {
            notApplicable(measure);
            if (measure.equals(Measures.PRICE_TO_WORST)
                    && (quote instanceof YieldQuote || quote instanceof SpreadQuote)) {
                // The price to worst of a yield prices the forced redemptions alone, not the convention's walk, as
                // calc's price to worst did (design section 22.11): only the quote's own value is checked.
                mapped(this::requireFiniteQuote);
            } else {
                // If the quote cannot be converted to a present value, that is every measure's error.
                quotePresentValue.get();
            }
            return new MeasureResult.Value<>(requireFinite(mapped(() -> value(measure, notes))));
        } catch (final StepFailure failure) {
            return new MeasureResult.Failure<>(failure.kind, measure.getName() + ": " + failure.getMessage(),
                    failure.getCause());
        }
    }

    /// A measure's value, refused where it is a number that is not finite: a caller's accrued interest of NaN under
    /// a dirty price, say, which the conversion does not read (Codex's code review).
    private static Object requireFinite(final Object value) {
        if (value instanceof Double number && !Double.isFinite(number)) {
            throw new StepFailure(MeasureErrorKind.INVALID_INPUT, "the value is not finite: " + number, null);
        }
        return value;
    }

    /// A measure's last part, made after its steps (an analysis, derivatives, a model's sensitivity or lives), with
    /// the exceptions of design section 15 mapped as a step maps them, so that they too fail the measure alone.
    private static <T> T mapped(final Supplier<T> part) {
        try {
            return part.get();
        } catch (final StepFailure failure) {
            throw failure;
        } catch (final MissingFactorException e) {
            throw StepFailure.of(MeasureErrorKind.MISSING_DATA, e);
        } catch (final SolverException e) {
            throw StepFailure.of(MeasureErrorKind.NOT_CONVERGED, e);
        } catch (final LatticeCalibrationException e) {
            throw StepFailure.of(MeasureErrorKind.CALIBRATION_FAILED, e);
        } catch (final IllegalArgumentException e) {
            throw StepFailure.of(MeasureErrorKind.INVALID_INPUT, e);
        }
    }

    /// The measures not applicable to these terms or this model, decided before any step (design section 15).
    private void notApplicable(final Measure<?> measure) {
        if (!terms.isSpreadMeasured()) {
            requireNoSpread(measure);
        }
        switch (measure) {
            case YieldMeasure yield -> basis(yield.basis());
            case RedemptionDateMeasure date -> basis(date.basis());
            case RedemptionPriceMeasure price -> basis(price.basis());
            case YieldRiskMeasure risk -> basis(risk.basis());
            case ValueMeasure value -> notApplicable(value.kind());
            case KeyRateMeasure keyRate -> {
                requireModelApplies();
                requireShiftableCashflows();
            }
            case DateMeasure date -> {
                // A z-spread's date is applicable to every instrument.
            }
        }
    }

    private void notApplicable(final ValueMeasure.ValueKind kind) {
        switch (kind) {
            case OAS, OAS_DURATION, OAS_CONVEXITY -> requireModelApplies();
            case PAR_RATE -> {
                if (terms.getParRateCashflows().isEmpty()) {
                    throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the instrument has no par rate", null);
                }
            }
            case AVERAGE_LIFE, MAXIMUM_LIFE -> {
                if (!terms.isNotionalRepaid()) {
                    throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                            "an instrument that does not repay its notional has no life", null);
                }
            }
            case DISCOUNT_MARGIN -> {
                basis(null);
                referenceRate();
            }
            case EFFECTIVE_DURATION, EFFECTIVE_CONVEXITY, EFFECTIVE_DV01 -> {
                requireModelApplies();
                requireShiftableCashflows();
            }
            case VEGA -> {
                requireModelApplies();
                if (!model.hasVolatility()) {
                    throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the model " + model.getName()
                            + " has no volatility", null);
                }
                if (terms.getPerpetualTail().isPresent() && !model.valuesPerpetualTail()) {
                    throw noTail();
                }
            }
            default -> {
                // The other measures need neither the model's options nor a bump.
            }
        }
    }

    /// Refuses a measure that is a yield or a spread, or is found from one, for an instrument that neither measures: a
    /// value of payments both made and received can have none, or several (F-002 design section 8.2).
    private void requireNoSpread(final Measure<?> measure) {
        final boolean spread = quote instanceof YieldQuote || quote instanceof SpreadQuote || switch (measure) {
            case ValueMeasure value -> switch (value.kind()) {
                case PRICE_TO_WORST, DISCOUNT_MARGIN, Z_SPREAD, Z_SPREAD_DURATION, Z_SPREAD_CONVEXITY, OAS,
                        OAS_DURATION, OAS_CONVEXITY -> true;
                case PRICE, PRESENT_VALUE, ACCRUED, PAR_RATE, EFFECTIVE_DURATION, EFFECTIVE_CONVEXITY,
                        EFFECTIVE_DV01, VEGA, AVERAGE_LIFE, MAXIMUM_LIFE -> false;
            };
            case KeyRateMeasure keyRate -> false;
            case YieldMeasure yield -> true;
            case RedemptionDateMeasure date -> true;
            case RedemptionPriceMeasure price -> true;
            case YieldRiskMeasure risk -> true;
            case DateMeasure date -> true;
        };
        if (spread) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the instrument pays and receives, so no one yield"
                    + " or spread gives its value", null);
        }
    }

    /// The curve shifts move the discount curve, and so they need every factor that the cash flows read to move with
    /// it (R-24a; F-002 design section 8.1).
    private void requireShiftableCashflows() {
        if (!movesWithScenario()) {
            return;
        }
        final Set<Symbol<?>> factors = cashflowFactors();
        final List<String> fixed = factors.stream().filter(factor -> {
            // One the scenario does not hold is the value's own error, MISSING_DATA.
            final @Nullable Object path = scenario.getFactor(factor);
            return path != null && !(path instanceof CurveShiftable);
        }).map(Symbol::getKey).toList();
        if (factors.isEmpty() || !fixed.isEmpty()) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the instrument's cash flows depend on the"
                    + " scenario, which a shift of the discount curve does not move (R-24a)"
                    + (fixed.isEmpty() ? "" : ": " + String.join(", ", fixed)), null);
        }
    }

    /// The factors that the cash flows still to come name.
    private Set<Symbol<?>> cashflowFactors() {
        final Set<Symbol<?>> factors = new LinkedHashSet<>();
        for (final Cashflow cashflow : terms.getCashflows()) {
            if (remains(cashflow)) {
                factors.addAll(cashflow.getScenarioSymbols());
            }
        }
        return factors;
    }

    /// Whether what is still to come depends on the scenario. It does not where the terms do for their past cash flows
    /// alone, such as the floating coupons of a bond that is now fixed; terms that say so with no such cash flow are
    /// taken at their word.
    private boolean movesWithScenario() {
        return terms.isScenarioDependent() && (anyRemains(terms.getCashflows(), Cashflow::isUncertain)
                || terms.getCashflows().stream().noneMatch(Cashflow::isUncertain));
    }

    private void requireModelApplies() {
        if (!model.valuesRateDependentOptions() && terms.hasRateDependentOptions(convention)) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the model " + model.getName()
                    + " values no option whose exercise depends on rates, and the instrument has one", null);
        }
        if (terms.getPerpetualTail().isPresent() && !model.valuesPerpetualTail() && !onCurve()) {
            throw noTail();
        }
    }

    private StepFailure noTail() {
        return new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the model " + model.getName()
                + " does not value a perpetual instrument", null);
    }

    /// An analysis whose redemption is asked for, refused where a perpetual instrument has none.
    private static PVAnalysis<Double> redeemed(final PVAnalysis<Double> analysis) {
        if (!analysis.isRedeemed()) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                    "the instrument is perpetual, and no option redeems it", null);
        }
        return analysis;
    }

    /// The measure's basis, else the view's, else the terms'.
    private InterestRateBasis basis(final @Nullable InterestRateBasis given) {
        if (given != null) {
            return given;
        }
        final YieldFlows view = view();
        return (view == null ? terms.getYieldBasis() : view.basis().or(terms::getYieldBasis))
                .orElseThrow(() -> new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                        "the instrument has no yield basis", null));
    }

    /// The terms' view of the quote for the settlement date, or `null` where they have none.
    private @Nullable YieldFlows view() {
        return terms.getYieldView().isEmpty() ? null : yieldView.get();
    }

    /// The money that one unit of the quote is worth: 1 without a view.
    private double unit() {
        final YieldFlows view = view();
        return view == null ? 1.0 : view.unit();
    }

    /// The money accrued interest that turns a price into a present value and back. A dirty price holds it already, so
    /// there it is not asked for, and is 0: one that cannot be found fails only what reports it.
    private double pricedAccrued() {
        return priceConvention == PriceConvention.DIRTY_PRICE ? 0.0 : accrued.get();
    }

    /// The accrued interest that the quote's clean price leaves out: the money's without a view.
    private double quotedAccrued() {
        final YieldFlows view = view();
        return view == null ? pricedAccrued() : view.accruedInterest();
    }

    private Object value(final Measure<?> measure, final Set<MeasureNote> notes) {
        return switch (measure) {
            case ValueMeasure value -> valueOf(value.kind(), notes);
            case DateMeasure date -> redeemed(zSpread(notes).analysis()).getRedemptionDate();
            case YieldMeasure yield -> yieldSolve(yield.kind(), basis(yield.basis()), notes).value();
            case RedemptionDateMeasure date -> redeemed(yieldSolve(date.kind(), basis(date.basis()), notes).analysis())
                    .getRedemptionDate();
            case RedemptionPriceMeasure price -> redeemed(yieldSolve(price.kind(), basis(price.basis()), notes)
                    .analysis()).getRedemptionPrice();
            case KeyRateMeasure keyRate -> {
                modelSpread(notes);
                yield keyRateBumps.get();
            }
            case YieldRiskMeasure risk -> {
                final DerivativeStructure pv = yieldSolve(risk.kind(), basis(risk.basis()), notes).derivatives();
                yield switch (risk.risk()) {
                    // In money: the view's derivatives times its unit.
                    case MODIFIED_DURATION -> duration(unit() * pv.getPartialDerivative(1));
                    case MODIFIED_CONVEXITY -> convexity(unit() * pv.getPartialDerivative(2));
                    case DV01 -> -unit() * pv.getPartialDerivative(1) * DV01_SHIFT;
                };
            }
        };
    }

    private double valueOf(final ValueMeasure.ValueKind kind, final Set<MeasureNote> notes) {
        return switch (kind) {
            case PRICE -> {
                noteQuoted(notes);
                yield quotePrice.get();
            }
            case PRICE_TO_WORST -> {
                noteQuoted(notes);
                yield priceToWorst();
            }
            case PRESENT_VALUE -> {
                noteQuoted(notes);
                yield quotePresentValue.get();
            }
            case ACCRUED -> accrued.get();
            case DISCOUNT_MARGIN -> yieldSolve(YieldKind.CONVENTION, basis(null), notes).value() - referenceRate();
            case PAR_RATE -> parRate(notes);
            case Z_SPREAD -> zSpread(notes).value();
            case Z_SPREAD_DURATION -> duration(zSpread(notes).derivatives().getPartialDerivative(1));
            case Z_SPREAD_CONVEXITY -> convexity(zSpread(notes).derivatives().getPartialDerivative(2));
            case OAS -> modelSpread(notes).value();
            case OAS_DURATION -> duration(modelSpread(notes).sensitivity().getFirstDerivative());
            case OAS_CONVEXITY -> convexity(modelSpread(notes).sensitivity().getSecondDerivative());
            case EFFECTIVE_DURATION, EFFECTIVE_CONVEXITY, EFFECTIVE_DV01, VEGA -> bumped(kind, notes);
            case AVERAGE_LIFE, MAXIMUM_LIFE -> life(kind, lives(notes));
        };
    }

    private static double life(final ValueMeasure.ValueKind kind, final ModelLives lives) {
        return kind == ValueMeasure.ValueKind.AVERAGE_LIFE ? lives.getAverageLife() : lives.getMaximumLife();
    }

    /// The lives (R-24): the model's at its spread; under a model that values no rate-dependent option, for terms
    /// that have one, the z-spread walk's (R-29, section 9), as `DiscountingModel` measures them.
    private ModelLives lives(final Set<MeasureNote> notes) {
        requireRedeemable();
        if (model.valuesRateDependentOptions() || !terms.hasRateDependentOptions(convention)) {
            final SpreadSolve spread = modelSpread(notes);
            try {
                return spread.lives();
            } catch (final UnsupportedOperationException e) {
                throw StepFailure.of(MeasureErrorKind.NOT_APPLICABLE, e);
            }
        }
        final SpreadSolve solve = zSpread(notes);
        final PVAnalysis<Double> analysis = redeemed(solve.analysis());
        final double maximumLife = Math.max(0.0,
                resolvedCurve.get().curve().getDayCount().yearFraction(settleDate, analysis.getRedemptionDate()));
        return new ModelLives(analysis.getAverageLife(), maximumLife);
    }

    /// Refuses the lives of a perpetual instrument with no exercise to come, which nothing redeems at any spread: they
    /// need no curve to say so.
    private void requireRedeemable() {
        if (terms.getPerpetualTail().isPresent()
                && EmbeddedOption.remainingEvaluations(terms.getOptions(), tradeDate, convention).stream()
                        .noneMatch(eval -> eval.getDate().isAfter(settleDate))) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                    "a perpetual instrument that no option redeems has no life", null);
        }
    }

    /// The index that the view's margin is over.
    private double referenceRate() {
        final YieldFlows view = view();
        if (view == null || Double.isNaN(view.referenceRate())) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                    "the instrument is not quoted on a discount margin: its terms have no view with a reference rate",
                    null);
        }
        return view.referenceRate();
    }

    /// The notes of a price or a present value: none where it is the quote itself.
    private void noteQuoted(final Set<MeasureNote> notes) {
        if (quote instanceof PriceQuote) {
            return;
        }
        noteBehind(notes);
    }

    /// The notes of what a yield is solved on: the view's cash flows, and those that the quote's value came from.
    private void noteYield(final Set<MeasureNote> notes) {
        noteLimits(yieldCashflows(), notes);
        noteQuoted(notes);
    }

    /// The notes of the quote's own value: a yield's is on the view's cash flows, and a spread's on the terms'.
    private void noteBehind(final Set<MeasureNote> notes) {
        if (quotedYield() != null) {
            noteLimits(yieldCashflows(), notes);
        } else {
            noteSolved(notes);
        }
    }

    /// The cash flows that a yield discounts.
    private CashflowSchedule yieldCashflows() {
        final YieldFlows view = view();
        return view == null ? terms.getCashflows() : view.cashflows();
    }

    /// The notes of what is found on the cash flows from the quote: a model's value is behind it where the quote is an
    /// OAS.
    private void noteSolved(final Set<MeasureNote> notes) {
        noteLimits(notes);
        if (quote instanceof OASQuote) {
            noteProjected(notes);
        }
    }

    private void noteLimits(final Set<MeasureNote> notes) {
        noteLimits(terms.getCashflows(), notes);
    }

    private void noteLimits(final CashflowSchedule cashflows, final Set<MeasureNote> notes) {
        if (anyRemains(cashflows, Cashflow::isLimited)) {
            notes.add(MeasureNote.INTRINSIC_LIMITS);
        }
    }

    private void noteProjected(final Set<MeasureNote> notes) {
        if (onLattice() && anyRemains(terms.getCashflows(),
                cashflow -> cashflow.isInterest() && cashflow.isUncertain())) {
            notes.add(MeasureNote.PROJECTED_COUPONS);
        }
    }

    /// Whether the buyer receives a cash flow.
    private boolean remains(final Cashflow cashflow) {
        return cashflow.isPending(settleDate, false);
    }

    private boolean anyRemains(final CashflowSchedule cashflows, final Predicate<Cashflow> test) {
        for (final Cashflow cashflow : cashflows) {
            if (remains(cashflow) && test.test(cashflow)) {
                return true;
            }
        }
        return false;
    }

    /// −(1/PV)·dPV/dx, PV the present value from the quote (design section 19.6, step 9).
    private double duration(final double first) {
        return -first / normalizer();
    }

    /// (1/PV)·d²PV/dx².
    private double convexity(final double second) {
        return second / normalizer();
    }

    /// The present value a duration or convexity divides by, refused where it is zero.
    private double normalizer() {
        final double presentValue = quotePresentValue.get();
        if (presentValue == 0.0) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                    "a duration or convexity has no meaning at a present value of zero", null);
        }
        return presentValue;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Bump and revalue (design section 21.5)
    // ----------------------------------------------------------------------------------------------------------------

    /// A bump measure: the model's spread held, the model revalued recalibrated to each shift.
    private double bumped(final ValueMeasure.ValueKind kind, final Set<MeasureNote> notes) {
        modelSpread(notes);
        final double shift = context.getBumps().getParallelShift();
        return switch (kind) {
            // A value of zero decides first, before any bump, that the measure has no meaning (NOT_APPLICABLE). The
            // divisions are taken one at a time, so that no intermediate product overflows where the result does not.
            case EFFECTIVE_DURATION -> {
                final double base = effectiveBase();
                final double[] pair = parallelBump.get();
                yield (pair[1] - pair[0]) / base / 2.0 / shift;
            }
            case EFFECTIVE_CONVEXITY -> {
                final double base = effectiveBase();
                final double[] pair = parallelBump.get();
                yield resolvedSecondDifference(pair[0], pair[1], base, shift) / shift / shift;
            }
            case EFFECTIVE_DV01 -> {
                final double[] pair = dv01Bump.get();
                yield (pair[1] - pair[0]) / 2.0;
            }
            case VEGA -> {
                final Vega vega = volatilityBump.get();
                if (vega.forward()) {
                    notes.add(MeasureNote.FORWARD_DIFFERENCE);
                }
                yield vega.value();
            }
            default -> throw new IllegalStateException("not a bump measure: " + kind);
        };
    }

    /// (V+ + V- - 2·V0)/V0, refused where it is within the rounding of the three values: a parallel shift so small that
    /// the second-order change is lost to rounding would give a convexity of noise, 0 say, and not a typed error (the
    /// user's decision on #73). The bound, 64 ulps of the largest value, is far above the rounding of a few sums and
    /// far below the change at the default shift (about V·C·Δ², some 7e8 times the bound for V of 100 and a
    /// convexity of 1).
    /// It detects a total loss of the second difference, not a partial one. A value that is not finite is left to
    /// step 9's refusal.
    private static double resolvedSecondDifference(final double up, final double down, final double base,
            final double shift) {
        // As two differences from V0, each relative to it, so that no sum overflows where the values are finite.
        final double difference = (up - base) / base + (down - base) / base;
        if (!Double.isFinite(up) || !Double.isFinite(down) || !Double.isFinite(base)) {
            return difference;
        }
        // The rounding of the values, relative to V0 as the difference is.
        final double rounding = SECOND_DIFFERENCE_ULPS
                * Math.ulp(Math.max(Math.abs(base), Math.max(Math.abs(up), Math.abs(down)))) / Math.abs(base);
        if (!(Math.abs(difference) > rounding)) {
            throw new StepFailure(MeasureErrorKind.INVALID_INPUT, "the parallel shift (Bumps parallelShift " + shift
                    + ") does not resolve the convexity: (V+ + V- - 2·V0)/V0 is " + difference + ", within the values'"
                    + " rounding, " + rounding + " (the shift is too small, or the value has no curvature)", null);
        }
        return difference;
    }

    /// V0, which the effective duration and convexity divide by, refused where it is zero, as the durations are.
    private double effectiveBase() {
        final double base = unbumped.get();
        if (base == 0.0) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                    "an effective duration or convexity has no meaning at a value of zero", null);
        }
        return base;
    }

    /// The model's spread of step 8, which the bumps hold.
    private double heldSpread() {
        return modelSpread.get().value();
    }

    /// The values (V+, V-) at the held spread, the model recalibrated to the curve shifted up and down.
    private double[] bumpPair(final CurveShift up, final CurveShift down) {
        return new double[] {onCurve(up), onCurve(down)};
    }

    /// The value at the held spread, the model recalibrated to the curve shifted.
    private double onCurve(final CurveShift shift) {
        final ModelValuation shifted;
        try {
            final ModelValuation unshifted = valuation.get();
            shifted = movesWithScenario()
                    ? model.prepareShifted(shiftedRequest(shift), unshifted, shift) : unshifted.withCurveShift(shift);
        } catch (final UnsupportedOperationException e) {
            throw StepFailure.of(MeasureErrorKind.NOT_APPLICABLE, e);
        }
        return shifted.presentValue(heldSpread());
    }

    /// Each key tenor's (V- - V+)/2 for its triangle of ±δ, in tenor order (R-21).
    private KeyRateDv01s keyRates(final Bumps bumps) {
        final double[] tenors = bumps.keyTenors();
        final double size = bumps.getDv01Shift();
        final double[] dv01s = new double[tenors.length];
        for (int i = 0; i < tenors.length; i++) {
            final double up = onCurve(CurveShift.keyRate(tenors, i, size));
            final double down = onCurve(CurveShift.keyRate(tenors, i, -size));
            dv01s[i] = (down - up) / 2.0;
            // A key rate's value that is not finite is refused, as step 9 refuses a measure's (design section 21.5).
            if (!Double.isFinite(dv01s[i])) {
                throw new StepFailure(MeasureErrorKind.INVALID_INPUT, "the DV01 at the key tenor " + tenors[i]
                        + " is not finite: " + dv01s[i], null);
            }
        }
        return new KeyRateDv01s(tenors, dv01s);
    }

    /// Vega (R-23): the central difference, or the forward one where the shift down leaves the model's domain (D-9).
    private Vega vega(final double shift) {
        final double spread = heldSpread();
        final double up = volatilityShifted(shift).presentValue(spread);
        if (!valuation.get().allowsVolatilityShift(-shift)) {
            return new Vega(up - unbumped.get(), true);
        }
        final double down = volatilityShifted(-shift).presentValue(spread);
        return new Vega((up - down) / 2.0, false);
    }

    /// The valuation recalibrated with its volatility shifted, not applicable where it cannot be.
    private ModelValuation volatilityShifted(final double shift) {
        try {
            return valuation.get().withVolatilityShift(shift);
        } catch (final UnsupportedOperationException e) {
            throw StepFailure.of(MeasureErrorKind.NOT_APPLICABLE, e);
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The price (QuoteToPrice)
    // ----------------------------------------------------------------------------------------------------------------

    /// The one conversion of the quote to a price and a present value (R-02; design section 19.6, steps 3 and 4).
    /// The quote's present value (design section 19.6, steps 3 and 4, as section 22.11 splits them): a price
    /// quote's from its price and the accrued interest; any other quote's from its compiled form or the model at the
    /// quoted variable, with no accrued interest.
    private double convert() {
        requireFiniteQuote();
        if (!terms.isSpreadMeasured() && (quote instanceof ZSpreadQuote || quote instanceof OASQuote)
                && quote.getValue() != 0.0) {
            throw new IllegalArgumentException("quote: the instrument pays and receives, so it is valued at a spread of"
                    + " 0 alone, not " + quote.getValue());
        }
        // An OAS the model cannot value is not applicable whatever the scenario holds, so before anything is read.
        if (quote instanceof OASQuote) {
            requireModelApplies();
        }
        final double value = switch (quote) {
            case PriceQuote priceQuote -> priceConvention.presentValueFromPrice(priceQuote.getValue() * unit(),
                    pricedAccrued());
            case YieldQuote yield -> presentValueFromYield(yield);
            case SpreadQuote spread -> presentValueFromYield(spread.asYieldQuote(scenario));
            case ZSpreadQuote zSpreadQuote -> curve().presentValue(zSpreadQuote.getValue());
            case OASQuote oas -> valuation.get().presentValue(oas.getValue());
            default -> throw new IllegalStateException("a quote of an unknown type: " + quote);
        };
        return finite(value, "present value");
    }

    /// Refuses a quote whose value is not finite, which no measure can be computed from.
    ///
    /// @return the quote's value.
    private double requireFiniteQuote() {
        if (!Double.isFinite(quote.getValue())) {
            throw new IllegalArgumentException("quote: its value must be finite: " + quote.getValue());
        }
        return quote.getValue();
    }

    /// The money present value from a yield: the walk's own without a view, else the view's price in money.
    private double presentValueFromYield(final YieldQuote yield) {
        final double walked = walkedFromYield(yield);
        final YieldFlows view = view();
        return view == null ? walked : priceConvention.presentValueFromPrice(
                priceConvention.priceFromPresentValue(walked, view.accruedInterest()) * view.unit(), pricedAccrued());
    }

    /// The present value of the yield's own walk at a quoted yield.
    private double walkedFromYield(final YieldQuote yield) {
        final InterestRateBasis quoteBasis = yield.getBasis().orElseGet(() -> basis(null));
        // A spread over a benchmark rate that is not finite gives a yield that is not: refused, as a quote's is.
        return compiledYield(quoteBasis).presentValue(finite(yield.getValue(), "yield"));
    }

    /// The present value that a yield is solved for, that of the view's cash flows: the quote's money present value
    /// without a view, else the quote's price with the view's accrued interest.
    private double yieldTarget() {
        final double presentValue = quotePresentValue.get();
        final YieldFlows view = view();
        return view == null ? presentValue
                : finite(priceConvention.presentValueFromPrice(quotePrice.get(), view.accruedInterest()),
                        "present value of the view");
    }

    /// The quote's price: a price quote's own value; with a view, a yield quote's from its walk; any other quote's
    /// from its present value in money and the accrued interest, in the quote's unit.
    private double priceOfQuote() {
        if (quote instanceof PriceQuote priceQuote) {
            return priceQuote.getValue();
        }
        final YieldFlows view = view();
        final YieldQuote quoted = view == null ? null : quotedYield();
        if (view != null && quoted != null) {
            return finite(priceConvention.priceFromPresentValue(walkedFromYield(quoted), view.accruedInterest()),
                    "price");
        }
        return finite(priceConvention.priceFromPresentValue(quotePresentValue.get(), pricedAccrued()) / unit(),
                "price");
    }

    /// A value of the conversion, refused where it is not finite: a finite quote can still give none (a yield far
    /// below -100% whose factor underflows, a price whose accrued interest overflows or is a caller's NaN).
    private double finite(final double value, final String what) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("quote: " + quote.getValue() + " gives no finite " + what + ": "
                    + value);
        }
        return value;
    }

    /// The price to worst (design section 22.11): from a yield or spread quote, the lowest price at the quoted yield
    /// over the redemptions to worst on the quote's basis, which inverts the yield to worst; from any other quote,
    /// its price, which the yield to worst it implies prices back to, so nothing is solved.
    private double priceToWorst() {
        final YieldQuote quoted = quotedYield();
        if (quoted == null) {
            return quotePrice.get();
        }
        // A spread over a benchmark rate that is not finite gives a yield that is not: refused, as a quote's is.
        final double yield = finite(quoted.getValue(), "yield");
        final List<CompiledYield> walks = worstWalks(quoted.getBasis().orElseGet(() -> basis(null)));
        // Nothing left after settlement is worth 0, as calc's price to worst gives it; only a solve refuses it.
        final double sign = notionalSign();
        double lowest = Double.POSITIVE_INFINITY;
        for (final CompiledYield walk : walks) {
            lowest = Math.min(lowest, sign * walk.presentValue(yield));
        }
        return finite(priceConvention.priceFromPresentValue(sign * lowest, quotedAccrued()), "price to worst");
    }

    /// The sign of the notional, which every value has: the lowest value of a negative one is the lowest in size.
    private double notionalSign() {
        return terms.getCashflows().getOriginalNotional() < 0.0 ? -1.0 : 1.0;
    }

    /// The yield the quote carries, and its basis, where it is a yield or a benchmark spread.
    private @Nullable YieldQuote quotedYield() {
        return switch (quote) {
            case YieldQuote yield -> yield;
            case SpreadQuote spread -> spread.asYieldQuote(scenario);
            default -> null;
        };
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The yield and the yield to worst
    // ----------------------------------------------------------------------------------------------------------------

    private YieldSolve yieldSolve(final YieldKind kind, final InterestRateBasis basis, final Set<MeasureNote> notes) {
        final Map<BasisKey, Step<YieldSolve>> steps = kind == YieldKind.CONVENTION ? yields : worsts;
        final Step<YieldSolve> step = steps.computeIfAbsent(BasisKey.of(basis), b -> new Step<>(
                () -> kind == YieldKind.CONVENTION ? solveYield(basis) : solveYieldToWorst(basis)));
        final YieldSolve solve = step.get();
        noteYield(notes);
        if (solve.fellBack()) {
            notes.add(MeasureNote.SOLVER_FALLBACK);
        }
        return solve;
    }

    /// The yield's compiled walk on a basis: this call's, else the cache's, else compiled (R-36).
    private CompiledYield compiledYield(final InterestRateBasis basis) {
        final BasisKey basisKey = BasisKey.of(basis);
        final CompiledYield made = compiledYields.get(basisKey);
        if (made != null) {
            return made;
        }
        final CompileKey key = new CompileKey(CompileKey.Form.YIELD, instrumentKey, tradeDate, settleDate, convention,
                basisKey, yieldScenarioKey);
        final YieldFlows view = view();
        final CompiledYield compiled = cache.get(key, CompiledYield.class, () -> Compiling.yieldWalk(terms, view,
                basis, tradeDate, settleDate, terms.getOptions(), convention, scenario));
        compiledYields.put(basisKey, compiled);
        return compiled;
    }

    /// The yield on a basis, solved as `PreparedInstrument.yieldFromPrice` solves it, or the quote's (R-02).
    private YieldSolve solveYield(final InterestRateBasis basis) {
        final CompiledYield compiled = compiledYield(basis);
        final YieldQuote quoted = quotedYield();
        if (quoted != null && BasisKey.of(basis).equals(BasisKey.of(quoted.getBasis().orElseGet(() -> basis(null))))) {
            return new YieldSolve(quoted.getValue(), compiled, false);
        }
        final SolverConfig config = context.getYieldSolverConfig().orElse(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
        final SolverMethod method = config.getMethod().orElse(SolverMethod.NEWTON_BISECTION);
        final Scratch scratch = new Scratch();
        final double yield = compiled.yieldFromPresentValue(yieldTarget(), config, method,
                context.getYieldSolverConfig().isPresent(), scratch);
        return new YieldSolve(yield, compiled, scratch.fellBack());
    }

    /// The walks of the redemptions to worst on a basis, each compiled as the yield is, once per call (R-36).
    private List<CompiledYield> worstWalks(final InterestRateBasis basis) {
        return worstWalks.computeIfAbsent(BasisKey.of(basis), b -> new Step<>(() -> {
            final List<CompiledYield> walks = new ArrayList<>();
            for (final CashflowYieldToWorstCalculations.Redemption redemption
                    : CashflowYieldToWorstCalculations.redemptionsToWorst(terms.getOptions(), tradeDate, settleDate)) {
                walks.add(Compiling.yieldWalk(terms, view(), basis, tradeDate, settleDate, redemption.options(),
                        redemption.convention(), scenario));
            }
            return List.copyOf(walks);
        })).get();
    }

    /// The yield to worst on a basis (design section 19.6, step 6): over the redemptions to worst, each compiled as
    /// the yield is, the lowest present value solved for the quote's.
    private YieldSolve solveYieldToWorst(final InterestRateBasis basis) {
        final List<CompiledYield> walks = worstWalks(basis);
        final SolverConfig config = context.getYieldToWorstSolverConfig()
                .orElse(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
        final SolverMethod method = config.getMethod().orElse(SolverMethod.NEWTON_BISECTION);
        final double presentValue = yieldTarget();
        if (walks.size() == 1) {
            final Scratch scratch = new Scratch();
            final double yield = walks.get(0).yieldFromPresentValue(presentValue, config, method,
                    context.getYieldToWorstSolverConfig().isPresent(), scratch);
            return new YieldSolve(yield, walks.get(0), scratch.fellBack());
        }
        walks.get(0).requireRemaining();
        final ToWorst function = new ToWorst(walks, presentValue, notionalSign());
        final double min = lowestToWorst(walks, notionalSign(), config);
        boolean fellBack = false;
        double yield = Double.NaN;
        boolean solved = false;
        if (method == SolverMethod.NEWTON_BISECTION && function.hasDerivative()) {
            try {
                yield = NewtonRaphsonWithBisectionSolver.solve("yield to worst", function, config,
                        min, config.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS);
                solved = true;
            } catch (final CompiledCashflows.NoDerivativeException e) {
                fellBack = true;
            }
        } else {
            fellBack = method == SolverMethod.NEWTON_BISECTION;
        }
        if (!solved) {
            yield = BrentRootSolver.solve("yield to worst", function::value, config, min, config.getMaxValue(),
                    BondCalculations.INITIAL_YIELD_GUESS);
        }
        return new YieldSolve(yield, walks.get(function.lowest(yield)), fellBack);
    }

    /// The lower end of a yield to worst's bracket: the configuration's, or where the lowest present value over the
    /// redemptions is not finite there, the first yield above it at which it is.
    ///
    /// A redemption without end is worth plus infinity below its own lowest yield, so another is the lowest there, and
    /// the bracket starts where any has a value. With negative coupons it is worth minus infinity and is the lowest
    /// itself, so the bracket starts above its lowest yield.
    private static double lowestToWorst(final List<CompiledYield> walks, final double sign,
            final SolverConfig config) {
        final double min = config.getMinValue();
        double lowest = Double.POSITIVE_INFINITY;
        double above = Double.NEGATIVE_INFINITY;
        for (final CompiledYield walk : walks) {
            final double own = walk.getCompiled().lowestFinite(walk.getDiscounting(), min);
            lowest = Math.min(lowest, own);
            // Just below its own lowest yield, where its discount factors are finite, as they may not be at the bound.
            if (own > min && sign * walk.presentValue(Math.max(min, own - BELOW_LOWEST)) < 0.0) {
                above = Math.max(above, own);
            }
        }
        lowest = Math.max(lowest, above);
        if (!(lowest < config.getMaxValue())) {
            throw new SolverException(SolverException.Reason.NO_BRACKET, "yield to worst", min,
                    config.getMaxValue(), 0, "a perpetual instrument has no finite value below " + lowest);
        }
        return lowest;
    }

    /// The lowest present value over the redemptions to worst, in size where the notional is negative, less a target;
    /// its derivative is the lowest redemption's, the later on a tie (F-006 D-5).
    private static final class ToWorst implements DifferentiableFunction {

        private final List<CompiledYield> walks;
        private final double target;
        private final double sign;

        ToWorst(final List<CompiledYield> walksArg, final double targetArg, final double signArg) {
            this.walks = walksArg;
            this.target = targetArg;
            this.sign = signArg;
        }

        boolean hasDerivative() {
            return walks.stream().allMatch(walk -> walk.getDiscounting().hasDerivative());
        }

        @Override
        public double value(final double x) {
            double lowest = Double.POSITIVE_INFINITY;
            for (final CompiledYield walk : walks) {
                lowest = Math.min(lowest, sign * walk.presentValue(x));
            }
            return sign * lowest - target;
        }

        @Override
        public double valueAndDerivative(final double x, final double[] slope) {
            final CompiledYield walk = walks.get(lowest(x));
            return walk.getCompiled().presentValue(walk.getDiscounting(), x, slope) - target;
        }

        /// The index of the redemption lowest at a yield, the later on a tie.
        int lowest(final double x) {
            int index = 0;
            double lowest = sign * walks.get(0).presentValue(x);
            for (int i = 1; i < walks.size(); i++) {
                final double value = sign * walks.get(i).presentValue(x);
                if (value <= lowest) {
                    lowest = value;
                    index = i;
                }
            }
            return index;
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The curve, the z-spread and the model
    // ----------------------------------------------------------------------------------------------------------------

    /// The curve of R-09: the quote's own, else the context's, else the quote's market's.
    private ResolvedCurve resolveCurve() {
        final Symbol<ZeroRateCurve> symbol = curveSymbol();
        return new ResolvedCurve(symbol, scenario.requireFactor(symbol));
    }

    /// The curve's symbol (R-09).
    private Symbol<ZeroRateCurve> curveSymbol() {
        return switch (quote) {
            case ZSpreadQuote zSpreadQuote -> zSpreadQuote.getDiscountCurveSymbol();
            case OASQuote oas -> oas.getDiscountCurveSymbol();
            default -> context.getDiscountCurveSymbol().orElse(quote.getMarket().getDiscountCurveSymbol());
        };
    }

    /// The z-spread's compiled walk on the curve, made only when a measure or the discounting model needs it, so that
    /// a caller's model that projects floating coupons itself does not fail on the scenario first.
    private CurveStep compileOnCurve() {
        final ZeroRateCurve curve = resolvedCurve.get().curve();
        final CompileKey key = new CompileKey(CompileKey.Form.Z_SPREAD, instrumentKey, tradeDate, settleDate,
                convention, new IdentityKey(curve), scenarioKey);
        final CompiledCashflows compiled = cache.get(key, CompiledCashflows.class,
                () -> Compiling.spreadWalk(terms, tradeDate, settleDate, convention, scenario, curve.getDayCount()));
        return new CurveStep(curve, compiled, compiled.curveDiscounting(curve));
    }

    private CurveStep curve() {
        return curveStep.get();
    }

    private SpreadSolve zSpread(final Set<MeasureNote> notes) {
        final SpreadSolve solve = zSpread.get();
        noteSolved(notes);
        if (solve.fellBack()) {
            notes.add(MeasureNote.SOLVER_FALLBACK);
        }
        return solve;
    }

    /// The z-spread, solved as `PreparedInstrument.zSpreadFromPrice` solves it, or the quote's (R-02).
    private SpreadSolve solveZSpread() {
        final CurveStep curve = curve();
        if (quote instanceof ZSpreadQuote zSpreadQuote) {
            return SpreadSolve.onCurve(zSpreadQuote.getValue(), curve, false);
        }
        // Under the discounting model, for terms with no rate-dependent option, an OAS quote is a z-spread quote
        // (section 9).
        if (quote instanceof OASQuote oas && onCurve()) {
            return SpreadSolve.onCurve(oas.getValue(), curve, false);
        }
        requireCashflows(curve.compiled(), "a z-spread");
        final SolverConfig config = context.getZSpreadSolverConfig()
                .orElse(BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG);
        final Scratch scratch = new Scratch();
        final double spread = curve.compiled().solve(curve.discounting(), "z-spread", quotePresentValue.get(),
                config, config.getMethod().orElse(SolverMethod.NEWTON_BISECTION), scratch);
        return SpreadSolve.onCurve(spread, curve, scratch.fellBack());
    }

    /// Whether the model values the instrument on the curve, as the discounting model does (design section 20.2):
    /// the discounting model, or the lattice model with [LatticeModel.Scope#RATE_DEPENDENT_OPTIONS], for terms with
    /// no rate-dependent option. Then a quoted z-spread is the model's spread and a quoted OAS the z-spread (D-8), and
    /// the model's spread is solved as the z-spread is. A caller's model whose spread is a z-spread need not value on
    /// the plain curve, so its spread is solved.
    private boolean onCurve() {
        final boolean libraryOnCurve = model == DiscountingModel.INSTANCE || (model instanceof LatticeModel lattice
                && lattice.getScope() == LatticeModel.Scope.RATE_DEPENDENT_OPTIONS);
        return libraryOnCurve && !terms.hasRateDependentOptions(convention);
    }

    /// Whether the model values the instrument on its lattice: the lattice model, not on the curve.
    private boolean onLattice() {
        return model instanceof LatticeModel && !onCurve();
    }

    private void requireCashflows(final CompiledCashflows compiled, final String what) {
        if (compiled.getCashflowCount() == 0) {
            throw CashflowCalculations.noCashflowRemains(settleDate, what);
        }
    }

    /// The model prepared for the instrument (design sections 19.5 and 20.3), on the curve and volatility of R-09.
    private ModelValuation prepareModel() {
        requireModelApplies();
        if (onLattice()) {
            return prepareOnLattice();
        }
        final ResolvedCurve curve = resolvedCurve.get();
        @Nullable FactorPath<Double> volatility = null;
        if (onCurve()) {
            // On the curve the value depends on no volatility: the scenario's is reported where it holds one.
            volatility = model.hasVolatility() ? scenario.getFactor(volatilitySymbol()) : null;
        } else if (model.hasVolatility()) {
            volatility = scenario.requireFactor(volatilitySymbol());
        }
        usedVolatility = volatility;
        final @Nullable RateLattice lattice = onCurve() ? null
                : scenario.getFactor(Symbol.of(curve.symbol().getKey(), RateLattice.class));
        return prepared(new ValuationRequest(terms, tradeDate, settleDate, convention, scenario, curve.curve(),
                volatility, lattice, cache, () -> curve().compiled()));
    }

    private ModelValuation prepared(final ValuationRequest request) {
        modelRequest = request;
        return model.prepare(request);
    }

    /// The model's request after a shift: the curve and every factor of the cash flows shifted, and the cash flows
    /// compiled on them. The options read the shifted scenario too.
    private ValuationRequest shiftedRequest(final CurveShift shift) {
        final ValuationRequest request = Objects.requireNonNull(modelRequest, "modelRequest");
        Scenario shifted = scenario;
        for (final Symbol<?> factor : cashflowFactors()) {
            shifted = withShifted(shifted, factor, shift);
        }
        final Scenario on = shifted;
        final ZeroRateCurve curve = request.getCurve().shifted(shift);
        return request.shifted(curve, on, () -> Compiling.spreadWalk(terms, tradeDate, settleDate, convention, on,
                curve.getDayCount()));
    }

    private static <F> Scenario withShifted(final Scenario scenario, final Symbol<F> symbol, final CurveShift shift) {
        if (!(scenario.requireFactor(symbol) instanceof CurveShiftable shiftable)) {
            throw new UnsupportedOperationException("the factor " + symbol.getKey() + " does not move with the curve");
        }
        final FactorPath<?> moved = shiftable.shifted(shift);
        if (!symbol.getValueClass().isInstance(moved)) {
            throw new UnsupportedOperationException("the factor " + symbol.getKey() + " is not a "
                    + symbol.getValueClass().getSimpleName() + " once it is shifted");
        }
        return scenario.overrideFactor(symbol, symbol.getValueClass().cast(moved));
    }

    /// The lattice model on its lattice (design section 20.3): the lattice the scenario holds under the curve's
    /// lattice symbol, whose curve and volatility then stand in for the scenario's where it holds none, else the
    /// scenario's curve and volatility, which the model builds a lattice on.
    private ModelValuation prepareOnLattice() {
        final Symbol<ZeroRateCurve> curveSymbol = curveSymbol();
        final @Nullable RateLattice lattice = scenario.getFactor(latticeSymbol());
        final ZeroRateCurve curve;
        final FactorPath<Double> volatility;
        if (lattice != null) {
            curve = scenario.hasFactor(curveSymbol) ? resolvedCurve.get().curve() : lattice.getRateCurve();
            latticeCurve = lattice.getRateCurve();
            volatility = lattice.getVolatility();
        } else {
            curve = resolvedCurve.get().curve();
            volatility = scenario.requireFactor(volatilitySymbol());
        }
        usedVolatility = volatility;
        return prepared(new ValuationRequest(terms, tradeDate, settleDate, convention, scenario, curve,
                volatility, lattice, cache, () -> curve().compiled()));
    }

    /// The symbol of a lattice held for the curve: the market's for its own curve, else the curve's key.
    private Symbol<RateLattice> latticeSymbol() {
        final Symbol<ZeroRateCurve> curveSymbol = curveSymbol();
        return curveSymbol.equals(quote.getMarket().getDiscountCurveSymbol())
                ? quote.getMarket().getDiscountLatticeSymbol()
                : Symbol.of(curveSymbol.getKey(), RateLattice.class);
    }

    /// The volatility's symbol (R-09): the quote's own, else the context's, else the quote's market's.
    private Symbol<FactorPath<Double>> volatilitySymbol() {
        return quote instanceof OASQuote oas ? oas.getVolatilitySymbol()
                : context.getVolatilitySymbol().orElse(quote.getMarket().getVolatilitySymbol());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The par rate (F-002 design section 8.2)
    // ----------------------------------------------------------------------------------------------------------------

    /// The rate at which the cash flows are worth nothing on the curve: from two values where they are linear in it,
    /// and otherwise solved for.
    private double parRate(final Set<MeasureNote> notes) {
        noteLimits(notes);
        final ZeroRateCurve curve = parRateCurve();
        final DoubleFunction<CashflowSchedule> atRate = terms.getParRateCashflows().orElseThrow();
        final DoubleUnaryOperator value = rate -> {
            final CompiledCashflows compiled = Compiling.spreadWalk(terms, atRate.apply(rate), tradeDate, settleDate,
                    convention, scenario, curve.getDayCount());
            return compiled.presentValue(compiled.curveDiscounting(curve), 0.0);
        };
        return terms.isParRateLinear() ? linearParRate(value) : solvedParRate(value, notes);
    }

    /// The discount curve, or a held lattice's own where the scenario has no other.
    private ZeroRateCurve parRateCurve() {
        if (onLattice() && !scenario.hasFactor(curveSymbol())) {
            final @Nullable RateLattice lattice = scenario.getFactor(latticeSymbol());
            if (lattice != null) {
                latticeCurve = lattice.getRateCurve();
                return lattice.getRateCurve();
            }
        }
        return resolvedCurve.get().curve();
    }

    private static double linearParRate(final DoubleUnaryOperator value) {
        final double atZero = value.applyAsDouble(0.0);
        final double slope = value.applyAsDouble(1.0) - atZero;
        if (slope == 0.0) {
            throw noParRate();
        }
        return -atZero / slope;
    }

    private double solvedParRate(final DoubleUnaryOperator value, final Set<MeasureNote> notes) {
        final SolverConfig config = context.getParRateSolverConfig().orElse(PAR_RATE_SOLVER_CONFIG);
        final double scale = PAR_RATE_NOTIONAL / Math.abs(terms.getCashflows().getOriginalNotional());
        final DoubleUnaryOperator scaled = rate -> value.applyAsDouble(rate) * scale;
        final double min = config.getMinValue();
        final double max = config.getMaxValue();
        if (scaled.applyAsDouble(min) == 0.0 && scaled.applyAsDouble(max) == 0.0) {
            throw noParRate();
        }
        if (config.getMethod().orElse(SolverMethod.BRENT) != SolverMethod.BRENT) {
            notes.add(MeasureNote.SOLVER_FALLBACK);
        }
        final double start = min < PAR_RATE_START && PAR_RATE_START < max ? PAR_RATE_START : min + (max - min) / 2.0;
        return BrentRootSolver.solve("par rate", scaled, config, start);
    }

    private static StepFailure noParRate() {
        return new StepFailure(MeasureErrorKind.INVALID_INPUT,
                "no one rate is the par rate: the value does not depend on it", null);
    }

    private SpreadSolve modelSpread(final Set<MeasureNote> notes) {
        final SpreadSolve solve = modelSpread.get();
        noteLimits(notes);
        noteProjected(notes);
        if (solve.fellBack()) {
            notes.add(MeasureNote.SOLVER_FALLBACK);
        }
        return solve;
    }

    /// The model's spread (design section 19.6, step 8), or the quote's OAS (R-02).
    private SpreadSolve solveModelSpread() {
        final ModelValuation prepared = valuation.get();
        if (quote instanceof OASQuote oas) {
            return SpreadSolve.onModel(oas.getValue(), prepared, false);
        }
        final boolean zSpreadKind = model.getSpreadKind() == SpreadKind.Z_SPREAD;
        // Under the same condition, a z-spread quote's OAS is the quoted spread (D-8).
        if (quote instanceof ZSpreadQuote zSpreadQuote && onCurve()) {
            return SpreadSolve.onModel(zSpreadQuote.getValue(), prepared, false);
        }
        // On the curve the model values the compiled walk, so it refuses one with nothing left as the z-spread does;
        // on the lattice, as calc's OAS refuses it (#54), since the walk's value is then 0 at every OAS; a caller's
        // model reports its own failure.
        final boolean asZSpread = zSpreadKind || onCurve();
        if (onCurve()) {
            requireCashflows(curve().compiled(), "a model's spread");
        } else if (onLattice() && terms.getCashflows().remaining(settleDate, scenario).isEmpty()) {
            throw CashflowCalculations.noCashflowRemains(settleDate, "an OAS");
        }
        // An OAS on the curve takes the z-spread's settings (R-26).
        final SolverConfig config = context.getModelSpreadSolverConfig().orElseGet(() -> asZSpread
                ? context.getZSpreadSolverConfig().orElse(BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG)
                : BondCalculations.DEFAULT_OAS_SOLVER_CONFIG);
        final SolverMethod method = config.getMethod()
                .orElse(asZSpread ? SolverMethod.NEWTON_BISECTION : SolverMethod.BRENT);
        final double target = quotePresentValue.get();
        final DifferentiableFunction function = new DifferentiableFunction() {
            @Override
            public double value(final double x) {
                return prepared.presentValue(x) - target;
            }

            @Override
            public double valueAndDerivative(final double x, final double[] slope) {
                return prepared.presentValue(x, slope) - target;
            }
        };
        // From the lattice's start of 0 as calc's OAS solve starts, or else the yield's.
        final Bracket bracket = modelBracket(prepared, config);
        final double start = onLattice() ? Math.min(Math.max(LATTICE_START, bracket.lower()), bracket.upper())
                : BondCalculations.INITIAL_YIELD_GUESS;
        try {
            if (method == SolverMethod.NEWTON_BISECTION && prepared.hasDerivative()) {
                try {
                    return SpreadSolve.onModel(NewtonRaphsonWithBisectionSolver.solve("OAS", function, config,
                            bracket.lower(), bracket.upper(), start), prepared, false);
                } catch (final CompiledCashflows.NoDerivativeException e) {
                    // A compounding that delegates to one without the derivative, as the z-spread's solve allows.
                    return brentModelSpread(function, config, bracket, start, prepared, true);
                }
            }
            return brentModelSpread(function, config, bracket, start, prepared,
                    method == SolverMethod.NEWTON_BISECTION);
        } catch (final SolverException e) {
            throw modelRefusal(e, bracket, prepared, target);
        }
    }

    /// The spreads the model's solve keeps to: those at which the valuation is defined (design section 20.4; the
    /// user's decision, #24). On the curve only a perpetual narrows them, at the lower end, as the z-spread's solve
    /// does.
    private Bracket modelBracket(final ModelValuation prepared, final SolverConfig config) {
        final double upper = onCurve() ? config.getMaxValue() : prepared.getAllowedSpread(config.getMaxValue());
        final Bracket bracket = new Bracket(prepared.getAllowedSpread(config.getMinValue()), upper, config);
        bracket.requireSpreads();
        return bracket;
    }

    /// What a failed solve of the model's spread throws. A perpetual's value on the curve has no limit at the lowest
    /// spread that gives it one, so no price is out of its reach, and the solver's own exception stands.
    private RuntimeException modelRefusal(final SolverException e, final Bracket bracket,
            final ModelValuation prepared, final double target) {
        return onCurve() ? e : bracket.refusal(e, prepared, target, notionalSign());
    }

    private static SpreadSolve brentModelSpread(final DifferentiableFunction function, final SolverConfig config,
            final Bracket bracket, final double start, final ModelValuation prepared, final boolean fellBack) {
        return SpreadSolve.onModel(BrentRootSolver.solve("OAS", function::value, config, bracket.lower(),
                bracket.upper(), start), prepared, fellBack);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The steps' values
    // ----------------------------------------------------------------------------------------------------------------

    /// Vega, and whether it is the forward difference.
    private record Vega(double value, boolean forward) {
    }

    /// The curve and its symbol.
    private record ResolvedCurve(Symbol<ZeroRateCurve> symbol, ZeroRateCurve curve) {
    }

    /// The bounds of the model's spread solve, each narrowed to the spreads the valuation is defined at.
    private record Bracket(double lower, double upper, SolverConfig config) {

        /// Refuses a configured range with no spread at which the valuation is defined, as the z-spread's solve does.
        void requireSpreads() {
            final double min = config.getMinValue();
            final double max = config.getMaxValue();
            if (lower > min && !(lower < max)) {
                throw new SolverException(SolverException.Reason.NO_BRACKET, "OAS", min, max, 0,
                        "the model's valuation is defined at no spread below " + lower);
            }
            if (upper < max && !(upper > min)) {
                throw new SolverException(SolverException.Reason.NO_BRACKET, "OAS", min, max, 0,
                        "the model's valuation is defined at no spread above " + upper);
            }
        }

        /// A solve that found no bracket refuses the present value only on a narrowed bound's side: above the value
        /// at a raised lower bound, or below the value at a lowered upper one, as calc's OAS refuses it. Otherwise
        /// the solver's own exception says the price is out of the configured range. The values of a negative notional
        /// are compared in size.
        RuntimeException refusal(final SolverException e, final ModelValuation prepared, final double target,
                final double sign) {
            if (e.getReason() != SolverException.Reason.NO_BRACKET) {
                return e;
            }
            if (lower > config.getMinValue() && sign * prepared.presentValue(lower) < sign * target) {
                return new IllegalArgumentException("presentValue: " + target + " needs a spread below " + lower
                        + ", the lowest at which the model's valuation is defined", e);
            }
            if (upper < config.getMaxValue() && sign * prepared.presentValue(upper) > sign * target) {
                return new IllegalArgumentException("presentValue: " + target + " needs a spread above " + upper
                        + ", the highest at which the model's valuation is defined", e);
            }
            return e;
        }
    }

    /// The curve and the z-spread's compiled walk on it.
    private record CurveStep(ZeroRateCurve curve, CompiledCashflows compiled, Discounting discounting) {

        double presentValue(final double spread) {
            return compiled.presentValue(discounting, spread);
        }
    }

    /// A solved yield, on the walk it is to, with its analysis and derivatives made when asked.
    private static final class YieldSolve {

        private final double value;
        private final CompiledYield walk;
        private final boolean fellBack;
        private @Nullable PVAnalysis<Double> analysis;
        private @Nullable DerivativeStructure derivatives;

        YieldSolve(final double valueArg, final CompiledYield walkArg, final boolean fellBackArg) {
            this.value = valueArg;
            this.walk = walkArg;
            this.fellBack = fellBackArg;
        }

        double value() {
            return value;
        }

        boolean fellBack() {
            return fellBack;
        }

        PVAnalysis<Double> analysis() {
            PVAnalysis<Double> made = analysis;
            if (made == null) {
                made = walk.getCompiled().analysis(walk.getDiscounting(), value);
                analysis = made;
            }
            return made;
        }

        DerivativeStructure derivatives() {
            DerivativeStructure made = derivatives;
            if (made == null) {
                made = walk.getCompiled().derivativeAnalysis(walk.getDiscounting(),
                        SECOND_ORDER.variable(0, value)).getPresentValue();
                derivatives = made;
            }
            return made;
        }
    }

    /// A solved spread: the z-spread on the curve, or the model's.
    private static final class SpreadSolve {

        private final double value;
        private final boolean fellBack;
        private final @Nullable CurveStep curve;
        private final @Nullable ModelValuation valuation;
        private @Nullable PVAnalysis<Double> analysis;
        private @Nullable DerivativeStructure derivatives;
        private @Nullable ModelSensitivity sensitivity;
        private @Nullable ModelLives lives;

        private SpreadSolve(final double valueArg, final boolean fellBackArg, final @Nullable CurveStep curveArg,
                final @Nullable ModelValuation valuationArg) {
            this.value = valueArg;
            this.fellBack = fellBackArg;
            this.curve = curveArg;
            this.valuation = valuationArg;
        }

        static SpreadSolve onCurve(final double value, final CurveStep curve, final boolean fellBack) {
            return new SpreadSolve(value, fellBack, curve, null);
        }

        static SpreadSolve onModel(final double value, final ModelValuation valuation, final boolean fellBack) {
            return new SpreadSolve(value, fellBack, null, valuation);
        }

        double value() {
            return value;
        }

        boolean fellBack() {
            return fellBack;
        }

        PVAnalysis<Double> analysis() {
            PVAnalysis<Double> made = analysis;
            if (made == null) {
                final CurveStep on = Objects.requireNonNull(curve, "curve");
                made = on.compiled().analysis(on.discounting(), value);
                analysis = made;
            }
            return made;
        }

        DerivativeStructure derivatives() {
            DerivativeStructure made = derivatives;
            if (made == null) {
                final CurveStep on = Objects.requireNonNull(curve, "curve");
                made = on.compiled().derivativeAnalysis(on.discounting(), SECOND_ORDER.variable(0, value))
                        .getPresentValue();
                derivatives = made;
            }
            return made;
        }

        ModelSensitivity sensitivity() {
            ModelSensitivity made = sensitivity;
            if (made == null) {
                made = Objects.requireNonNull(valuation, "valuation").sensitivity(value);
                sensitivity = made;
            }
            return made;
        }

        ModelLives lives() {
            ModelLives made = lives;
            if (made == null) {
                made = Objects.requireNonNull(valuation, "valuation").lives(value);
                lives = made;
            }
            return made;
        }
    }

    /// A step computed once, with its value or its failure (design section 15): the exceptions that a refusal or a
    /// missing input throws become a [StepFailure], kept and thrown again to every measure that needs the step, and
    /// any other propagates.
    private static final class Step<T> {

        private final Supplier<T> compute;
        private @Nullable T value;
        private @Nullable StepFailure failure;

        Step(final Supplier<T> computeArg) {
            this.compute = computeArg;
        }

        T get() {
            final StepFailure failed = failure;
            if (failed != null) {
                throw failed;
            }
            final T done = value;
            if (done != null) {
                return done;
            }
            try {
                final T made = Objects.requireNonNull(mapped(compute), "step");
                value = made;
                return made;
            } catch (final StepFailure f) {
                failure = f;
                throw f;
            }
        }

        @Nullable T valueIfDone() {
            return value;
        }

    }

    /// A step's failure, which becomes the error of every measure that needs the step.
    private static final class StepFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final MeasureErrorKind kind;

        StepFailure(final MeasureErrorKind kindArg, final String message, final @Nullable Throwable cause) {
            super(message, cause, false, false);
            this.kind = kindArg;
        }

        static StepFailure of(final MeasureErrorKind kind, final RuntimeException cause) {
            return new StepFailure(kind, String.valueOf(cause.getMessage()), cause);
        }
    }
}
