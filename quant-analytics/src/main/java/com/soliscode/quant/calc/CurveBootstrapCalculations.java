package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;

import com.soliscode.common.collection.series.Series;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.Symbol;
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
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class CurveBootstrapCalculations {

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
     * @param builder the builder to use to construct the underlying curve.
     * @return a zero rate curve for the term structure.
     */
    public static ZeroRateCurve bootstrapZeroRateCurve(final YieldTermStructure termStructure, final Scenario scenario,
            final Curve.Builder builder) {
        final LocalDate baseDate = termStructure.getBaseDate();
        final InterestRateBasis basis = termStructure.getBasis();

        for (final Series.Point<LocalDate,YieldTerm> point : termStructure.getTerms()) {
            final YieldTerm term = point.getValue();
            final Bond bond = term.getInstrument();
            final Symbol<ZeroRateCurve> discountCurveKey = bond.getMarket().getDiscountCurveSymbol();

            // TODO: Instead of adjusting, we should check that the settle date matches the base date.
            final LocalDate tradeDate = baseDate.minusDays(bond.getMarket().getDefaultSettleDelay());
            Quote quote = term.getQuote().withTradeDate(tradeDate);

            final double years = basis.getDayCount().yearFraction(baseDate, point.getKey());
            final double yield = bond.yieldFromQuote(quote, scenario);
            final double pv = bond.presentValueFromQuote(quote, scenario);
            builder.addPoint(years, yield);

            final ZSpreadQuote zeroZSpread = Quote.ofZSpread(0.0, tradeDate, baseDate, bond.getMarket());

            // TODO: Avoid constructing the ZeroRateCurve for each iteration.
            solveForZeroRate(pv, BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG, yield,
                    new UnivariateDifferentiableFunction() {

                @Override
                public double value(final double zeroRate) {
                    builder.setLastPoint(years, zeroRate);
                    ZeroRateCurve zeroCurve = new ZeroRateCurve(builder.build(), basis, baseDate);
                    Scenario scenarioWithCurve = scenario.overrideFactor(discountCurveKey, zeroCurve);
                    return bond.presentValueFromZSpread(zeroZSpread, scenarioWithCurve);
                }

                @Override
                public DerivativeStructure value(final DerivativeStructure zeroRate) throws DimensionMismatchException {
                    builder.setLastPoint(years, zeroRate.getValue());
                    ZeroRateCurve zeroCurve = new ZeroRateCurve(builder.build(), basis, baseDate);
                    Scenario scenarioWithCurve = scenario.overrideFactor(discountCurveKey, zeroCurve);
                    return bond.priceAnalysisFromZSpread(zeroZSpread, scenarioWithCurve)
                            .getPresentValueDerivatives();
                }
            });
        }
        Curve curve = builder.build();
        return new ZeroRateCurve(curve, basis, baseDate);
    }

    private static double solveForZeroRate(final double presentValue, final SolverConfig solverConfig,
            final double initialGuess, final UnivariateDifferentiableFunction pvFunction) {

        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(solverConfig.getAccuracy());
        UnivariateDifferentiableFunction rootFunction = new ZeroAtValueFunction(presentValue, pvFunction);
        double zSpread = solver.solve(solverConfig.getMaxEvals(), rootFunction, solverConfig.getMinValue(),
                solverConfig.getMaxValue(), initialGuess);
        return zSpread;
    }
}
