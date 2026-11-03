package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.ZeroAtValueFunction;
import com.soliscode.quant.math.solver.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * This class contains methods for performing yield calculations given a set of cashflows. It contains methods
 * for calculating Yield, Price and Present Value depending on the starting parameter. The calculations provided are:
 *
 * ## Price Calculations
 * | Method                          | Main Inputs                | Outputs
 * | :------------------------------ | :------------------------- | :---------------------- |
 * | {@link #priceFromYield}         | Yield                      | Price                   |
 * | {@link #priceAnalysisFromYield} | Yield                      | Price (`YieldAnalysis`) |
 *
 * ## Yield Calculations
 * | Method                          | Main Inputs                | Outputs
 * | :------------------------------ | :------------------------- | :---------------------- |
 * | {@link #yieldFromPrice}         | Price                      | Yield                   |
 * | {@link #yieldAnalysisFromPrice} | Price                      | Yield (`YieldAnalysis`) |
 * | {@link #yieldFromPresentValue}  | Present Value              | Yield                   |
 *
 * ## Present Value from Yield
 * | Method                          | Main Inputs                | Outputs
 * | :------------------------------ | :------------------------- | :---------------------- |
 * | {@link #presentValueFromYield}  | presentValue               | Yield                   |
 *
 * # Option Conventions
 * The calculations can also provide other values in addition to the price or yield including the accrued interest,
 * present value, and present value derivatives with respect to the yield. For a complete list, see the analysis object
 * {@link YieldAnalysis}. It is used by the versions of these methods that perform a full
 * analysis to return the results.
 *
 * For a detailed discussion of how embedded options are handled and how to use {@link OptionConvention} to customize
 * these calculations, see the documentation for {@link CashflowPresentValueCalculations}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see CashflowSchedule
 * @see YieldAnalysis
 */
public final class CashflowYieldCalculations {

    private CashflowYieldCalculations() {
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Price Calculations
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the price from the yield for a set of cashflows. Each cashflow will be discounted to the settlement
     * date using the yield rate and basis. Any embedded options will be considered based upon the provided option
     * convention.
     *
     * @param cashflows   The cashflows to discount.
     * @param tradeDate   The date that the bond is traded.
     * @param settleDate  The date that the trade is settled.
     * @param yield       The yield to use as the discount rate.
     * @param yieldBasis  The basis (convention) for the provided yield.
     * @param options     The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @param scenario    The market scenario to use.
     * @return The price for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double priceFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double yield, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario) {

        PVAnalysis<Double> pvAndRedemption = presentValueFromCashflows(cashflows, tradeDate, settleDate, yield,
                yieldBasis, options, optionConvention, scenario);

        double presentValue = pvAndRedemption.getPresentValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        return priceConvention.priceFromPresentValue(presentValue, accrued);
    }

    /**
     * Analyze the price from the yield for a set of cashflows can calculate the price and other associated values.
     * For a list of the associated values, see {@link YieldAnalysis}. Each cashflow will
     * be discounted to the settlement date using the yield rate and basis. Any embedded options will be considered
     * based upon the provided option convention.
     *
     * @param cashflows   The cashflows to discount.
     * @param tradeDate   The date that the bond is traded.
     * @param settleDate  The date that the trade is settled.
     * @param yield       The yield to use as the discount rate.
     * @param yieldBasis  The basis (convention) for the provided yield.
     * @param options     The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @param scenario    The market scenario to use.
     * @return An analysis object containing the price and associated values.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     * @see YieldAnalysis
     */
    public static YieldAnalysis priceAnalysisFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate,  final double yield, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario) {

        // Calculate the present value from the cashflows based upon the yield. Using DerivativeStructure so we
        // can calculate the duration and convexity at the same time.
        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        PVAnalysis<DerivativeStructure> pvAndRedemption = presentValueFromCashflows(cashflows, tradeDate,
                settleDate, yieldD, yieldBasis, options, optionConvention, scenario);

        DerivativeStructure pvD = pvAndRedemption.getPresentValue();
        LocalDate redemptionDate = pvAndRedemption.getRedemptionDate();

        // Calculate the price and associated values from the present value and accrued interest.
        double presentValue = pvD.getValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);

        return new YieldAnalysis(pvD, price, yield, settleDate, redemptionDate, accrued);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Yield Calculations
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the yield from the price for a set of cashflows. Each cashflow will be discounted to the settlement
     * date using the yield rate and basis. Any embedded options will be considered based upon the provided option
     * convention.
     * <p>For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver
     * will be used. This will make this calculation typically take 4-6 times longer than the calculation of price
     * from the yield.</p>
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param price             The price to use to calculate the yield.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @param scenario          The market scenario to use.
     * @param solverConfig      The configuration for the solver used to calculate the yield.
     * @return The price for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     * @see SolverConfig
     */
    public static double yieldFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario, final SolverConfig solverConfig) {
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double pv = priceConvention.presentValueFromPrice(price, accrued);
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, pv, yieldBasis, options, optionConvention,
                scenario, solverConfig);
    }

    /**
     * Analyze the yield from the price for a set of cashflows and calculate the yield and other associated values.
     * For a list of the associated values, see {@link YieldAnalysis}. Each cashflow will
     * be discounted to the settlement date using the yield rate and basis. Any embedded options will be considered
     * based upon the provided option convention.
     * <p>For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver
     * will be used. This will make this calculation typically take 4-6 times longer than the calculation of price
     * from the yield.</p>
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param price             The price to use to calculate the yield.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @param scenario          The market scenario to use.
     * @param solverConfig      The configuration for the solver used to calculate the yield.
     * @return An analysis object containing the yield and associated values.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     * @see SolverConfig
     */
    public static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario, final SolverConfig solverConfig) {

        // Calculate the yield from the price.
        double yield = yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, options,
                optionConvention, priceConvention, scenario, solverConfig);

        // Use a price analysis to calculate all the associates values.
        return priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, options,
                optionConvention, priceConvention, scenario);
    }

    /**
     * Calculate the yield from the present value for a set of cashflows. Each cashflow will be discounted to the
     * settlement date using the yield rate and basis. Any embedded options will be considered based upon the
     * provided option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param presentValue      The present value to use to calculate the yield.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @param solverConfig      The configuration for the solver used to calculate the yield.
     * @return The yield for the cashflows based upon the present value.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     * @see SolverConfig
     */
    public static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final SolverConfig solverConfig) {

        if (cashflows.maxDate().map(d -> !d.isAfter(settleDate)).orElse(true)) {
            // If there are no cashflows after the settlement date, we can't compute a yield.
            return 0.0;
        } else {
            return solveForYield(presentValue, solverConfig, new UnivariateDifferentiableFunction() {
                @Override
                public double value(final double yield) {
                return presentValueFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, options,
                        optionConvention, scenario);
                }

                @Override
                public DerivativeStructure value(final DerivativeStructure yield) throws DimensionMismatchException {
                    return presentValueFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, options,
                            optionConvention, scenario);
                }
            });
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Present Value Calculations
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the present value from the yield for a set of cashflows. Each cashflow will be discounted to the
     * settlement date using the yield rate and basis. Any embedded options will be considered based upon the
     * provided option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param yield             The yield to use as the discount rate.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @return The present value for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double presentValueFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double yield, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario) {
        return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, options,
                optionConvention, scenario).getPresentValue();
    }

    /**
     * Analyze the present value from the yield for a set of cashflows and return the present value and it's
     * derivatives with respect to the yield. Each cashflow will be discounted to the settlement date using
     * the yield rate and basis. Any embedded options will be considered based upon the provided option convention.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param yield             The yield to use as the discount rate.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @return The present value for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see OptionConvention
     */
    public static DerivativeStructure presentValueFromYield(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final DerivativeStructure yield,
            final InterestRateBasis yieldBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {
        return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, options,
                optionConvention, scenario).getPresentValue();
    }



    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Internal
    // ----------------------------------------------------------------------------------------------------------------

    private static PVAnalysis<Double> presentValueFromCashflows(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final double yield,
            final InterestRateBasis yieldBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate, settleDate, options,
                optionConvention, scenario, (presentDate, futureDate) -> yieldBasis.discountFactor(yield, presentDate,
                        futureDate));
    }

    private static PVAnalysis<DerivativeStructure> presentValueFromCashflows(
            final CashflowSchedule cashflows, final LocalDate tradeDate, final LocalDate settleDate,
            final DerivativeStructure yield, final InterestRateBasis yieldBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate, settleDate, options,
                optionConvention, scenario, yield.createConstant(0.0), (presentDate,
                        futureDate) -> yieldBasis.discountFactor(yield, presentDate, futureDate));
    }

    static double solveForYield(final double presentValue, final SolverConfig solverConfig,
            final UnivariateDifferentiableFunction pvFunction) {

        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(solverConfig.getAccuracy());
        UnivariateDifferentiableFunction rootFunction = new ZeroAtValueFunction(presentValue, pvFunction);

        // todo: Catch and handle unlikely yield values

        return solver.solve(solverConfig.getMaxEvals(), rootFunction, solverConfig.getMinValue(),
                solverConfig.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS);
    }
}
