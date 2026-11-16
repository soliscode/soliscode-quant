package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import org.hipparchus.analysis.differentiation.Derivative;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;
import org.hipparchus.exception.MathIllegalArgumentException;
import org.hipparchus.exception.MathIllegalStateException;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.math.ZeroAtValueFunction;
import com.soliscode.quant.math.solver.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.model.curve.DiscreteCurve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.curve.interpolate.ExtrapolationMethods;
import com.soliscode.quant.model.curve.interpolate.InterpolationMethods;
import com.soliscode.quant.model.termstructure.YieldTerm;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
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
 * {@link NewtonRaphsonWithBisectionSolver}, on zero rates from {@value #MIN_ZERO_RATE} to {@value #MAX_ZERO_RATE},
 * to an absolute accuracy of {@value #KNOT_ACCURACY}, in at most {@value #KNOT_MAX_EVALS} evaluations. Its
 * derivative is that of the present value with respect to the knot's zero rate, by a central difference of
 * {@value #KNOT_STEP}: only the knot moves, not the whole curve.
 * <p>
 * Each quote is valued on the date it settles. Its trade date is backed out of the base date with the business days
 * of its market's calendar ({@link #settlingOn(Quote, LocalDate)}), so a quote in a market that settles in business
 * days settles on the base date when that is a business day.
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
            new SolverConfig(KNOT_ACCURACY, KNOT_MAX_EVALS, MIN_ZERO_RATE, MAX_ZERO_RATE);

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
     *         count.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure,
            final Scenario scenario) {
        final Curve.Builder builder = new DiscreteCurve.Builder()
            .setInterpolation(InterpolationMethods.LINEAR)
            .setLowerExtrapolation(ExtrapolationMethods.CONSTANT)
            .setHigherExtrapolation(ExtrapolationMethods.CONSTANT);
        return bootstrapZeroRateCurve(termStructure, scenario, builder);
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
     *         at the same number of years in the term structure's day count.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure, final Scenario scenario,
            final Curve.Builder builder) {
        final LocalDate baseDate = termStructure.getBaseDate();
        final InterestRateBasis basis = termStructure.getBasis();
        final List<Input> inputs = new ArrayList<>();

        final DateSeries<YieldTerm> terms = termStructure.getTerms();
        for (int i = 0; i < terms.size(); i++) {
            final LocalDate date = terms.dateAt(i);
            final Bond bond = terms.valueAt(i).getInstrument();
            final Quote quote = settlingOn(terms.valueAt(i).getQuote(), baseDate);
            final Input input = new Input(date, bond, bond.presentValueFromQuote(quote, scenario),
                    Quote.ofZSpread(0.0, quote.getTradeDate(), quote.getSettleDate(), bond.getMarket()));

            final double years = basis.getDayCount().yearFraction(baseDate, date);
            final double yield = bond.yieldFromQuote(quote, scenario);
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
                input.presentValueOff(new ZeroRateCurve(working.withLastKnot(knotRate), basis, baseDate), scenario));
            builder.setLastPoint(years, zeroRate);
            inputs.add(input);
        }

        final ZeroRateCurve curve = new ZeroRateCurve(builder.build(), basis, baseDate);
        for (final Input input : inputs) {
            input.requireRepriced(curve, scenario);
        }
        return curve;
    }

    /**
     * Gives a quote the trade date from which it settles on the base date of a curve: the settle delay of the quote's
     * market, in business days of that market's calendar, before the base date. The quote's market sets its settle
     * date, so a market that settles in business days on the same calendar settles the quote on the base date when
     * that is a business day.
     *
     * @param quote    the quote of an instrument of the term structure.
     * @param baseDate the base date of the curve.
     * @return the quote with that trade date.
     */
    static Quote settlingOn(final Quote quote, final LocalDate baseDate) {
        final Market market = quote.getMarket();
        return quote.withTradeDate(
                market.getDefaultCalendar().minusBusinessDays(baseDate, market.getDefaultSettleDelay()));
    }

    private static double solveForKnot(final Input input, final double yield, final DoubleUnaryOperator pvAtKnot) {
        final UnivariateDifferentiableFunction pvFunction = new UnivariateDifferentiableFunction() {

            @Override
            public double value(final double zeroRate) {
                return pvAtKnot.applyAsDouble(zeroRate);
            }

            // The present value and its derivative with respect to the knot's zero rate, by a central difference.
            // The solver asks for the first derivative only; DerivativeStructure.compose refuses a higher order.
            @Override
            public <T extends Derivative<T>> T value(final T zeroRate) {
                final double rate = zeroRate.getValue();
                final double up = pvAtKnot.applyAsDouble(rate + KNOT_STEP);
                final double down = pvAtKnot.applyAsDouble(rate - KNOT_STEP);
                final double pv = pvAtKnot.applyAsDouble(rate);
                return zeroRate.compose(pv, (up - down) / (2.0 * KNOT_STEP));
            }
        };

        final NewtonRaphsonWithBisectionSolver solver =
                new NewtonRaphsonWithBisectionSolver(KNOT_SOLVER_CONFIG.getAccuracy());
        try {
            return solver.solve(KNOT_SOLVER_CONFIG.getMaxEvals(),
                    new ZeroAtValueFunction(input.presentValue(), pvFunction), KNOT_SOLVER_CONFIG.getMinValue(),
                    KNOT_SOLVER_CONFIG.getMaxValue(), yield);
        } catch (final MathIllegalArgumentException | MathIllegalStateException e) {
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
     */
    private record Input(LocalDate termDate, Bond bond, double presentValue, ZSpreadQuote zeroSpread) {

        double presentValueOff(final ZeroRateCurve curve, final Scenario scenario) {
            return bond.presentValueFromZSpread(zeroSpread,
                    scenario.overrideFactor(bond.getMarket().getDiscountCurveSymbol(), curve));
        }

        void requireRepriced(final ZeroRateCurve curve, final Scenario scenario) {
            final double repriced = presentValueOff(curve, scenario);
            if (!(Math.abs(repriced - presentValue) <= REPRICING_TOLERANCE * Math.max(Math.abs(presentValue), 1.0))) {
                throw new CurveBootstrapException("The bootstrapped curve does not reprice the instrument of the term "
                        + "at " + termDate + ": it prices it at " + repriced + ", not its present value " + presentValue
                        + ", beyond the tolerance " + REPRICING_TOLERANCE);
            }
        }
    }
}
