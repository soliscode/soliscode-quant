/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;

import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.RootSolvers;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.model.curve.DiscreteCurve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingCache;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.series.DateSeries;

/**
 * This class contains methods using the bootstrapping methodology for curve construction to derive the zero-coupon
 * yield curve. It involves using the prices or yields of a set of fixed-income instruments with different maturities
 * to infer the market's expectations for interest rates.
 * <h2>Bootstrapping Methodology</h2>
 * Here's a step-by-step overview of the bootstrapping method for curve construction:
 * <ol>
 * <li>Select a set of fixed-income instruments: Choose a diverse set of fixed-income instruments such as Treasury
 *     bonds, government bonds, or interest rate swaps. These instruments should have different maturities, ideally
 *     spanning the entire term structure.</li>
 * <li>Gather market prices or yields: Obtain the market prices or yields for the selected fixed-income instruments.
 *     These prices can be observed directly from the market or can be obtained from reputable data sources.</li>
 * <li>Start with the shortest maturity: Begin the bootstrapping process with the shortest maturity instrument.
 *     Typically, this would be the instrument with the shortest time to maturity.</li>
 * <li>Calculate the implied forward rates: Use the market prices or yields of the instruments to calculate the implied
 *     forward rates for each period. The implied forward rates represent the market's expectation of future interest
 *     rates.</li>
 * <li>Solve for the zero-coupon rates: Apply mathematical techniques, such as interpolation or curve fitting methods,
 *     to solve for the zero-coupon rates at each maturity point. These rates represent the yield or interest rate for
 *     a hypothetical zero-coupon bond.</li>
 * <li>Move to the next maturity: Proceed to the next maturity instrument, typically the one with the next shortest
 *     time to maturity. Repeat steps 4 and 5 to calculate the implied forward rates and solve for the zero-coupon
 *     rates.</li>
 * <li>Repeat until all maturities are covered: Continue the process for all remaining fixed-income instruments,
 *     moving from shortest to longest maturity. This ensures that the entire term structure is accounted for.</li>
 * </ol>
 * <h2>The solve for each knot</h2>
 * Each instrument adds one knot to the curve, at its term's date (its maturity, for a term added by its bond). The
 * knot's zero rate is solved so that the instrument's present value off the curve, at a z-spread of zero, equals its
 * present value from its quote; the knots before it are fixed. The solver is
 * {@link SolverMethod#NEWTON_BISECTION}, on zero rates from {@value #MIN_ZERO_RATE} to {@value #MAX_ZERO_RATE},
 * to an absolute accuracy of {@value #KNOT_ACCURACY} and a residual within {@link #REPRICING_TOLERANCE} of the
 * present value (at least 1), in at most {@value #KNOT_MAX_EVALS} evaluations. Its
 * derivative is that of the present value with respect to the knot's zero rate, by a central difference of
 * {@value #KNOT_STEP}: only the knot moves, not the whole curve.
 * <p>
 * Each quote is valued on the date it settles. Its trade date is backed out of the base date with the business days
 * of its market's calendar ({@link #settlingOn(Quote, LocalDate)}), so a quote in a market that settles in business
 * days settles on the base date when that is a business day.
 * <p>
 * Each instrument is priced by the pricing engine ({@link PricingEngine}): its present value and yield from its
 * quote, and its present value from a zero {@link ZSpreadQuote} on each trial curve, a z-spread walk on the curve
 * whatever the model (F-001 design section 22.4a). The overloads that take a {@link Scenario} price each term's bond
 * under {@link PricingContext#forInstrument(com.soliscode.quant.pricing.Priceable, Scenario)}, so by its market's
 * option convention and yield solver; those that take a function from a bond to its context price each under the
 * context it gives, so that a term's bond can take an option convention, a model or a solver of its own. The trial
 * curves are priced with no cache, since each is new. Where the engine fails a measure with a cause (a
 * {@link com.soliscode.quant.model.MissingFactorException}, an {@link IllegalArgumentException}, a
 * {@link SolverException}), the bootstrap throws that cause, as it did before the engine priced it; a failure with
 * no cause (a measure the context's model cannot give, say) throws the engine's {@link MeasureException}.
 * <p>
 * Once the curve is built, every instrument is priced off it again, and must reprice to within
 * {@link #REPRICING_TOLERANCE} of its present value. If no zero rate in the range reprices an instrument, the solver
 * does not converge, or the curve does not reprice an instrument, the bootstrap throws
 * {@link CurveBootstrapException}, naming the term's date, and returns no curve.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class CurveBootstrapCalculations {

    /**
     * The relative tolerance to which the bootstrapped curve reprices each input: the present value off the curve
     * differs from the present value from the quote by at most this times the larger of that present value's
     * magnitude and 1 ({@value}, 1e-8 per 100 of face value).
     */
    public static final double REPRICING_TOLERANCE = 1e-10;

    /** The lowest zero rate a knot is solved for ({@value}): negative rates are allowed. */
    public static final double MIN_ZERO_RATE = -0.10;

    /** The highest zero rate a knot is solved for ({@value}). */
    public static final double MAX_ZERO_RATE = 1.00;

    /** The solver's absolute accuracy in a knot's zero rate ({@value}). */
    public static final double KNOT_ACCURACY = 1e-12;

    /**
     * The most evaluations the solver makes for a knot ({@value}). An evaluation with the derivative prices the
     * instrument three times, so a knot takes at most three times as many present values.
     */
    public static final int KNOT_MAX_EVALS = 100;

    /** The step in a knot's zero rate for the central difference that gives the solver its derivative ({@value}). */
    public static final double KNOT_STEP = 1e-7;

    private static final SolverConfig KNOT_SOLVER_CONFIG =
            new SolverConfig(SolverMethod.NEWTON_BISECTION, KNOT_ACCURACY, Double.POSITIVE_INFINITY, KNOT_MAX_EVALS,
                    MIN_ZERO_RATE, MAX_ZERO_RATE);

    private CurveBootstrapCalculations() {
    }

    /**
     * Computes a zero rate curve from a provided term structure using the bootstrapping approach. The curve will have
     * on point (knot) for each term in the term structure. The underlying curve will be built as an instance of
     * {@link DiscreteCurve}, with {@code LINEAR} interpolation and {@code CONSTANT} extrapolation. If a different
     * kind curve is required, use
     * {@link CurveBootstrapCalculations#bootstrapZeroRateCurve(YieldTermStructure, Scenario, Curve.Builder)}.
     *
     * @param termStructure the term structure of instruments to use to construct the curve.
     * @param scenario the market scenario to use.
     * @return a zero rate curve for the term structure.
     * @throws CurveBootstrapException if the curve cannot reprice an instrument of the term structure.
     * @throws IllegalArgumentException if two terms are at the same number of years in the term structure's day
     *         count, or a term's bond refuses its quote (no cash flow remains after its settlement, say).
     * @throws MeasureException if the engine fails a term's measure with no cause (F-001 design section 22.4a).
     * @throws com.soliscode.quant.model.MissingFactorException if the scenario lacks a factor a term needs.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure,
            final Scenario scenario) {
        return bootstrapZeroRateCurve(termStructure, forInstruments(scenario));
    }

    /**
     * Computes a zero rate curve from a term structure as {@link #bootstrapZeroRateCurve(YieldTermStructure,
     * Scenario)} does, with each term's bond priced under the context a function gives it: one context for every
     * term is {@code bond -> context}, and a function can give one bond an option convention, a model or a solver
     * of its own (F-001 design section 22.4a). The function is applied once for each term, before its knot is
     * solved; the trial curves override the discount curve of the term's market in the context's scenario.
     *
     * @param termStructure the term structure of instruments to use to construct the curve.
     * @param contextFor    the context each term's bond is priced under.
     * @return a zero rate curve for the term structure.
     * @throws NullPointerException if {@code contextFor} is {@code null}, or returns {@code null} for a bond.
     * @throws CurveBootstrapException if the curve cannot reprice an instrument of the term structure.
     * @throws IllegalArgumentException if two terms are at the same number of years in the term structure's day
     *         count, or a term's bond refuses its quote.
     * @throws MeasureException if the engine fails a term's measure with no cause (F-001 design section 22.4a).
     * @throws com.soliscode.quant.model.MissingFactorException if a context's scenario lacks a factor its term needs.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure,
            final Function<? super Instrument<BondMarket>, PricingContext> contextFor) {
        final Curve.Builder builder = new DiscreteCurve.Builder()
            .setInterpolation(InterpolationMethods.LINEAR)
            .setLowerExtrapolation(ExtrapolationMethods.CONSTANT)
            .setHigherExtrapolation(ExtrapolationMethods.CONSTANT);
        return bootstrapZeroRateCurve(termStructure, contextFor, builder);
    }

    /**
     * Computes a zero rate curve from a provided term structure using the bootstrapping approach. The curve will have
     * on point (knot) for each term in the term structure. This version of the this method allows the provision of a
     * curve builder to use to build the underlying curve.
     *
     * @param termStructure the term structure of instruments to use to construct the curve.
     * @param scenario the market scenario to use.
     * @param builder the builder to use to construct the underlying curve. The bootstrap adds a point to it for each
     *                term, in date order, so a point it already holds must come before the first term.
     * @return a zero rate curve for the term structure.
     * @throws CurveBootstrapException if the curve cannot reprice an instrument of the term structure.
     * @throws IllegalArgumentException if {@code builder} holds a point at or after the first term, or two terms are
     *         at the same number of years in the term structure's day count, or a term's bond refuses its quote.
     * @throws MeasureException if the engine fails a term's measure with no cause (F-001 design section 22.4a).
     * @throws com.soliscode.quant.model.MissingFactorException if the scenario lacks a factor a term needs.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure, final Scenario scenario,
            final Curve.Builder builder) {
        return bootstrapZeroRateCurve(termStructure, forInstruments(scenario), builder);
    }

    /**
     * Computes a zero rate curve from a term structure as
     * {@link #bootstrapZeroRateCurve(YieldTermStructure, Scenario, Curve.Builder)} does, with each term's bond priced
     * under the context a function gives it, as {@link #bootstrapZeroRateCurve(YieldTermStructure, Function)} says.
     *
     * @param termStructure the term structure of instruments to use to construct the curve.
     * @param contextFor    the context each term's bond is priced under.
     * @param builder the builder to use to construct the underlying curve. The bootstrap adds a point to it for each
     *                term, in date order, so a point it already holds must come before the first term.
     * @return a zero rate curve for the term structure.
     * @throws NullPointerException if {@code contextFor} is {@code null}, or returns {@code null} for a bond.
     * @throws CurveBootstrapException if the curve cannot reprice an instrument of the term structure.
     * @throws IllegalArgumentException if {@code builder} holds a point at or after the first term, or two terms are
     *         at the same number of years in the term structure's day count, or a term's bond refuses its quote.
     * @throws MeasureException if the engine fails a term's measure with no cause (F-001 design section 22.4a).
     * @throws com.soliscode.quant.model.MissingFactorException if a context's scenario lacks a factor its term needs.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure,
            final Function<? super Instrument<BondMarket>, PricingContext> contextFor, final Curve.Builder builder) {
        Objects.requireNonNull(contextFor, "contextFor");
        final LocalDate baseDate = termStructure.getBaseDate();
        final InterestRateBasis basis = termStructure.getBasis();
        final List<Input> inputs = new ArrayList<>();

        final DateSeries<YieldTerm> terms = termStructure.getTerms();
        for (int i = 0; i < terms.size(); i++) {
            final LocalDate date = terms.dateAt(i);
            final Instrument<BondMarket> bond = terms.valueAt(i).getInstrument();
            final Quote quote = settlingOn(terms.valueAt(i).getQuote(), baseDate);
            final PricingContext context = Objects.requireNonNull(contextFor.apply(bond), "contextFor");
            // The seed is the quoted yield where the quote is one on a basis of its own, with no conversion solve.
            final Measure<Double> yieldMeasure = quote instanceof YieldQuote yieldQuote
                    && yieldQuote.getBasis().isPresent() ? Measures.yield(yieldQuote.getBasis().get()) : Measures.YIELD;
            final Analysis analysis = PricingEngine.of(context).analyze(bond, quote, Measures.PRESENT_VALUE,
                    yieldMeasure);
            final Input input = new Input(date, bond, value(analysis, Measures.PRESENT_VALUE),
                    Quote.ofZSpread(0.0, quote.getTradeDate(), quote.getSettleDate(), bond.getMarket()),
                    context.toBuilder().setCache(PricingCache.none()).build());

            final double years = basis.getDayCount().yearFraction(baseDate, date);
            final double yield = value(analysis, yieldMeasure);
            builder.addPoint(years, yield);

            // The working curve: the knots solved so far and this term's knot, at the yield to start. The solver
            // moves only this knot, the last, on a new curve each time; the working curve itself never changes.
            // TODO: Avoid constructing the ZeroRateCurve for each iteration.
            final Curve working = builder.build();
            final double[] knots = working.getKnotXValues();
            if (knots[knots.length - 1] != years) {
                throw new IllegalArgumentException("builder: the curve has a point after the term at " + date
                    + " (" + years + " years), so the term's knot is not its last");
            }
            final double zeroRate = solveForKnot(input, yield, knotRate ->
                input.presentValueOff(new ZeroRateCurve(working.withLastKnot(knotRate), basis, baseDate)));
            builder.setLastPoint(years, zeroRate);
            inputs.add(input);
        }

        final ZeroRateCurve curve = new ZeroRateCurve(builder.build(), basis, baseDate);
        for (final Input input : inputs) {
            input.requireRepriced(curve);
        }
        return curve;
    }

    /**
     * The context the overloads that take a scenario price each term's bond under: its market's.
     *
     * @param scenario the scenario.
     * @return the function from a bond to its context.
     */
    private static Function<Instrument<BondMarket>, PricingContext> forInstruments(final Scenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        return bond -> PricingContext.forInstrument(bond, scenario);
    }

    /**
     * A measure's value, or the exception the engine failed it with: its cause where it has one that is a
     * {@link RuntimeException}, as the bond's methods threw before the engine priced the terms, and else the
     * {@link MeasureException}.
     *
     * @param analysis the analysis.
     * @param measure  the measure.
     * @return the value.
     */
    private static double value(final Analysis analysis, final Measure<Double> measure) {
        try {
            return analysis.getDouble(measure);
        } catch (final MeasureException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw e;
        }
    }

    /**
     * Gives a quote the trade date from which it settles on the base date of a curve: the settle delay of the quote's
     * market, in business days of that market's calendar, before the base date. The quote's market sets its settle
     * date, so a market that settles in business days on the same calendar settles the quote on the base date when
     * that is a business day. Where the market's delay changes on a date, it is the new delay if the trade date it
     * gives is on or after the change, and the old one otherwise (F-002 design section 5). A change to a longer delay
     * leaves dates that no trade settles on; for one of them the quote settles after the base date.
     *
     * @param quote    the quote of an instrument of the term structure.
     * @param baseDate the base date of the curve.
     * @return the quote with that trade date.
     */
    static Quote settlingOn(final Quote quote, final LocalDate baseDate) {
        final Market market = quote.getMarket();
        // The delay of a trade on the base date is the new one wherever the new one can apply.
        final int delay = market.getSettleDelay(baseDate);
        final LocalDate tradeDate = market.getDefaultCalendar().minusBusinessDays(baseDate, delay);
        final int delayThen = market.getSettleDelay(tradeDate);
        return quote.withTradeDate(delayThen == delay ? tradeDate
                : market.getDefaultCalendar().minusBusinessDays(baseDate, delayThen));
    }

    private static double solveForKnot(final Input input, final double yield, final DoubleUnaryOperator pvAtKnot) {
        final double target = input.presentValue();
        final DifferentiableFunction pvFunction = new DifferentiableFunction() {

            @Override
            public double value(final double zeroRate) {
                return pvAtKnot.applyAsDouble(zeroRate) - target;
            }

            // The present value and its derivative with respect to the knot's zero rate, by a central difference.
            @Override
            public double valueAndDerivative(final double zeroRate, final double[] derivative) {
                final double up = pvAtKnot.applyAsDouble(zeroRate + KNOT_STEP);
                final double down = pvAtKnot.applyAsDouble(zeroRate - KNOT_STEP);
                derivative[0] = (up - down) / (2.0 * KNOT_STEP);
                return pvAtKnot.applyAsDouble(zeroRate) - target;
            }
        };

        // The residual is held to the tolerance the curve must reprice the instrument within (F-001 design 12.4).
        final SolverConfig config =
                KNOT_SOLVER_CONFIG.withFunctionAccuracy(REPRICING_TOLERANCE * Math.max(Math.abs(target), 1.0));
        try {
            return RootSolvers.solve("zero rate", pvFunction, config, SolverMethod.NEWTON_BISECTION, yield);
        } catch (final SolverException e) {
            throw new CurveBootstrapException("Could not solve for a zero rate from " + MIN_ZERO_RATE + " to "
                    + MAX_ZERO_RATE + " that reprices the instrument of the term at " + input.termDate()
                    + " at its present value " + input.presentValue() + ": " + e.getMessage(), e);
        }
    }

    /**
     * An instrument of the term structure, with its present value from its quote.
     *
     * @param termDate     the term's date, where its knot is: the instrument's maturity, for a term added by its
     *                     bond.
     * @param bond         the instrument.
     * @param presentValue its present value from its quote.
     * @param zeroSpread   a z-spread quote of zero, on the quote's trade and settle dates, to price it off a curve.
     * @param context      the context the instrument is priced under off a curve, with no cache.
     */
    private record Input(LocalDate termDate, Instrument<BondMarket> bond, double presentValue, ZSpreadQuote zeroSpread,
            PricingContext context) {

        double presentValueOff(final ZeroRateCurve curve) {
            final Scenario scenario = context.getScenario().overrideFactor(bond.getMarket().getDiscountCurveSymbol(),
                    curve);
            return value(PricingEngine.of(context.withScenario(scenario)).analyze(bond, zeroSpread,
                    Measures.PRESENT_VALUE), Measures.PRESENT_VALUE);
        }

        void requireRepriced(final ZeroRateCurve curve) {
            final double repriced = presentValueOff(curve);
            if (!(Math.abs(repriced - presentValue) <= REPRICING_TOLERANCE * Math.max(Math.abs(presentValue), 1.0))) {
                throw new CurveBootstrapException("The bootstrapped curve does not reprice the instrument of the term "
                        + "at " + termDate + ": it prices it at " + repriced + ", not its present value " + presentValue
                        + ", beyond the tolerance " + REPRICING_TOLERANCE);
            }
        }
    }
}
