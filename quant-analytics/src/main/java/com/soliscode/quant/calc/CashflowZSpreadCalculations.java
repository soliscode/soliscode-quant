/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.calc.CompiledCashflows.Scratch;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;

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
 *
 * ## Z-Spread Calculations
 * | Method                            | Main Inputs                    | Outputs
 * | :-------------------------------- | :----------------------------- | :------------------------- |
 * | {@link #zSpreadFromPrice}         | Price, Zero Rate Curve         | Z-Spread                   |
 * | {@link #zSpreadFromPresentValue}  | Present Value, Zero Rate Curve | Z-Spread                   |
 *
 * ## Present Value Calculations
 * | Method                            | Main Inputs                    | Outputs
 * | :-------------------------------- | :----------------------------- | :------------------------- |
 * | {@link #presentValueFromZSpread}  | Z-Spread, Zero Rate Curve      | Present Value              |
 *
 * The durations, redemption and lives of an analysis at the z-spread are the pricing engine's measures
 * ({@code com.soliscode.quant.pricing.PricingEngine}; F-001 design section 22.4).
 *
 * For a detailed discussion of how embedded options are handled and how to use
 * {@link OptionConvention} to customize these calculations, see the documentation for
 * {@link CashflowPresentValueCalculations}.
 *
 * An option's price is taken as money. Where the cashflows follow an index and the price does not, compile them with an
 * exercise scale ({@link CompiledCashflows}), as the pricing engine does.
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
        final CompiledCashflows compiled = compile(cashflows, tradeDate, settleDate, zeroCurve, options,
                optionConvention, scenario);
        return compiled.solve(compiled.curveDiscounting(zeroCurve), "z-spread", presentValue, solverConfig,
                new Scratch());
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

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Discount Factor
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Computes the discount factor from a future date to a settlement date on a zero curve's rates plus a spread, and
     * its derivatives with respect to the spread. It is the value
     * {@link ZeroRateCurve#discountFactor(LocalDate, LocalDate, double)} gives, carried as a
     * {@code DerivativeStructure}. It was {@code ZeroRateCurve}'s own overload until #75, which moved it here so
     * that no exported type names a Hipparchus type (F-001 D-5, design section 13).
     *
     * @param zeroCurve  The zero curve whose rates discount the cashflow.
     * @param settleDate The settlement date to discount the cashflow to.
     * @param futureDate The future date of the cashflow.
     * @param spread     A spread to apply to the zero rates.
     * @return the discount factor from the future date to the settlement date, with its derivatives.
     */
    public static DerivativeStructure discountFactor(final ZeroRateCurve zeroCurve, final LocalDate settleDate,
            final LocalDate futureDate, final DerivativeStructure spread) {
        final LocalDate baseDate = zeroCurve.getBaseDate();
        final DerivativeStructure discountFactor = zeroCurve.getBasis().discountFactor(
                spread.add(zeroCurve.getAtDate(futureDate)), baseDate, futureDate);
        if (settleDate.isEqual(baseDate)) {
            return discountFactor;
        }
        return discountFactor.multiply(
                zeroCurve.getBasis().compoundFactor(spread.add(zeroCurve.getAtDate(settleDate)), baseDate, settleDate));
    }

    // Internal Calculations

    /// The compiled walk of the cashflows (F-001 design section 14.1), each discounted to its payment date, with the
    /// average life on the curve's day count.
    private static CompiledCashflows compile(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final ZeroRateCurve zeroCurve, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {
        return CompiledCashflows.compile(cashflows, tradeDate, settleDate, options, optionConvention, scenario,
                Cashflow::getDate, List.of(), zeroCurve.getDayCount());
    }

    private static PVAnalysis<Double> presentValueFromZSpreadToOptionExercise(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final double zSpread, final ZeroRateCurve zeroCurve,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario) {
        // A curve discounts every stream alike (F-006 design section 2), and discounting directly from settlement
        // equals discounting in steps along the curve.
        final CompiledCashflows compiled = compile(cashflows, tradeDate, settleDate, zeroCurve, options,
                optionConvention, scenario);
        return compiled.analysis(compiled.curveDiscounting(zeroCurve), zSpread);
    }

}
