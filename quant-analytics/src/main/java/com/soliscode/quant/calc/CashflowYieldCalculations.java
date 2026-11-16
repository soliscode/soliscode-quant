package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Function;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;
import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalArgumentException;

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
 * # One payment left
 * Where one payment is left after settlement and no option can be exercised before it (F-006 design 10.4), the
 * yield is not solved: it is the yield basis's implied rate of the payment over the present value, the basis the walk
 * discounts the payment with. A method given a {@link SolverConfig} refuses such a yield outside its bounds with the
 * solver's {@code MathIllegalArgumentException} (specifier {@code NOT_BRACKETING_INTERVAL}); a method given none
 * returns it whatever it is.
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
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
                optionConvention, priceConvention, scenario, solverConfig, true, Cashflow::getDate);
    }

    /**
     * Calculate the yield from the price for a set of cashflows, each discounted to the date the discount-to
     * function gives, with the yield basis and its final-period basis as the class description says. The yield is
     * solved within the accuracy, evaluations and bounds of the solver configuration; a price that no yield within
     * the bounds gives is refused with the solver's {@code MathIllegalArgumentException} (specifier
     * {@code NOT_BRACKETING_INTERVAL}).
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double yieldFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario, final SolverConfig solverConfig,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, solverConfig, true, Objects.requireNonNull(discountTo, "discountTo"));
    }

    /**
     * Calculate the yield from the price for a set of cashflows, with no solver configuration given. Each cashflow
     * will be discounted to its payment date using the yield rate and basis, without its final-period basis, as
     * before F-006. Any embedded options will be considered based upon the provided option convention.
     * <p>No solver configuration is given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and the closed-form yield of one payment left (F-006
     * design 10.4) is returned whatever it is, unbounded.</p>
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
     * @return The yield for the cashflows based upon the price.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     */
    public static double yieldFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario) {
        return yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, yieldBasis, options,
                optionConvention, priceConvention, scenario, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false,
                Cashflow::getDate);
    }

    /**
     * Calculate the yield from the price for a set of cashflows, each discounted to the date the discount-to
     * function gives, with the yield basis and its final-period basis as the class description says, with no solver
     * configuration given.
     * <p>No solver configuration is given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and the closed-form yield of one payment left (F-006
     * design 10.4) is returned whatever it is, unbounded.</p>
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
     * @param discountTo        The date each cashflow is discounted to.
     * @return The yield for the cashflows based upon the price.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double yieldFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false,
                Objects.requireNonNull(discountTo, "discountTo"));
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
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
                optionConvention, priceConvention, scenario, solverConfig, true, Cashflow::getDate);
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario, final SolverConfig solverConfig,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, solverConfig, true, Objects.requireNonNull(discountTo, "discountTo"));
    }

    /**
     * Analyze the yield from the price for a set of cashflows, with no solver configuration given. For a list of the
     * associated values, see {@link YieldAnalysis}. Each cashflow will be discounted to its payment date using the
     * yield rate and basis, without its final-period basis, as before F-006.
     * <p>No solver configuration is given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and the closed-form yield of one payment left (F-006
     * design 10.4) is returned whatever it is, unbounded.</p>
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
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     */
    public static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario) {
        return yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, yieldBasis, options,
                optionConvention, priceConvention, scenario, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false,
                Cashflow::getDate);
    }

    /**
     * Analyze the yield from the price for a set of cashflows, each discounted to the date the discount-to function
     * gives, with the yield basis and its final-period basis as the class description says, with no solver
     * configuration given. For a list of the associated values, see {@link YieldAnalysis}.
     * <p>No solver configuration is given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and the closed-form yield of one payment left (F-006
     * design 10.4) is returned whatever it is, unbounded.</p>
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
     * @param discountTo        The date each cashflow is discounted to.
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final PriceConvention priceConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                priceConvention, scenario, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false,
                Objects.requireNonNull(discountTo, "discountTo"));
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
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
                optionConvention, scenario, solverConfig, true, Cashflow::getDate);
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final SolverConfig solverConfig, final Function<Cashflow, LocalDate> discountTo) {
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, presentValue, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                scenario, solverConfig, true, Objects.requireNonNull(discountTo, "discountTo"));
    }

    /**
     * Calculate the yield from the present value for a set of cashflows, with no solver configuration given. Each
     * cashflow will be discounted to its payment date using the yield rate and basis, without its final-period basis,
     * as before F-006. Any embedded options will be considered based upon the provided option convention.
     * <p>No solver configuration is given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and the closed-form yield of one payment left (F-006
     * design 10.4) is returned whatever it is, unbounded.</p>
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param presentValue      The present value to use to calculate the yield.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @return The yield for the cashflows based upon the present value.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     */
    public static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario) {
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, presentValue, yieldBasis, yieldBasis, options,
                optionConvention, scenario, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false, Cashflow::getDate);
    }

    /**
     * Calculate the yield from the present value for a set of cashflows, each discounted to the date the
     * discount-to function gives, with the yield basis and its final-period basis as the class description says,
     * with no solver configuration given.
     * <p>No solver configuration is given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and the closed-form yield of one payment left (F-006
     * design 10.4) is returned whatever it is, unbounded.</p>
     *
     * @param cashflows         The cashflows to discount.
     * @param tradeDate         The date that the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param presentValue      The present value to use to calculate the yield.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param options           The embedded options.
     * @param optionConvention  The convention for considering the options.
     * @param scenario          The market scenario to use.
     * @param discountTo        The date each cashflow is discounted to.
     * @return The yield for the cashflows based upon the present value.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if {@code yieldBasis} or {@code discountTo} is {@code null}.
     */
    public static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, presentValue, yieldBasis,
                finalPeriodBasis(Objects.requireNonNull(yieldBasis, "yieldBasis")), options, optionConvention,
                scenario, BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false,
                Objects.requireNonNull(discountTo, "discountTo"));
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
        DerivativeStructure yieldD = new DSFactory(1, 2).variable(0, yield);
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
            final SolverConfig solverConfig, final boolean solverConfigGiven,
            final Function<Cashflow, LocalDate> discountTo) {
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double pv = priceConvention.presentValueFromPrice(price, accrued);
        return yieldFromPresentValue(cashflows, tradeDate, settleDate, pv, yieldBasis, finalBasis, options,
                optionConvention, scenario, solverConfig, solverConfigGiven, discountTo);
    }

    private static YieldAnalysis yieldAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final PriceConvention priceConvention, final Scenario scenario,
            final SolverConfig solverConfig, final boolean solverConfigGiven,
            final Function<Cashflow, LocalDate> discountTo) {

        // Calculate the yield from the price.
        double yield = yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis, finalBasis, options,
                optionConvention, priceConvention, scenario, solverConfig, solverConfigGiven, discountTo);

        // Use a price analysis to calculate all the associates values.
        return priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis, finalBasis, options,
                optionConvention, priceConvention, scenario, discountTo);
    }

    private static double yieldFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final SolverConfig solverConfig,
            final boolean solverConfigGiven, final Function<Cashflow, LocalDate> discountTo) {

        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "a yield");

        final OptionalDouble closedForm = closedFormYield(cashflows, tradeDate, settleDate, presentValue, yieldBasis,
                finalBasis, options, optionConvention, scenario, discountTo);
        if (closedForm.isPresent()) {
            final double yield = closedForm.getAsDouble();
            // The closed form keeps to the bounds of a solver configuration given, as the solver does (F-006 design
            // 10.4 and 3.7); with none given it is returned whatever it is.
            final double min = solverConfig.getMinValue();
            final double max = solverConfig.getMaxValue();
            if (solverConfigGiven && !(yield >= min && yield <= max)) {
                throw new MathIllegalArgumentException(LocalizedCoreFormats.NOT_BRACKETING_INTERVAL, min, max,
                        presentValueFromCashflows(cashflows, tradeDate, settleDate, min, yieldBasis, finalBasis,
                                options, optionConvention, scenario, discountTo).getPresentValue() - presentValue,
                        presentValueFromCashflows(cashflows, tradeDate, settleDate, max, yieldBasis, finalBasis,
                                options, optionConvention, scenario, discountTo).getPresentValue() - presentValue);
            }
            return yield;
        }

        return solveForYield(presentValue, solverConfig, new DerivativeStructureFunction() {
            @Override
            public double value(final double yield) {
                return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, finalBasis,
                        options, optionConvention, scenario, discountTo).getPresentValue();
            }

            @Override
            protected DerivativeStructure valueOfVariable(final DerivativeStructure yield) {
                return presentValueFromCashflows(cashflows, tradeDate, settleDate, yield, yieldBasis, finalBasis,
                        options, optionConvention, scenario, discountTo).getPresentValue();
            }
        });
    }

    /// The closed-form yield of one payment left (F-006 design 10.4), or empty where the yield must be solved: every
    /// cashflow the walk keeps after settlement is discounted to one date T; no option has an exercise date in
    /// (settlement, T]; the walk discounts the payment with one of the two bases, read from the walk itself by valuing
    /// with one discount function at one and the other at zero; the payment A and the present value are positive; and
    /// the basis's year fraction from settlement to T is positive. The yield is then the basis's implied rate of
    /// A / PV from settlement to T.
    private static OptionalDouble closedFormYield(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {

        if (!(presentValue > 0.0)) {
            return OptionalDouble.empty();
        }

        // The cashflows the walk keeps: the strict cut-off at settlement.
        final CashflowSchedule kept = cashflows.remaining(settleDate, scenario);
        if (kept.isEmpty()) {
            return OptionalDouble.empty();
        }
        final LocalDate payDate = discountTo.apply(kept.get(0));
        for (final Cashflow cf : kept) {
            if (!discountTo.apply(cf).isEqual(payDate)) {
                return OptionalDouble.empty();
            }
        }

        // No exercise date in the walk, T included: the test of DiscountBondYieldCalculations.
        final boolean exercisable = EmbeddedOption.remainingEvaluations(options, tradeDate, optionConvention).stream()
                .anyMatch(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(payDate));
        if (exercisable) {
            return OptionalDouble.empty();
        }

        // The basis the walk discounts the payment with: its amount under each discount function alone.
        final double amountOnBond = CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate,
                settleDate, options, optionConvention, scenario, (presentDate, futureDate) -> 1.0,
                (presentDate, futureDate) -> 0.0, discountTo, yieldBasis.getDayCount()).getPresentValue();
        final double amountOnFinal = CashflowPresentValueCalculations.presentValueFromCashflows(cashflows, tradeDate,
                settleDate, options, optionConvention, scenario, (presentDate, futureDate) -> 0.0,
                (presentDate, futureDate) -> 1.0, discountTo, yieldBasis.getDayCount()).getPresentValue();
        final InterestRateBasis basis;
        final double amount;
        if (amountOnBond != 0.0 && amountOnFinal == 0.0) {
            basis = yieldBasis;
            amount = amountOnBond;
        } else if (amountOnBond == 0.0 && amountOnFinal != 0.0) {
            basis = finalBasis;
            amount = amountOnFinal;
        } else {
            return OptionalDouble.empty();
        }

        if (!(amount > 0.0) || !(basis.getDayCount().yearFraction(settleDate, payDate) > 0.0)) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(basis.impliedRate(amount / presentValue, settleDate, payDate));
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
                optionConvention, scenario, yield.getFactory().constant(0.0),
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
