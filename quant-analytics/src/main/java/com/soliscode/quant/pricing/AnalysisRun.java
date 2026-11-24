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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.LatticeCalibrationException;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.pricing.Measure.DateMeasure;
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
    // The lattice OAS's start, calc's INITIAL_OAS_GUESS (design section 20.4).
    private static final double LATTICE_START = 0.0;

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
    private final PriceConvention priceConvention;

    private final Step<Double> accrued;
    private final Step<Priced> priced;
    private final Step<ResolvedCurve> resolvedCurve;
    private final Step<CurveStep> curveStep;
    private final Step<SpreadSolve> zSpread;
    private final Step<ModelValuation> valuation;
    private final Step<SpreadSolve> modelSpread;
    private final Map<BasisKey, Step<YieldSolve>> yields = new HashMap<>();
    private final Map<BasisKey, Step<YieldSolve>> worsts = new HashMap<>();
    // The yield's compiled walks of this call, per basis, so that a call compiles each once whatever its cache.
    private final Map<BasisKey, CompiledYield> compiledYields = new HashMap<>();
    private @Nullable FactorPath<Double> usedVolatility;
    // The held lattice's curve, which the analysis reports where no step read the scenario's.
    private @Nullable ZeroRateCurve latticeCurve;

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
        this.priceConvention = terms.getPriceConvention();
        this.accrued = new Step<>(() -> terms.accruedInterest(settleDate, scenario));
        this.priced = new Step<>(this::convert);
        this.resolvedCurve = new Step<>(this::resolveCurve);
        this.curveStep = new Step<>(this::compileOnCurve);
        this.zSpread = new Step<>(this::solveZSpread);
        this.valuation = new Step<>(this::prepareModel);
        this.modelSpread = new Step<>(this::solveModelSpread);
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
        };
    }

    private static int rank(final ValueMeasure.ValueKind kind) {
        return switch (kind) {
            case PRICE -> 0;
            case PRESENT_VALUE -> 1;
            case ACCRUED -> 2;
            case Z_SPREAD -> 9;
            case OAS -> 11;
            case Z_SPREAD_DURATION, Z_SPREAD_CONVEXITY -> 13;
            case OAS_DURATION, OAS_CONVEXITY -> 14;
            case AVERAGE_LIFE, MAXIMUM_LIFE -> 15;
        };
    }

    private MeasureResult<?> compute(final Measure<?> measure, final Set<MeasureNote> notes) {
        try {
            notApplicable(measure);
            // If the quote cannot be converted, that is every measure's error.
            priced.get();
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
        switch (measure) {
            case YieldMeasure yield -> basis(yield.basis());
            case RedemptionDateMeasure date -> basis(date.basis());
            case RedemptionPriceMeasure price -> basis(price.basis());
            case YieldRiskMeasure risk -> basis(risk.basis());
            case ValueMeasure value -> {
                if (needsModel(value.kind())) {
                    requireModelApplies();
                }
            }
            case DateMeasure date -> {
                // A z-spread's date is applicable to every instrument.
            }
        }
    }

    private static boolean needsModel(final ValueMeasure.ValueKind kind) {
        return switch (kind) {
            case OAS, OAS_DURATION, OAS_CONVEXITY -> true;
            default -> false;
        };
    }

    private void requireModelApplies() {
        if (!model.valuesRateDependentOptions() && terms.hasRateDependentOptions(convention)) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE, "the model " + model.getName()
                    + " values no option whose exercise depends on rates, and the instrument has one", null);
        }
    }

    /// The measure's basis, else the terms'.
    private InterestRateBasis basis(final @Nullable InterestRateBasis given) {
        if (given != null) {
            return given;
        }
        return terms.getYieldBasis().orElseThrow(() -> new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                "the instrument has no yield basis", null));
    }

    private Object value(final Measure<?> measure, final Set<MeasureNote> notes) {
        return switch (measure) {
            case ValueMeasure value -> valueOf(value.kind(), notes);
            case DateMeasure date -> zSpread(notes).analysis().getRedemptionDate();
            case YieldMeasure yield -> yieldSolve(yield.kind(), basis(yield.basis()), notes).value();
            case RedemptionDateMeasure date -> yieldSolve(date.kind(), basis(date.basis()), notes).analysis()
                    .getRedemptionDate();
            case RedemptionPriceMeasure price -> yieldSolve(price.kind(), basis(price.basis()), notes).analysis()
                    .getRedemptionPrice();
            case YieldRiskMeasure risk -> {
                final DerivativeStructure pv = yieldSolve(risk.kind(), basis(risk.basis()), notes).derivatives();
                yield switch (risk.risk()) {
                    case MODIFIED_DURATION -> duration(pv.getPartialDerivative(1));
                    case MODIFIED_CONVEXITY -> convexity(pv.getPartialDerivative(2));
                    case DV01 -> -pv.getPartialDerivative(1) * DV01_SHIFT;
                };
            }
        };
    }

    private double valueOf(final ValueMeasure.ValueKind kind, final Set<MeasureNote> notes) {
        return switch (kind) {
            case PRICE -> priced.get().price();
            case PRESENT_VALUE -> priced.get().presentValue();
            case ACCRUED -> accrued.get();
            case Z_SPREAD -> zSpread(notes).value();
            case Z_SPREAD_DURATION -> duration(zSpread(notes).derivatives().getPartialDerivative(1));
            case Z_SPREAD_CONVEXITY -> convexity(zSpread(notes).derivatives().getPartialDerivative(2));
            case OAS -> modelSpread(notes).value();
            case OAS_DURATION -> duration(modelSpread(notes).sensitivity().getFirstDerivative());
            case OAS_CONVEXITY -> convexity(modelSpread(notes).sensitivity().getSecondDerivative());
            case AVERAGE_LIFE -> lives(notes).getAverageLife();
            case MAXIMUM_LIFE -> lives(notes).getMaximumLife();
        };
    }

    /// The lives (R-24): the model's at its spread; under a model that values no rate-dependent option, for terms
    /// that have one, the z-spread walk's (R-29, section 9), as `DiscountingModel` measures them.
    private ModelLives lives(final Set<MeasureNote> notes) {
        if (model.valuesRateDependentOptions() || !terms.hasRateDependentOptions(convention)) {
            return modelSpread(notes).lives();
        }
        final SpreadSolve solve = zSpread(notes);
        final PVAnalysis<Double> analysis = solve.analysis();
        final double maximumLife = Math.max(0.0,
                resolvedCurve.get().curve().getDayCount().yearFraction(settleDate, analysis.getRedemptionDate()));
        return new ModelLives(analysis.getAverageLife(), maximumLife);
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
        final double presentValue = priced.get().presentValue();
        if (presentValue == 0.0) {
            throw new StepFailure(MeasureErrorKind.NOT_APPLICABLE,
                    "a duration or convexity has no meaning at a present value of zero", null);
        }
        return presentValue;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The price (QuoteToPrice)
    // ----------------------------------------------------------------------------------------------------------------

    /// The one conversion of the quote to a price and a present value (R-02; design section 19.6, steps 3 and 4).
    private Priced convert() {
        if (!Double.isFinite(quote.getValue())) {
            throw new IllegalArgumentException("quote: its value must be finite: " + quote.getValue());
        }
        // An OAS the model cannot value is not applicable whatever the scenario holds, so before the accrued interest.
        if (quote instanceof OASQuote) {
            requireModelApplies();
        }
        final double accruedInterest = accrued.get();
        return switch (quote) {
            case PriceQuote price -> finite(price.getValue(),
                    priceConvention.presentValueFromPrice(price.getValue(), accruedInterest));
            case YieldQuote yield -> fromYield(yield, accruedInterest);
            case SpreadQuote spread -> fromYield(spread.asYieldQuote(scenario), accruedInterest);
            case ZSpreadQuote zSpreadQuote -> fromPresentValue(curve().presentValue(zSpreadQuote.getValue()),
                    accruedInterest);
            case OASQuote oas -> fromPresentValue(valuation.get().presentValue(oas.getValue()), accruedInterest);
            default -> throw new IllegalStateException("a quote of an unknown type: " + quote);
        };
    }

    private Priced fromYield(final YieldQuote yield, final double accruedInterest) {
        final InterestRateBasis quoteBasis = yield.getBasis().orElseGet(() -> basis(null));
        return fromPresentValue(compiledYield(quoteBasis).presentValue(yield.getValue()), accruedInterest);
    }

    private Priced fromPresentValue(final double presentValue, final double accruedInterest) {
        return finite(priceConvention.priceFromPresentValue(presentValue, accruedInterest), presentValue);
    }

    /// The price and present value, refused where either is not finite: a finite quote can still give none (a yield
    /// far below -100% whose factor underflows, a price whose accrued interest overflows or is a caller's NaN).
    private Priced finite(final double price, final double presentValue) {
        if (!Double.isFinite(presentValue) || !Double.isFinite(price)) {
            throw new IllegalArgumentException("quote: " + quote.getValue() + " gives no finite price: "
                    + price + ", present value " + presentValue);
        }
        return new Priced(price, presentValue);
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
                basisKey, scenarioKey);
        final CompiledYield compiled = cache.get(key, CompiledYield.class, () -> Compiling.yieldWalk(terms, basis,
                tradeDate, settleDate, terms.getOptions(), convention, scenario));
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
        final double yield = compiled.yieldFromPresentValue(priced.get().presentValue(), config, method,
                context.getYieldSolverConfig().isPresent(), scratch);
        return new YieldSolve(yield, compiled, scratch.fellBack());
    }

    /// The yield to worst on a basis (design section 19.6, step 6): over the redemptions to worst, each compiled as
    /// the yield is, the lowest present value solved for the quote's.
    private YieldSolve solveYieldToWorst(final InterestRateBasis basis) {
        final List<CompiledYield> walks = new ArrayList<>();
        for (final CashflowYieldToWorstCalculations.Redemption redemption
                : CashflowYieldToWorstCalculations.redemptionsToWorst(terms.getOptions(), tradeDate, settleDate)) {
            walks.add(Compiling.yieldWalk(terms, basis, tradeDate, settleDate, redemption.options(),
                    redemption.convention(), scenario));
        }
        final SolverConfig config = context.getYieldToWorstSolverConfig()
                .orElse(BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
        final SolverMethod method = config.getMethod().orElse(SolverMethod.NEWTON_BISECTION);
        final double presentValue = priced.get().presentValue();
        if (walks.size() == 1) {
            final Scratch scratch = new Scratch();
            final double yield = walks.get(0).yieldFromPresentValue(presentValue, config, method,
                    context.getYieldToWorstSolverConfig().isPresent(), scratch);
            return new YieldSolve(yield, walks.get(0), scratch.fellBack());
        }
        walks.get(0).requireRemaining();
        final ToWorst function = new ToWorst(walks, presentValue);
        boolean fellBack = false;
        double yield = Double.NaN;
        boolean solved = false;
        if (method == SolverMethod.NEWTON_BISECTION && function.hasDerivative()) {
            try {
                yield = NewtonRaphsonWithBisectionSolver.solve("yield to worst", function, config,
                        config.getMinValue(), config.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS);
                solved = true;
            } catch (final CompiledCashflows.NoDerivativeException e) {
                fellBack = true;
            }
        } else {
            fellBack = method == SolverMethod.NEWTON_BISECTION;
        }
        if (!solved) {
            yield = BrentRootSolver.solve("yield to worst", function::value, config, config.getMinValue(),
                    config.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS);
        }
        return new YieldSolve(yield, walks.get(function.lowest(yield)), fellBack);
    }

    /// The lowest present value over the redemptions to worst, less a target; its derivative is the lowest
    /// redemption's, the later on a tie (F-006 D-5).
    private static final class ToWorst implements DifferentiableFunction {

        private final List<CompiledYield> walks;
        private final double target;

        ToWorst(final List<CompiledYield> walksArg, final double targetArg) {
            this.walks = walksArg;
            this.target = targetArg;
        }

        boolean hasDerivative() {
            return walks.stream().allMatch(walk -> walk.getDiscounting().hasDerivative());
        }

        @Override
        public double value(final double x) {
            double lowest = Double.POSITIVE_INFINITY;
            for (final CompiledYield walk : walks) {
                lowest = Math.min(lowest, walk.presentValue(x));
            }
            return lowest - target;
        }

        @Override
        public double valueAndDerivative(final double x, final double[] slope) {
            final CompiledYield walk = walks.get(lowest(x));
            return walk.getCompiled().presentValue(walk.getDiscounting(), x, slope) - target;
        }

        /// The index of the redemption lowest at a yield, the later on a tie.
        int lowest(final double x) {
            int index = 0;
            double lowest = walks.get(0).presentValue(x);
            for (int i = 1; i < walks.size(); i++) {
                final double value = walks.get(i).presentValue(x);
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
        final double spread = curve.compiled().solve(curve.discounting(), "z-spread", priced.get().presentValue(),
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
        return model.prepare(new ValuationRequest(terms, tradeDate, settleDate, convention, scenario, curve.curve(),
                volatility, lattice, cache, () -> curve().compiled()));
    }

    /// The lattice model on its lattice (design section 20.3): the lattice the scenario holds under the curve's
    /// lattice symbol, whose curve and volatility then stand in for the scenario's where it holds none, else the
    /// scenario's curve and volatility, which the model builds a lattice on.
    private ModelValuation prepareOnLattice() {
        final Symbol<ZeroRateCurve> curveSymbol = curveSymbol();
        final Symbol<RateLattice> latticeSymbol = curveSymbol.equals(quote.getMarket().getDiscountCurveSymbol())
                ? quote.getMarket().getDiscountLatticeSymbol()
                : Symbol.of(curveSymbol.getKey(), RateLattice.class);
        final @Nullable RateLattice lattice = scenario.getFactor(latticeSymbol);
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
        return model.prepare(new ValuationRequest(terms, tradeDate, settleDate, convention, scenario, curve,
                volatility, lattice, cache, () -> curve().compiled()));
    }

    /// The volatility's symbol (R-09): the quote's own, else the context's, else the quote's market's.
    private Symbol<FactorPath<Double>> volatilitySymbol() {
        return quote instanceof OASQuote oas ? oas.getVolatilitySymbol()
                : context.getVolatilitySymbol().orElse(quote.getMarket().getVolatilitySymbol());
    }

    private SpreadSolve modelSpread(final Set<MeasureNote> notes) {
        final SpreadSolve solve = modelSpread.get();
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
        final double target = priced.get().presentValue();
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
        // The solve keeps to the spreads at which the valuation is defined (design section 20.4; the user's decision,
        // #24), from the lattice's start of 0 as calc's OAS solve starts, or else the yield's.
        final Bracket bracket = new Bracket(prepared.getAllowedSpread(config.getMinValue()),
                prepared.getAllowedSpread(config.getMaxValue()), config);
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
            throw bracket.refusal(e, prepared, target);
        }
    }

    private static SpreadSolve brentModelSpread(final DifferentiableFunction function, final SolverConfig config,
            final Bracket bracket, final double start, final ModelValuation prepared, final boolean fellBack) {
        return SpreadSolve.onModel(BrentRootSolver.solve("OAS", function::value, config, bracket.lower(),
                bracket.upper(), start), prepared, fellBack);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The steps' values
    // ----------------------------------------------------------------------------------------------------------------

    /// The quote's price and present value.
    private record Priced(double price, double presentValue) {
    }

    /// The curve and its symbol.
    private record ResolvedCurve(Symbol<ZeroRateCurve> symbol, ZeroRateCurve curve) {
    }

    /// The bounds of the model's spread solve, each narrowed to the spreads the valuation is defined at.
    private record Bracket(double lower, double upper, SolverConfig config) {

        /// A solve that found no bracket refuses the present value only on a narrowed bound's side: above the value
        /// at a raised lower bound, or below the value at a lowered upper one, as calc's OAS refuses it. Otherwise
        /// the solver's own exception says the price is out of the configured range.
        RuntimeException refusal(final SolverException e, final ModelValuation prepared, final double target) {
            if (e.getReason() != SolverException.Reason.NO_BRACKET) {
                return e;
            }
            if (lower > config.getMinValue() && prepared.presentValue(lower) < target) {
                return new IllegalArgumentException("presentValue: " + target + " needs a spread below " + lower
                        + ", the lowest at which the model's valuation is defined", e);
            }
            if (upper < config.getMaxValue() && prepared.presentValue(upper) > target) {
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
