package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.function.BiFunction;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.DerivativeStructureFunction;
import com.soliscode.quant.math.ZeroAtValueFunction;
import com.soliscode.quant.math.solver.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedOption;

import static com.soliscode.quant.calc.CashflowCalculations.accruedInterest;

/**
 * This class contains methods for performing z-spread (zero volatility spread) calculations given a set of cashflows.
 * It contains methods for calculating z-spread, price and present value depending on the starting parameter. The
 * calculations provided are listed below:
 *
 * This class contains methods for performing yield calculations given a set of cashflows. It contains methods
 * for calculating Yield, Price and Present Value depending on the starting parameter. The calculations provided are:
 *
 * ## Price Calculations
 * | Method                            | Main Inputs                    | Outputs
 * | :-------------------------------- | :----------------------------- | :------------------------ |
 * | {@link #priceFromZSpread}         | Z-Spread, Zero Rate Curve      | Price                     |
 * | {@link #priceAnalysisFromZSpread} | Z-Spread, Zero Rate Curve      | Price (`ZSpreadAnalysis`) |
 *
 * ## Z-Spread Calculations
 * | Method                            | Main Inputs                    | Outputs
 * | :-------------------------------- | :----------------------------- | :------------------------- |
 * | {@link #zSpreadFromPrice}         | Price, Zero Rate Curve         | Z-Spread                   |
 * | {@link #zSpreadAnalysisFromPrice} | Price, Zero Rate Curve         | Z-Spread (`YieldAnalysis`) |
 * | {@link #zSpreadFromPresentValue}  | Present Value, Zero Rate Curve | Z-Spread                   |
 *
 * ## Present Value Calculations
 * | Method                            | Main Inputs                    | Outputs
 * | :-------------------------------- | :----------------------------- | :------------------------- |
 * | {@link #presentValueFromZSpread}  | Z-Spread, Zero Rate Curve      | Present Value              |
 *
 * The calculations can also provide other values in addition to the price or z-spread including the accrued interest,
 * present value, and present value derivatives with respect to the z-spread. For a complete list, see the analysis
 * object {@link ZSpreadAnalysis}. It is used by the versions of these methods that perform
 * a full analysis to return the results.
 *
 * For a detailed discussion of how embedded options are handled and how to use
 * {@link OptionConvention} to customize these calculations, see the documentation for
 * {@link CashflowPresentValueCalculations}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class CashflowZSpreadCalculations {

    private CashflowZSpreadCalculations() {
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the price from the z-spread for a set of cashflows. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve. Any embedded options will be considered based upon the
     * provided option convention.
     *
     * @param cashflows        The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param zSpread          The z-spread used to calculate the discount rate.
     * @param zeroCurve        The rate curve used to calculate the discount rate.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param scenario         The market scenario to use.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @return the price for the cashflows based upon the z-spread.
     */
    public static double priceFromZSpread(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention) {

        PVAnalysis<Double> pvAndRedemption = presentValueFromZSpreadToOptionExercise(cashflows, tradeDate, settleDate,
                zSpread, zeroCurve, options, optionConvention, scenario);

        double presentValue = pvAndRedemption.getPresentValue();
        double accrued = accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);
        return price;
    }

    /**
     * Analyze the price from the z-spread for a set of cashflows can calculate the present value and other associated
     * values. For a list of the associated values, see {@link ZSpreadAnalysis}. Each cashflow will be discounted to
     * the settlement date using the z-spread and rate curve. Any embedded options will be considered based upon the
     * provided option convention.
     *
     * @param cashflows        The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param zSpread          The z-spread used to calculate the discount rate.
     * @param zeroCurve        The rate curve used to calculate the discount rate.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param scenario         The market scenario to use.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @return An analysis object containing the price and associated values.
     */
    public static ZSpreadAnalysis priceAnalysisFromZSpread(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final Scenario scenario, final PriceConvention priceConvention) {

        DerivativeStructure spreadD = new DSFactory(1, 2).variable(0, zSpread);
        PVAnalysis<DerivativeStructure> pva = presentValueFromZSpreadToOptionExercise(cashflows, tradeDate, settleDate,
                spreadD, zeroCurve, options, optionConvention, scenario);

        DerivativeStructure pvD = pva.getPresentValue();
        double presentValue = pvD.getValue();
        double accrued = accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);
        double averageLife = pva.getAverageLife();

        return new ZSpreadAnalysis(pvD, price, zSpread, accrued, pva.getRedemptionDate(), averageLife,
                tradeDate, settleDate, zeroCurve);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Z-Spread
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the z-spread from the price for a set of cashflows. Each cashflow will be discounted to the settlement
     * date using the spread applied to the rate curve. Any embedded options will be considered based upon the provided
     * option convention.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the z-spread, so a numerical solver
     * will be used. This will make this calculation typically take 4-6 times longer than the calculation of price from
     * the z-spread.
     *
     * @param cashflows        The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param price            The price to use to calculate the yield.
     * @param zeroCurve        The rate curve used to calculate the discount rate.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param scenario         The market scenario to use.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @param solverConfig     The configuration for the solver used to calculate the yield.
     * @return the price for the cashflows based upon the z-spread.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     */
    public static double zSpreadFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {
        double pv = priceConvention.presentValueFromPrice(price, accruedInterest(cashflows, settleDate, scenario));
        return zSpreadFromPresentValue(cashflows, tradeDate, settleDate, pv, zeroCurve, options, optionConvention,
                scenario, solverConfig);
    }

    /**
     * Analyze the z-spread from the price for a set of cashflows and calculate the present value and other associated
     * values. For a list of the associated values, see {@link ZSpreadAnalysis}. Each
     * cashflow will be discounted to the settlement date using the z-spread applied to the rate curve. Any embedded
     * options will be considered based upon the provided option convention.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver will
     * be used. This will make this calculation typically take 4-6 times longer than the calculation of price from the
     * yield.
     *
     * @param cashflows        The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param price            The price to use to calculate the yield.
     * @param zeroCurve        The rate curve used to calculate the discount rate.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param scenario         The market scenario to use.
     * @param solverConfig     The configuration for the solver used to calculate the yield.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @return An analysis object containing the z-spread and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     */
    public static ZSpreadAnalysis zSpreadAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {

        double pv = priceConvention.presentValueFromPrice(price, accruedInterest(cashflows, settleDate, scenario));
        double spread = zSpreadFromPresentValue(cashflows, tradeDate, settleDate, pv, zeroCurve, options,
                optionConvention, scenario, solverConfig);

        return priceAnalysisFromZSpread(cashflows, tradeDate, settleDate, spread, zeroCurve, options,
                optionConvention, scenario, priceConvention);
    }

    /**
     * Calculate the z-spread from the present value for a set of cashflows. Each cashflow will be discounted to
     * the settlement date using the yield rate and basis. Any embedded options will be considered based upon
     * the provided option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param presentValue      The present value to use to calculate the z-spread.
     * @param zeroCurve         The rate curve used to calculate the discount rate.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @param solverConfig      The configuration for the solver used to calculate the z-spread.
     * @return The z-spread for the cashflows based upon the present value.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     */
    public static double zSpreadFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final SolverConfig solverConfig) {

        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "a z-spread");
        return solveForZSpread(presentValue, solverConfig, new DerivativeStructureFunction() {
            @Override
            public double value(final double zSpread) {
                return presentValueFromZSpread(cashflows, tradeDate, settleDate, zSpread, zeroCurve,
                        options, optionConvention, scenario);
            }

            @Override
            protected DerivativeStructure valueOfVariable(final DerivativeStructure zSpread) {
                return presentValueFromZSpread(cashflows, tradeDate, settleDate, zSpread, zeroCurve,
                        options, optionConvention, scenario);
            }
        });
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the present value from the z-spread for a set of cashflows. Each cashflow will be discounted
     * to the settlement date using the z-spread applied to the rate curve. Any embedded options will be
     * considered based upon the provided option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param zSpread           The z-spread used to calculate the discount rate.
     * @param zeroCurve         The rate curve used to calculate the discount rate.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @return The present value for the cashflows based upon the z-spread.
     */
    public static double presentValueFromZSpread(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario) {
        return presentValueFromZSpreadToOptionExercise(cashflows, tradeDate, settleDate, zSpread, zeroCurve,
                options, optionConvention, scenario).getPresentValue();
    }

    /**
     * Analyze the present value from the z-spread for a set of cashflows and return the present value and it's
     * derivatives with respect to the z-spread. Each cashflow will be discounted to the settlement date using
     * the z-spread applied to the rate curve. Any embedded options will be considered based upon the provided
     * option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param zSpread           The z-spread used to calculate the discount rate.
     * @param zeroCurve         The rate curve used to calculate the discount rate.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @return The present value for the cashflows based upon the z-spread.
     */
    public static ZSpreadAnalysis presentValueFromZSpreadAnalysis(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final double zSpread,
            final ZeroRateCurve zeroCurve, final PriceConvention priceConvention, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        DerivativeStructure zSpreadD = new DSFactory(1, 2).variable(0, zSpread);
        PVAnalysis<DerivativeStructure> pva = presentValueFromZSpreadToOptionExercise(cashflows, tradeDate,
                settleDate, zSpreadD, zeroCurve, options, optionConvention, scenario);

        // Calculate the price and associated values from the present value and accrued interest.
        DerivativeStructure pvD = pva.getPresentValue();
        double presentValue = pvD.getValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);

        return new ZSpreadAnalysis(pvD, price, zSpread, accrued, pva.getRedemptionDate(), pva.getAverageLife(),
                tradeDate, settleDate, zeroCurve);
    }

    // Internal Calculations

    /**
     * Analyze the present value from the z-spread for a set of cashflows and return the present value and it's
     * derivatives with respect to the z-spread. Each cashflow will be discounted to the settlement date using
     * the z-spread applied to the rate curve. Any embedded options will be considered based upon the provided
     * option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param zSpread           The z-spread used to calculate the discount rate.
     * @param zeroCurve         The rate curve used to calculate the discount rate.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @return The present value for the cashflows based upon the z-spread.
     */
    private static DerivativeStructure presentValueFromZSpread(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final DerivativeStructure zSpread,
            final ZeroRateCurve zeroCurve, final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final Scenario scenario) {
        return presentValueFromZSpreadToOptionExercise(cashflows, tradeDate, settleDate, zSpread, zeroCurve, options,
                optionConvention, scenario).getPresentValue();
    }

    private static PVAnalysis<Double> presentValueFromZSpreadToOptionExercise(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario) {

        // A curve discounts every stream alike: the same function serves as the final-period one (F-006 design
        // section 2), and discounting directly from settlement equals discounting in steps along the curve.
        final BiFunction<LocalDate, LocalDate, Double> discount = (currentDate, futureDate) ->
                zeroCurve.discountFactor(currentDate, futureDate, zSpread);
        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate, settleDate,
                options, optionConvention, scenario, discount, discount, Cashflow::getDate, zeroCurve.getDayCount());
    }

    private static PVAnalysis<DerivativeStructure> presentValueFromZSpreadToOptionExercise(
            final CashflowSchedule cashflows, final LocalDate tradeDate, final LocalDate settleDate,
            final DerivativeStructure zSpread, final ZeroRateCurve zeroCurve, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        final BiFunction<LocalDate, LocalDate, DerivativeStructure> discount = (currentDate, futureDate) ->
                zeroCurve.discountFactor(currentDate, futureDate, zSpread);
        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate, settleDate,
                options, optionConvention, scenario, zSpread.getFactory().constant(0.0), discount, discount,
                Cashflow::getDate, zeroCurve.getDayCount());
    }

    private static double solveForZSpread(final double presentValue, final SolverConfig solverConfig,
            final UnivariateDifferentiableFunction pvFunction) {

        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(solverConfig.getAccuracy());
        UnivariateDifferentiableFunction rootFunction = new ZeroAtValueFunction(presentValue, pvFunction);
        double zSpread = solver.solve(solverConfig.getMaxEvals(), rootFunction, solverConfig.getMinValue(),
                solverConfig.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS);
        return zSpread;
    }
}
