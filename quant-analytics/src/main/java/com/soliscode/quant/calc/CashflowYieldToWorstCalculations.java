/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.hipparchus.analysis.differentiation.Derivative;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;
import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalArgumentException;
import org.jspecify.annotations.Nullable;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * This utility class contains price-yield calculations to worst: the lowest of the yields to each date on which the
 * issuer may redeem the bond in whole and to maturity, and the lowest of the prices to them. This is MSRB Rule G-15's
 * "lower of call or maturity" (G-15(a)(i)(A)(5)), FINRA's "the lower of yield to call (if the bond is callable) or
 * yield to maturity, or so-called "yield-to-worst"" (Regulatory Notice 08-52), and IFT's "Yield is calculated for every
 * scenario. The lowest yield is called the yield-to-worst" (Introduction to Fixed Income Valuation, Level I notes,
 * part 4) (F-006 design section 12.1).
 *
 * # The redemptions
 * The redemptions tried are each exercise date after the settlement date of an in-whole call
 * ({@link EmbeddedFullCallOption}) that {@link EmbeddedOption#remainingEvaluations} gives under
 * {@link OptionConventions#ONLY_OPTIMAL_CALLS}, after its notice, and maturity. In-part calls and puts are not
 * redemptions to worst. A certain redemption ({@link EmbeddedOption#isCertain()}, a pre-refunding or a mandatory
 * tender) is not a choice: it is on every path, so a redemption after it prices to it. The calculation takes no option
 * convention.
 *
 * # One redemption, valued by the walk
 * Each redemption is valued by the present-value walk of {@link CashflowYieldCalculations} (for a zero, of
 * {@link DiscountBondYieldCalculations}), with the redemption forced: a full call at the call's price on its exercise
 * date, exercised always, with the bond's certain redemptions; or maturity, with the certain redemptions alone (F-006
 * design section 12.2). Each so takes every rule of the walk: the final-period basis, the coupon accrued to a call
 * between coupon dates (R-06), the date discounted to, the notional outstanding and the scenario. A subclass of
 * {@link EmbeddedFullCallOption} of a caller's own is redeemed at its price as a plain full call.
 *
 * The price from a yield to worst is the lowest price over the redemptions. The yield to worst from a price is the
 * yield at which the lowest price is the price given, solved once within the solver configuration's bounds: it is
 * refused with the solver's {@code SolverException} ({@code NO_BRACKET}) only
 * when the yield to worst itself lies outside them. With
 * no redemption but maturity, it is the yield to maturity, with its closed form for one payment left (F-006 design
 * 10.4). Where two redemptions give the same lowest price, the later is reported (requirements D-5).
 *
 * # Forms
 * The methods that take a {@code discountTo} function follow F-006 as {@link CashflowYieldCalculations}'s forms with
 * one do: the yield basis and its final-period basis, each cashflow discounted to the date the function gives. A form
 * given a {@link SolverConfig} solves within it, and bounds a closed-form yield by it; a form given none solves with
 * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG} and bounds no closed form. The methods that take a zero's
 * redemption are {@link DiscountBondYieldCalculations}' redemption form, on the bond's period dates. The methods that
 * take neither are the calculation as it was before F-006: the yield basis without its final-period basis, payment
 * dates, an empty scenario, and {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG} given.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see CashflowPresentValueCalculations
 * @see YieldAnalysis
 */
public final class CashflowYieldToWorstCalculations {

    private CashflowYieldToWorstCalculations() {
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Before F-006
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the price from the yield to worst for a set of cashflows, as before F-006 (the class description).
     *
     * @param cashflows       The cashflows to discount.
     * @param yield           The yield to use as the discount rate.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return The lowest price over the redemptions at the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double priceFromYieldToWorst(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {
        return priceToWorst(beforeF006(cashflows, yieldBasis, tradeDate, settleDate, priceConvention), yield,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Analyze the price from the yield to worst for a set of cashflows, as before F-006 (the class description). For
     * a list of the associated values, see {@link YieldAnalysis}; its redemption is the one that sets the worst.
     *
     * @param cashflows       The cashflows to discount.
     * @param yield           The yield to use as the discount rate.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return An analysis object containing the price and associated values.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     * @see YieldAnalysis
     */
    public static YieldAnalysis priceFromYieldToWorstAnalysis(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {
        return priceAnalysisToWorst(beforeF006(cashflows, yieldBasis, tradeDate, settleDate, priceConvention), yield,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows, as before F-006 (the class description).
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return The yield to worst.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double yieldToWorstFromPrice(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {
        return yieldToWorst(beforeF006(cashflows, yieldBasis, tradeDate, settleDate, priceConvention), price,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows, and the present value and other associated
     * values, as before F-006 (the class description). For a list of the associated values, see
     * {@link YieldAnalysis}; its redemption is the one that sets the worst.
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param options         The embedded options.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<EmbeddedOption> options, final PriceConvention priceConvention) {
        return yieldAnalysisToWorst(beforeF006(cashflows, yieldBasis, tradeDate, settleDate, priceConvention), price,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Cashflows, with the market conventions
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the price from the yield to worst for a set of cashflows: the lowest of the prices to each in-whole
     * call date and to maturity (G-15's lower of call or maturity, the class description), each discounted to the
     * date the discount-to function gives, with the yield basis and its final-period basis.
     *
     * @param cashflows       The cashflows to discount.
     * @param yield           The yield to use as the discount rate.
     * @param yieldBasis      The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @param scenario        The market scenario to use.
     * @param discountTo      The date each cashflow is discounted to.
     * @return The lowest price over the redemptions at the yield.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double priceFromYieldToWorst(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return priceToWorst(withConventions(cashflows, yieldBasis, tradeDate, settleDate, priceConvention, scenario,
                discountTo, null), yield, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Analyze the price from the yield to worst for a set of cashflows, as
     * {@link #priceFromYieldToWorst(CashflowSchedule, double, InterestRateBasis, LocalDate, LocalDate,
     * PriceConvention, List, Scenario, Function)} prices it. The analysis's redemption
     * ({@link YieldAnalysis#getPriceToDate()}, {@link YieldAnalysis#getRedemptionPrice()}) is the one that sets the
     * worst.
     *
     * @param cashflows       The cashflows to discount.
     * @param yield           The yield to use as the discount rate.
     * @param yieldBasis      The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @param scenario        The market scenario to use.
     * @param discountTo      The date each cashflow is discounted to.
     * @return An analysis object containing the price and associated values.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis priceFromYieldToWorstAnalysis(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return priceAnalysisToWorst(withConventions(cashflows, yieldBasis, tradeDate, settleDate, priceConvention,
                scenario, discountTo, null), yield, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows: the lowest of the yields to each in-whole
     * call date and to maturity (G-15's lower of call or maturity, the class description), each cashflow discounted
     * to the date the discount-to function gives, with the yield basis and its final-period basis, solved with the
     * default solver configuration.
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @param scenario        The market scenario to use.
     * @param discountTo      The date each cashflow is discounted to.
     * @return The yield to worst.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldToWorstFromPrice(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldToWorst(withConventions(cashflows, yieldBasis, tradeDate, settleDate, priceConvention, scenario,
                discountTo, null), price, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows, as
     * {@link #yieldToWorstFromPrice(CashflowSchedule, double, InterestRateBasis, LocalDate, LocalDate,
     * PriceConvention, List, Scenario, Function)} does, solved within the accuracy, evaluations and bounds of the
     * solver configuration. A yield to worst outside the bounds is refused with the solver's
     * {@code SolverException} ({@code NO_BRACKET}).
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @param scenario        The market scenario to use.
     * @param solverConfig    The accuracy, evaluations and bounds of the yield solver.
     * @param discountTo      The date each cashflow is discounted to.
     * @return The yield to worst.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldToWorstFromPrice(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options, final Scenario scenario,
            final SolverConfig solverConfig, final Function<Cashflow, LocalDate> discountTo) {
        return yieldToWorst(withConventions(cashflows, yieldBasis, tradeDate, settleDate, priceConvention, scenario,
                discountTo, Objects.requireNonNull(solverConfig, "solverConfig")), price,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows, as
     * {@link #yieldToWorstFromPrice(CashflowSchedule, double, InterestRateBasis, LocalDate, LocalDate,
     * PriceConvention, List, Scenario, Function)} does, and the analysis at that yield. The analysis's redemption
     * ({@link YieldAnalysis#getPriceToDate()}, {@link YieldAnalysis#getRedemptionPrice()}) is the one that sets the
     * worst.
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @param scenario        The market scenario to use.
     * @param discountTo      The date each cashflow is discounted to.
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo) {
        return yieldAnalysisToWorst(withConventions(cashflows, yieldBasis, tradeDate, settleDate, priceConvention,
                scenario, discountTo, null), price, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows and the analysis at that yield, as
     * {@link #yieldToWorstFromPriceAnalysis(CashflowSchedule, double, InterestRateBasis, LocalDate, LocalDate,
     * PriceConvention, List, Scenario, Function)} does, solved within the accuracy, evaluations and bounds of the
     * solver configuration.
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @param scenario        The market scenario to use.
     * @param solverConfig    The accuracy, evaluations and bounds of the yield solver.
     * @param discountTo      The date each cashflow is discounted to.
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options, final Scenario scenario,
            final SolverConfig solverConfig, final Function<Cashflow, LocalDate> discountTo) {
        return yieldAnalysisToWorst(withConventions(cashflows, yieldBasis, tradeDate, settleDate, priceConvention,
                scenario, discountTo, Objects.requireNonNull(solverConfig, "solverConfig")), price,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // A zero, with the market conventions
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the price from the yield to worst for a discount bond: the lowest of the prices to each in-whole call
     * date and to maturity (G-15's lower of call or maturity, the class description), each valued by
     * {@link DiscountBondYieldCalculations#priceFromYield(PrincipalPayment, Function, double, double,
     * InterestRateBasis, LocalDate, LocalDate, List, List, OptionConvention)} on the bond's period dates.
     *
     * @param redemption  The redemption at maturity, whose scheduled date is the maturity.
     * @param discountTo  The date the redemption is discounted to.
     * @param notional    The notional amount of the bond.
     * @param yield       The yield to use as the discount rate.
     * @param yieldBasis  The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate   The trade date, which decides the options remaining.
     * @param settleDate  The settlement date to discount the redemptions to.
     * @param periodDates The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options     The embedded options.
     * @return The lowest price over the redemptions at the yield.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double priceFromYieldToWorst(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options) {
        return priceToWorst(zero(redemption, discountTo, notional, yieldBasis, tradeDate, settleDate, periodDates,
                null), yield, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Analyze the price from the yield to worst for a discount bond, as
     * {@link #priceFromYieldToWorst(PrincipalPayment, Function, double, double, InterestRateBasis, LocalDate,
     * LocalDate, List, List)} prices it. The analysis's redemption ({@link YieldAnalysis#getPriceToDate()},
     * {@link YieldAnalysis#getRedemptionPrice()}) is the one that sets the worst.
     *
     * @param redemption  The redemption at maturity, whose scheduled date is the maturity.
     * @param discountTo  The date the redemption is discounted to.
     * @param notional    The notional amount of the bond.
     * @param yield       The yield to use as the discount rate.
     * @param yieldBasis  The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate   The trade date, which decides the options remaining.
     * @param settleDate  The settlement date to discount the redemptions to.
     * @param periodDates The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options     The embedded options.
     * @return An analysis object containing the price and associated values.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis priceFromYieldToWorstAnalysis(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options) {
        return priceAnalysisToWorst(zero(redemption, discountTo, notional, yieldBasis, tradeDate, settleDate,
                periodDates, null), yield, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a discount bond: the lowest of the yields to each in-whole call
     * date and to maturity (G-15's lower of call or maturity, the class description), on the bond's period dates,
     * solved with the default solver configuration.
     *
     * @param redemption  The redemption at maturity, whose scheduled date is the maturity.
     * @param discountTo  The date the redemption is discounted to.
     * @param notional    The notional amount of the bond.
     * @param price       The price of the bond.
     * @param yieldBasis  The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate   The trade date, which decides the options remaining.
     * @param settleDate  The settlement date to discount the redemptions to.
     * @param periodDates The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options     The embedded options.
     * @return The yield to worst.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldToWorstFromPrice(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options) {
        return yieldToWorst(zero(redemption, discountTo, notional, yieldBasis, tradeDate, settleDate, periodDates,
                null), price, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a discount bond, as
     * {@link #yieldToWorstFromPrice(PrincipalPayment, Function, double, double, InterestRateBasis, LocalDate,
     * LocalDate, List, List)} does, solved within the accuracy, evaluations and bounds of the solver configuration. A
     * yield to worst outside the bounds is refused with the solver's {@code SolverException} ({@code NO_BRACKET}).
     *
     * @param redemption   The redemption at maturity, whose scheduled date is the maturity.
     * @param discountTo   The date the redemption is discounted to.
     * @param notional     The notional amount of the bond.
     * @param price        The price of the bond.
     * @param yieldBasis   The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate    The trade date, which decides the options remaining.
     * @param settleDate   The settlement date to discount the redemptions to.
     * @param periodDates  The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options      The embedded options.
     * @param solverConfig The accuracy, evaluations and bounds of the yield solver.
     * @return The yield to worst.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldToWorstFromPrice(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options, final SolverConfig solverConfig) {
        return yieldToWorst(zero(redemption, discountTo, notional, yieldBasis, tradeDate, settleDate, periodDates,
                Objects.requireNonNull(solverConfig, "solverConfig")), price,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a discount bond, as
     * {@link #yieldToWorstFromPrice(PrincipalPayment, Function, double, double, InterestRateBasis, LocalDate,
     * LocalDate, List, List)} does, and the analysis at that yield. The analysis's redemption
     * ({@link YieldAnalysis#getPriceToDate()}, {@link YieldAnalysis#getRedemptionPrice()}) is the one that sets the
     * worst.
     *
     * @param redemption  The redemption at maturity, whose scheduled date is the maturity.
     * @param discountTo  The date the redemption is discounted to.
     * @param notional    The notional amount of the bond.
     * @param price       The price of the bond.
     * @param yieldBasis  The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate   The trade date, which decides the options remaining.
     * @param settleDate  The settlement date to discount the redemptions to.
     * @param periodDates The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options     The embedded options.
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options) {
        return yieldAnalysisToWorst(zero(redemption, discountTo, notional, yieldBasis, tradeDate, settleDate,
                periodDates, null), price, redemptionsToWorst(options, tradeDate, settleDate));
    }

    /**
     * Calculate the yield to worst from the price for a discount bond and the analysis at that yield, as
     * {@link #yieldToWorstFromPriceAnalysis(PrincipalPayment, Function, double, double, InterestRateBasis, LocalDate,
     * LocalDate, List, List)} does, solved within the accuracy, evaluations and bounds of the solver configuration.
     *
     * @param redemption   The redemption at maturity, whose scheduled date is the maturity.
     * @param discountTo   The date the redemption is discounted to.
     * @param notional     The notional amount of the bond.
     * @param price        The price of the bond.
     * @param yieldBasis   The basis (convention) for the yield, with its final-period basis if any.
     * @param tradeDate    The trade date, which decides the options remaining.
     * @param settleDate   The settlement date to discount the redemptions to.
     * @param periodDates  The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options      The embedded options.
     * @param solverConfig The accuracy, evaluations and bounds of the yield solver.
     * @return An analysis object containing the yield and associated values.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options, final SolverConfig solverConfig) {
        return yieldAnalysisToWorst(zero(redemption, discountTo, notional, yieldBasis, tradeDate, settleDate,
                periodDates, Objects.requireNonNull(solverConfig, "solverConfig")), price,
                redemptionsToWorst(options, tradeDate, settleDate));
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Internal Calculations
    // ----------------------------------------------------------------------------------------------------------------

    /// A redemption the buyer may be redeemed on, as the option set that forces it in the walk and the convention it
    /// is valued under (F-006 design section 12.2).
    ///
    /// @param options    the options that force the redemption: the forced call, if any, and the certain options.
    /// @param convention the convention the walk to it is valued under.
    public record Redemption(List<EmbeddedOption> options, OptionConvention convention) {

        /// Makes the redemption, copying the options.
        ///
        /// @param options    the options that force the redemption.
        /// @param convention the convention the walk to it is valued under.
        /// @throws NullPointerException if an argument, or an option, is `null`.
        public Redemption {
            options = List.copyOf(Objects.requireNonNull(options, "options"));
            Objects.requireNonNull(convention, "convention");
        }
    }

    /// The walk one redemption is valued by: the cash-flow present value or the zero's.
    private interface Walk {

        /// The price to the redemption at the yield.
        double price(double yield, Redemption redemption);

        /// The analysis of the price to the redemption at the yield.
        YieldAnalysis priceAnalysis(double yield, Redemption redemption);

        /// The yield to the redemption from the price, with this walk's solver configuration.
        double yieldFromPrice(double price, Redemption redemption);

        /// The yield to the redemption from the price and its analysis, with this walk's solver configuration.
        YieldAnalysis yieldAnalysisFromPrice(double price, Redemption redemption);

        /// The present value a price stands for.
        double presentValueFromPrice(double price);

        /// Refuses a settlement after which nothing remains to solve a yield for (#54).
        void requireRemaining();

        /// The solver configuration the minimum is solved with.
        SolverConfig solverConfig();
    }

    /// The cash-flow walk ([CashflowYieldCalculations]): with the conventions where `discountTo` is given, else as
    /// before F-006; with the solver configuration given, else the default with no bound on a closed form.
    private record CashflowWalk(CashflowSchedule cashflows, InterestRateBasis yieldBasis, LocalDate tradeDate,
            LocalDate settleDate, PriceConvention priceConvention, Scenario scenario,
            @Nullable Function<Cashflow, LocalDate> discountTo, @Nullable SolverConfig givenSolverConfig)
            implements Walk {

        @Override
        public double price(final double yield, final Redemption r) {
            final Function<Cashflow, LocalDate> to = discountTo;
            return to == null
                    ? CashflowYieldCalculations.priceFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis,
                            r.options(), r.convention(), priceConvention, scenario)
                    : CashflowYieldCalculations.priceFromYield(cashflows, tradeDate, settleDate, yield, yieldBasis,
                            r.options(), r.convention(), priceConvention, scenario, to);
        }

        @Override
        public YieldAnalysis priceAnalysis(final double yield, final Redemption r) {
            final Function<Cashflow, LocalDate> to = discountTo;
            return to == null
                    ? CashflowYieldCalculations.priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield,
                            yieldBasis, r.options(), r.convention(), priceConvention, scenario)
                    : CashflowYieldCalculations.priceAnalysisFromYield(cashflows, tradeDate, settleDate, yield,
                            yieldBasis, r.options(), r.convention(), priceConvention, scenario, to);
        }

        @Override
        public double yieldFromPrice(final double price, final Redemption r) {
            final Function<Cashflow, LocalDate> to = discountTo;
            final SolverConfig config = givenSolverConfig;
            if (to == null) {
                return config == null
                        ? CashflowYieldCalculations.yieldFromPrice(cashflows, tradeDate, settleDate, price,
                                yieldBasis, r.options(), r.convention(), priceConvention, scenario)
                        : CashflowYieldCalculations.yieldFromPrice(cashflows, tradeDate, settleDate, price,
                                yieldBasis, r.options(), r.convention(), priceConvention, scenario, config);
            }
            return config == null
                    ? CashflowYieldCalculations.yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                            r.options(), r.convention(), priceConvention, scenario, to)
                    : CashflowYieldCalculations.yieldFromPrice(cashflows, tradeDate, settleDate, price, yieldBasis,
                            r.options(), r.convention(), priceConvention, scenario, config, to);
        }

        @Override
        public YieldAnalysis yieldAnalysisFromPrice(final double price, final Redemption r) {
            final Function<Cashflow, LocalDate> to = discountTo;
            final SolverConfig config = givenSolverConfig;
            if (to == null) {
                return config == null
                        ? CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price,
                                yieldBasis, r.options(), r.convention(), priceConvention, scenario)
                        : CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price,
                                yieldBasis, r.options(), r.convention(), priceConvention, scenario, config);
            }
            return config == null
                    ? CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price,
                            yieldBasis, r.options(), r.convention(), priceConvention, scenario, to)
                    : CashflowYieldCalculations.yieldAnalysisFromPrice(cashflows, tradeDate, settleDate, price,
                            yieldBasis, r.options(), r.convention(), priceConvention, scenario, config, to);
        }

        @Override
        public double presentValueFromPrice(final double price) {
            return priceConvention.presentValueFromPrice(price,
                    CashflowCalculations.accruedInterest(cashflows, settleDate, scenario));
        }

        @Override
        public void requireRemaining() {
            CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "a yield to worst");
        }

        @Override
        public SolverConfig solverConfig() {
            final SolverConfig config = givenSolverConfig;
            return config == null ? BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG : config;
        }
    }

    /// The zero's walk ([DiscountBondYieldCalculations]'s redemption form), with the solver configuration given, else
    /// the default with no bound on a closed form. A zero's price is its present value.
    private record ZeroWalk(PrincipalPayment redemption, Function<Cashflow, LocalDate> discountTo, double notional,
            InterestRateBasis yieldBasis, LocalDate tradeDate, LocalDate settleDate, List<LocalDate> periodDates,
            @Nullable SolverConfig givenSolverConfig) implements Walk {

        @Override
        public double price(final double yield, final Redemption r) {
            return DiscountBondYieldCalculations.priceFromYield(redemption, discountTo, notional, yield, yieldBasis,
                    tradeDate, settleDate, periodDates, r.options(), r.convention());
        }

        @Override
        public YieldAnalysis priceAnalysis(final double yield, final Redemption r) {
            return DiscountBondYieldCalculations.priceFromYieldAnalysis(redemption, discountTo, notional, yield,
                    yieldBasis, tradeDate, settleDate, periodDates, r.options(), r.convention());
        }

        @Override
        public double yieldFromPrice(final double price, final Redemption r) {
            final SolverConfig config = givenSolverConfig;
            return config == null
                    ? DiscountBondYieldCalculations.yieldFromPrice(redemption, discountTo, notional, price, yieldBasis,
                            tradeDate, settleDate, periodDates, r.options(), r.convention())
                    : DiscountBondYieldCalculations.yieldFromPrice(redemption, discountTo, notional, price, yieldBasis,
                            tradeDate, settleDate, periodDates, r.options(), r.convention(), config);
        }

        @Override
        public YieldAnalysis yieldAnalysisFromPrice(final double price, final Redemption r) {
            final SolverConfig config = givenSolverConfig;
            return config == null
                    ? DiscountBondYieldCalculations.yieldFromPriceAnalysis(redemption, discountTo, notional, price,
                            yieldBasis, tradeDate, settleDate, periodDates, r.options(), r.convention())
                    : DiscountBondYieldCalculations.yieldFromPriceAnalysis(redemption, discountTo, notional, price,
                            yieldBasis, tradeDate, settleDate, periodDates, r.options(), r.convention(), config);
        }

        @Override
        public double presentValueFromPrice(final double price) {
            return price;
        }

        @Override
        public void requireRemaining() {
            final LocalDate maturityDate = redemption.getScheduledDate();
            if (!settleDate.isBefore(maturityDate)) {
                throw new IllegalArgumentException("settleDate: " + settleDate + " is on or after the maturity date "
                        + maturityDate + ", so no cash flow remains to solve a yield to worst for");
            }
        }

        @Override
        public SolverConfig solverConfig() {
            final SolverConfig config = givenSolverConfig;
            return config == null ? BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG : config;
        }
    }

    /// The cash-flow walk as before F-006: the yield basis alone, payment dates, an empty scenario and the default
    /// solver configuration given.
    private static Walk beforeF006(final CashflowSchedule cashflows, final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final PriceConvention priceConvention) {
        return new CashflowWalk(cashflows, yieldBasis, tradeDate, settleDate, priceConvention, Scenario.empty(), null,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG);
    }

    /// The cash-flow walk with the market conventions.
    private static Walk withConventions(final CashflowSchedule cashflows, final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final PriceConvention priceConvention,
            final Scenario scenario, final Function<Cashflow, LocalDate> discountTo,
            final @Nullable SolverConfig solverConfig) {
        return new CashflowWalk(Objects.requireNonNull(cashflows, "cashflows"),
                Objects.requireNonNull(yieldBasis, "yieldBasis"), Objects.requireNonNull(tradeDate, "tradeDate"),
                Objects.requireNonNull(settleDate, "settleDate"),
                Objects.requireNonNull(priceConvention, "priceConvention"),
                Objects.requireNonNull(scenario, "scenario"), Objects.requireNonNull(discountTo, "discountTo"),
                solverConfig);
    }

    /// The zero's walk.
    private static Walk zero(final PrincipalPayment redemption, final Function<Cashflow, LocalDate> discountTo,
            final double notional, final InterestRateBasis yieldBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final @Nullable SolverConfig solverConfig) {
        return new ZeroWalk(Objects.requireNonNull(redemption, "redemption"),
                Objects.requireNonNull(discountTo, "discountTo"), notional,
                Objects.requireNonNull(yieldBasis, "yieldBasis"), Objects.requireNonNull(tradeDate, "tradeDate"),
                Objects.requireNonNull(settleDate, "settleDate"), Objects.requireNonNull(periodDates, "periodDates"),
                solverConfig);
    }

    /// Returns the redemptions to worst (F-006 design sections 12.1 and 12.2), calls in the walk's order and maturity
    /// last: for each exercise date after settlement of an in-whole call that is not certain, that call alone,
    /// forced, with the certain redemptions; and maturity, with the certain redemptions alone. The pricing engine's
    /// yield to worst is over these (F-001 design section 19.6).
    ///
    /// @param options    the embedded options.
    /// @param tradeDate  the trade date, which decides the options remaining.
    /// @param settleDate the settlement date.
    /// @return the redemptions, maturity last.
    /// @throws NullPointerException if an argument is `null`.
    public static List<Redemption> redemptionsToWorst(final List<EmbeddedOption> options, final LocalDate tradeDate,
            final LocalDate settleDate) {
        Objects.requireNonNull(options, "options");
        final List<EmbeddedOption> certain = options.stream().filter(EmbeddedOption::isCertain).toList();
        final List<Redemption> redemptions = new ArrayList<>();
        for (final EmbeddedOptionEval eval : EmbeddedOption.remainingEvaluations(options, tradeDate,
                OptionConventions.ONLY_OPTIMAL_CALLS)) {
            if (eval.getDate().isAfter(settleDate) && !eval.getOption().isCertain()
                    && eval.getOption() instanceof EmbeddedFullCallOption call) {
                final List<EmbeddedOption> forced = new ArrayList<>(certain.size() + 1);
                forced.add(new EmbeddedFullCallOption(call.getPrice(), new EuropeanOptionStyle(eval.getDate(), 0),
                        false));
                forced.addAll(certain);
                redemptions.add(new Redemption(List.copyOf(forced), OptionConventions.FIRST_CALL));
            }
        }
        redemptions.add(new Redemption(certain, OptionConventions.ALL_NEVER));
        return redemptions;
    }

    /// The lowest price over the redemptions at the yield.
    private static double priceToWorst(final Walk walk, final double yield, final List<Redemption> redemptions) {
        double worst = Double.POSITIVE_INFINITY;
        for (final Redemption redemption : redemptions) {
            worst = Math.min(worst, walk.price(yield, redemption));
        }
        return worst;
    }

    /// The analysis of the lowest price over the redemptions at the yield, the later on a tie (requirements D-5).
    private static YieldAnalysis priceAnalysisToWorst(final Walk walk, final double yield,
            final List<Redemption> redemptions) {
        YieldAnalysis worst = walk.priceAnalysis(yield, redemptions.get(0));
        for (final Redemption redemption : redemptions.subList(1, redemptions.size())) {
            final YieldAnalysis next = walk.priceAnalysis(yield, redemption);
            if (next.getPrice() <= worst.getPrice()) {
                worst = next;
            }
        }
        return worst;
    }

    /// The yield to worst: the yield to maturity where no call is tried, else the one solve of the lowest present
    /// value over the redemptions for the price's (F-006 design section 12.2).
    private static double yieldToWorst(final Walk walk, final double price, final List<Redemption> redemptions) {
        if (redemptions.size() == 1) {
            return walk.yieldFromPrice(price, redemptions.get(0));
        }
        walk.requireRemaining();
        final double presentValue = walk.presentValueFromPrice(price);
        return CashflowYieldCalculations.solveForYield(presentValue, walk.solverConfig(),
            new UnivariateDifferentiableFunction() {
                @Override
                public double value(final double yield) {
                    // The present value increases with the price, so the lowest price is the lowest present value.
                    return walk.presentValueFromPrice(priceToWorst(walk, yield, redemptions));
                }

                @Override
                public <T extends Derivative<T>> T value(final T yield) {
                    // The derivatives are those of the redemption lowest at the yield.
                    final DerivativeStructure pv = priceAnalysisToWorst(walk, yield.getValue(), redemptions)
                            .getPresentValueDerivatives();
                    if (yield.getOrder() > pv.getOrder()) {
                        throw new MathIllegalArgumentException(LocalizedCoreFormats.DIMENSIONS_MISMATCH,
                                yield.getOrder(), pv.getOrder());
                    }
                    final double[] derivatives = new double[yield.getOrder() + 1];
                    for (int k = 0; k < derivatives.length; k++) {
                        derivatives[k] = pv.getPartialDerivative(k);
                    }
                    return yield.compose(derivatives);
                }
            });
    }

    /// The yield to worst and the analysis of the price to worst at it.
    private static YieldAnalysis yieldAnalysisToWorst(final Walk walk, final double price,
            final List<Redemption> redemptions) {
        if (redemptions.size() == 1) {
            return walk.yieldAnalysisFromPrice(price, redemptions.get(0));
        }
        return priceAnalysisToWorst(walk, yieldToWorst(walk, price, redemptions), redemptions);
    }
}
