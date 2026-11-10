package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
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
 * # Discount functions and the date discounted to
 * Each method has two forms (F-006 design sections 2, 3.2 and 3.4). The form that takes a discount-to function
 * builds two discount functions from the yield basis: the bond's, from the basis itself, and the final-period one,
 * from {@link InterestRateBasis#getFinalPeriodBasis()} (the basis itself when it has none), which discounts a stream
 * whose final coupon period holds settlement; it discounts each cashflow to the date the function gives, such as
 * {@code Cashflow::getScheduledDate}. The form without it is the calculation as it was before F-006: one discount
 * function from the basis, whatever final-period basis it holds, to each cashflow's payment date. Average life is
 * measured on the yield basis's day count.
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
     * Calculate the price from the yield for a set of cashflows. Each cashflow will be discounted to its payment date
     * using the yield rate and basis, without its final-period basis, as before F-006. Any embedded options will be
     * considered based upon the provided option convention.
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
        return priceFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, yieldBasis, options,
                optionConvention, priceConvention, scenario, Cashflow::getDate);
    }

    /**
     * Calculate the price from the yield for a set of cashflows, each discounted to the date the discount-to
     * function gives, with the yield basis and its final-period basis as the class description says. Any embedded
     * options will be considered based upon the provided option convention.
     *
     * @param cashflows        The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @param scenario         The market scenario to use.
     * @param discountTo       The date each cashflow is discounted to.
     * @return The price for the cashflows based upon the yield.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double priceFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double yield, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return priceFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, Objects.requireNonNull(discountTo, "discountTo"));
    }

    /**
     * Analyze the price from the yield for a set of cashflows can calculate the price and other associated values.
     * For a list of the associated values, see {@link YieldAnalysis}. Each cashflow will be discounted to its payment
     * date using the yield rate and basis, without its final-period basis, as before F-006. Any embedded options will
     * be considered based upon the provided option convention.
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
        return priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, yieldBasis, options,
                optionConvention, priceConvention, scenario, Cashflow::getDate);
    }

    /**
     * Analyze the price from the yield for a set of cashflows, each discounted to the date the discount-to function
     * gives, with the yield basis and its final-period basis as the class description says. For a list of the
     * associated values, see {@link YieldAnalysis}.
     *
     * @param cashflows        The cashflows to discount.
     * @param tradeDate        The date that the bond is traded.
     * @param settleDate       The date that the trade is settled.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param priceConvention  The price convention (i.e. clean price, dirty price).
     * @param scenario         The market scenario to use.
     * @param discountTo       The date each cashflow is discounted to.
     * @return An analysis object containing the price and associated values.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static YieldAnalysis priceAnalysisFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate,  final double yield, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, Objects.requireNonNull(discountTo, "discountTo"));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Yield Calculations
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the yield from the price for a set of cashflows. Each cashflow will be discounted to its payment date
     * using the yield rate and basis, without its final-period basis, as before F-006. Any embedded options will be
     * considered based upon the provided option convention.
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
        return yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, yieldBasis, options,
                optionConvention, priceConvention, scenario, solverConfig, Cashflow::getDate);
    }

    /**
     * Calculate the yield from the price for a set of cashflows, each discounted to the date the discount-to
     * function gives, with the yield basis and its final-period basis as the class description says. The yield is
     * solved within the accuracy, evaluations and bounds of the solver configuration; a price that no yield within
     * the bounds gives is refused with the solver's {@code NoBracketingException}.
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
     * @param discountTo        The date each cashflow is discounted to.
     * @return The yield for the cashflows based upon the price.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double yieldFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario, final SolverConfig solverConfig,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, solverConfig, Objects.requireNonNull(discountTo, "discountTo"));
    }

    /**
     * Analyze the yield from the price for a set of cashflows and calculate the yield and other associated values.
     * For a list of the associated values, see {@link YieldAnalysis}. Each cashflow will be discounted to its payment
     * date using the yield rate and basis, without its final-period basis, as before F-006. Any embedded options will
     * be considered based upon the provided option convention.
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
        return yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, yieldBasis, options,
                optionConvention, priceConvention, scenario, solverConfig, Cashflow::getDate);
    }

    /**
     * Analyze the yield from the price for a set of cashflows, each discounted to the date the discount-to function
     * gives, with the yield basis and its final-period basis as the class description says. For a list of the
     * associated values, see {@link YieldAnalysis}.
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
     * @param discountTo        The date each cashflow is discounted to.
     * @return An analysis object containing the yield and associated values.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario, final SolverConfig solverConfig,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, solverConfig, Objects.requireNonNull(discountTo, "discountTo"));
    }

    /**
     * Calculate the yield from the present value for a set of cashflows. Each cashflow will be discounted to its
     * payment date using the yield rate and basis, without its final-period basis, as before F-006. Any embedded
     * options will be considered based upon the provided option convention.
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
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, presentValue, yieldBasis, yieldBasis, options,
                optionConvention, scenario, solverConfig, Cashflow::getDate);
    }

    /**
     * Calculate the yield from the present value for a set of cashflows, each discounted to the date the
     * discount-to function gives, with the yield basis and its final-period basis as the class description says.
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
     * @param discountTo        The date each cashflow is discounted to.
     * @return The yield for the cashflows based upon the present value.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final SolverConfig solverConfig, final Function<Cashflow, LocalDate> discountTo) {
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, presentValue, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                scenario, solverConfig, Objects.requireNonNull(discountTo, "discountTo"));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Present Value Calculations
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the present value from the yield for a set of cashflows. Each cashflow will be discounted to its
     * payment date using the yield rate and basis, without its final-period basis, as before F-006. Any embedded
     * options will be considered based upon the provided option convention.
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
        return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, yieldBasis, options,
                optionConvention, scenario, Cashflow::getDate).getPresentValue();
    }

    /**
     * Calculate the present value from the yield for a set of cashflows, each discounted to the date the
     * discount-to function gives, with the yield basis and its final-period basis as the class description says.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param yield             The yield to use as the discount rate.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @param discountTo        The date each cashflow is discounted to.
     * @return The present value for the cashflows based upon the yield.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double presentValueFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double yield, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                scenario, Objects.requireNonNull(discountTo, "discountTo")).getPresentValue();
    }

    /**
     * Analyze the present value from the yield for a set of cashflows and return the present value and it's
     * derivatives with respect to the yield. Each cashflow will be discounted to its payment date using the yield
     * rate and basis, without its final-period basis, as before F-006. Any embedded options will be considered based
     * upon the provided option convention.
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
        return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, yieldBasis, options,
                optionConvention, scenario, Cashflow::getDate).getPresentValue();
    }

    /**
     * Analyze the present value from the yield for a set of cashflows and return the present value and it's
     * derivatives with respect to the yield, each cashflow discounted to the date the discount-to function gives,
     * with the yield basis and its final-period basis as the class description says.
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param yield             The yield to use as the discount rate.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @param discountTo        The date each cashflow is discounted to.
     * @return The present value for the cashflows based upon the yield.
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static DerivativeStructure presentValueFromYield(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final DerivativeStructure yield,
            final InterestRateBasis yieldBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                scenario, Objects.requireNonNull(discountTo, "discountTo")).getPresentValue();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Implementations
    // ----------------------------------------------------------------------------------------------------------------

    private static double priceFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double yield, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final PriceConvention priceConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {

        PVAnalysis<Double> pvAndRedemption = presentValueFromCashflows(cashflows, tradeDate, settleDate, yield,
                yieldBasis, finalBasis, options, optionConvention, scenario, discountTo);

        double presentValue = pvAndRedemption.getPresentValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        return priceConvention.priceFromPresentValue(presentValue, accrued);
    }

    private static YieldAnalysis priceAnalysisFromYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate,  final double yield, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final PriceConvention priceConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {

        // Calculate the present value from the cashflows based upon the yield. Using DerivativeStructure so we
        // can calculate the duration and convexity at the same time.
        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        PVAnalysis<DerivativeStructure> pvAndRedemption = presentValueFromCashflows(cashflows, tradeDate,
                settleDate, yieldD, yieldBasis, finalBasis, options, optionConvention, scenario, discountTo);

        DerivativeStructure pvD = pvAndRedemption.getPresentValue();
        LocalDate redemptionDate = pvAndRedemption.getRedemptionDate();

        // Calculate the price and associated values from the present value and accrued interest.
        double presentValue = pvD.getValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);

        return new YieldAnalysis(pvD, price, yield, settleDate, redemptionDate, pvAndRedemption.getRedemptionPrice(),
                accrued);
    }

    private static double yieldFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final PriceConvention priceConvention, final Scenario scenario,
            final SolverConfig solverConfig, final Function<Cashflow, LocalDate> discountTo) {
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double pv = priceConvention.presentValueFromPrice(price, accrued);
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, pv, yieldBasis, finalBasis, options,
                optionConvention, scenario, solverConfig, discountTo);
    }

    private static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final PriceConvention priceConvention, final Scenario scenario,
            final SolverConfig solverConfig, final Function<Cashflow, LocalDate> discountTo) {

        // Calculate the yield from the price.
        double yield = yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, finalBasis, options,
                optionConvention, priceConvention, scenario, solverConfig, discountTo);

        // Use a price analysis to calculate all the associates values.
        return priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, finalBasis, options,
                optionConvention, priceConvention, scenario, discountTo);
    }

    private static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final SolverConfig solverConfig,
            final Function<Cashflow, LocalDate> discountTo) {

        if (cashflows.maxDate().map(d -> !d.isAfter(settleDate)).orElse(true)) {
            // If there are no cashflows after the settlement date, we can't compute a yield.
            return 0.0;
        } else {
            return solveForYield(presentValue, solverConfig, new UnivariateDifferentiableFunction() {
                @Override
                public double value(final double yield) {
                    return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, finalBasis,
                            options, optionConvention, scenario, discountTo).getPresentValue();
                }

                @Override
                public DerivativeStructure value(final DerivativeStructure yield) throws DimensionMismatchException {
                    return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, finalBasis,
                            options, optionConvention, scenario, discountTo).getPresentValue();
                }
            });
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Internal
    // ----------------------------------------------------------------------------------------------------------------

    private static PVAnalysis<Double> presentValueFromCashflows(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final double yield,
            final InterestRateBasis yieldBasis, final InterestRateBasis finalPeriodBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {

        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate, settleDate, options,
                optionConvention, scenario,
                (presentDate, futureDate) -> yieldBasis.discountFactor(yield, presentDate, futureDate),
                (presentDate, futureDate) -> finalPeriodBasis.discountFactor(yield, presentDate, futureDate),
                discountTo, yieldBasis.getDayCount());
    }

    private static PVAnalysis<DerivativeStructure> presentValueFromCashflows(
            final CashflowSchedule cashflows, final LocalDate tradeDate, final LocalDate settleDate,
            final DerivativeStructure yield, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalPeriodBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {

        return CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate, settleDate, options,
                optionConvention, scenario, yield.createConstant(0.0),
                (presentDate, futureDate) -> yieldBasis.discountFactor(yield, presentDate, futureDate),
                (presentDate, futureDate) -> finalPeriodBasis.discountFactor(yield, presentDate, futureDate),
                discountTo, yieldBasis.getDayCount());
    }

    /// The final-period basis of a yield basis, or the basis itself when it has none.
    private static InterestRateBasis finalPeriodBasis(final InterestRateBasis yieldBasis) {
        return yieldBasis.getFinalPeriodBasis().orElse(yieldBasis);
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
